package com.elenaibraeva.familymessenger.backend

import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer

@Testcontainers
@SpringBootTest(
    properties = ["spring.docker.compose.enabled=false"]
)
class DatabaseIntegrationTest {

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `should reject invalid direct membership and message senders`() {
        val alice = createUser()
        val bob = createUser()
        val outsider = createUser()
        val chat = createDirectChat(alice, bob)

        assertThrows(DataIntegrityViolationException::class.java) {
            addMember(chat, outsider)
        }
        assertThrows(DuplicateKeyException::class.java) {
            addMember(chat, alice)
        }
        assertThrows(DataIntegrityViolationException::class.java) {
            send(chat, outsider)
        }
        assertThrows(DataIntegrityViolationException::class.java) {
            send(chat, alice, content = "   ")
        }
        assertThrows(DataIntegrityViolationException::class.java) {
            TransactionTemplate(transactionManager).executeWithoutResult {
                insertDirectChat(UUID.randomUUID(), alice, outsider)
            }
        }
        send(chat, alice)
    }

    @Test
    fun `should allow only one concurrent direct chat for a pair`() {
        val alice = createUser()
        val bob = createUser()
        val ready = CyclicBarrier(2)
        Executors.newFixedThreadPool(2).use { pool ->
            val attempts = listOf(alice to bob, bob to alice).map { (first, second) ->
                pool.submit<Boolean> {
                    ready.await(10, TimeUnit.SECONDS)
                    try {
                        createDirectChat(first, second)
                        true
                    } catch (_: DuplicateKeyException) {
                        false
                    }
                }
            }

            assertEquals(1, attempts.count { it.get(15, TimeUnit.SECONDS) })
        }
    }

    @Test
    fun `should scope retry keys and read markers to the conversation`() {
        val alice = createUser()
        val bob = createUser()
        val chat = createDirectChat(alice, bob)
        val otherChat = createDirectChat(alice, createUser())
        val clientId = UUID.randomUUID()
        val message = send(chat, alice, clientId)
        val otherMessage = send(otherChat, alice, clientId)
        send(chat, bob, clientId)

        assertThrows(DuplicateKeyException::class.java) {
            send(chat, alice, clientId)
        }
        assertThrows(DataIntegrityViolationException::class.java) {
            markRead(chat, bob, otherMessage)
        }
        assertEquals(1, markRead(chat, bob, message))
    }

    @Test
    fun `should preserve existing users chats and messages during upgrade`() {
        val flyway = Flyway.configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .schemas("legacy_upgrade")
        flyway.target("2").load().migrate()

        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()
        val chat = UUID.randomUUID()
        val message = UUID.randomUUID()
        jdbcTemplate.update(
            """
            INSERT INTO legacy_upgrade.users (id, display_name, first_name)
            VALUES (?, 'Alice', 'Alice'), (?, 'Bob', 'Bob')
            """.trimIndent(),
            alice, bob
        )
        jdbcTemplate.update("INSERT INTO legacy_upgrade.chats (id, type) VALUES (?, 'DIRECT')", chat)
        jdbcTemplate.update(
            "INSERT INTO legacy_upgrade.chat_members (chat_id, user_id) VALUES (?, ?), (?, ?)",
            chat, alice, chat, bob
        )
        jdbcTemplate.update(
            """
            INSERT INTO legacy_upgrade.messages (id, chat_id, sender_id, content)
            VALUES (?, ?, ?, 'Legacy message')
            """.trimIndent(),
            message, chat, alice
        )

        flyway.target("3").load().migrate()

        assertEquals(1, jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) FROM legacy_upgrade.chats AS chat
            JOIN legacy_upgrade.messages AS message ON message.chat_id = chat.id
            JOIN legacy_upgrade.users AS sender ON sender.id = message.sender_id
            WHERE chat.id = ? AND message.id = ? AND message.client_message_id = message.id
                AND chat.direct_user_low_id = LEAST(?::uuid, ?::uuid)
                AND chat.direct_user_high_id = GREATEST(?::uuid, ?::uuid)
                AND chat.updated_at = message.created_at
                AND sender.first_name = 'Alice' AND message.content = 'Legacy message'
            """.trimIndent(),
            Int::class.java, chat, message, alice, bob, alice, bob
        ))
        val outsider = UUID.randomUUID()
        jdbcTemplate.update(
            "INSERT INTO legacy_upgrade.users (id, display_name, first_name) VALUES (?, 'Outsider', 'Outsider')",
            outsider
        )
        val failure = assertThrows(DataIntegrityViolationException::class.java) {
            jdbcTemplate.update(
                "INSERT INTO legacy_upgrade.chat_members (chat_id, user_id) VALUES (?, ?)",
                chat, outsider
            )
        }
        assertEquals("23514", (failure.mostSpecificCause as java.sql.SQLException).sqlState)

        flyway.target("4").load().migrate()
        jdbcTemplate.update(
            "UPDATE legacy_upgrade.chat_members SET last_read_message_id = ? WHERE chat_id = ? AND user_id = ?",
            message, chat, bob,
        )
        flyway.target("5").load().migrate()
        assertEquals(1, jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) FROM legacy_upgrade.messages AS message
            JOIN legacy_upgrade.chat_members AS member
              ON member.chat_id = message.chat_id AND member.last_read_message_id = message.id
            JOIN legacy_upgrade.chats AS chat ON chat.id = message.chat_id
            WHERE message.id = ? AND member.user_id = ? AND message.content = 'Legacy message'
              AND message.revision = 1 AND chat.message_revision = 1
              AND message.original_content_hash = sha256(convert_to(message.content, 'UTF8'))
              AND message.deleted_at IS NULL AND message.reply_to_message_id IS NULL
            """.trimIndent(),
            Int::class.java, message, bob,
        ))
    }

    private fun createUser(): UUID = UUID.randomUUID().also { id ->
        jdbcTemplate.update(
            "INSERT INTO users (id, display_name, first_name) VALUES (?, 'Member', 'Member')",
            id
        )
    }

    private fun createDirectChat(first: UUID, second: UUID): UUID = UUID.randomUUID().also { chat ->
        TransactionTemplate(transactionManager).executeWithoutResult {
            insertDirectChat(chat, first, second)
            addMember(chat, first)
            addMember(chat, second)
        }
    }

    private fun insertDirectChat(chat: UUID, first: UUID, second: UUID) {
        jdbcTemplate.update(
            """
            INSERT INTO chats (id, type, direct_user_low_id, direct_user_high_id)
            VALUES (?, 'DIRECT', LEAST(?::uuid, ?::uuid), GREATEST(?::uuid, ?::uuid))
            """.trimIndent(),
            chat, first, second, first, second
        )
    }

    private fun addMember(chat: UUID, user: UUID) {
        jdbcTemplate.update("INSERT INTO chat_members (chat_id, user_id) VALUES (?, ?)", chat, user)
    }

    private fun send(chat: UUID, sender: UUID, clientId: UUID = UUID.randomUUID(), content: String = "Hello"): UUID =
        UUID.randomUUID().also { id ->
            jdbcTemplate.update(
                "INSERT INTO messages (id, chat_id, sender_id, content, client_message_id) VALUES (?, ?, ?, ?, ?)",
                id, chat, sender, content, clientId
            )
        }

    private fun markRead(chat: UUID, user: UUID, message: UUID): Int = jdbcTemplate.update(
        "UPDATE chat_members SET last_read_message_id = ? WHERE chat_id = ? AND user_id = ?",
        message, chat, user
    )

    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer("postgres:17")
            .withDatabaseName("family_messenger_test")
            .withUsername("test_user")
            .withPassword("test_password")

        @JvmStatic
        @DynamicPropertySource
        fun configureDatabase(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
