
package com.elenaibraeva.familymessenger.backend.message

import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer

@Testcontainers
@SpringBootTest(properties = ["spring.docker.compose.enabled=false"])
class MessageRepositoryIntegrationTest {

    @Autowired
    lateinit var repository: MessageRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Test
    fun `should save and retrieve a message`() {
        val aliceId = UUID.randomUUID()
        val bobId = UUID.randomUUID()
        val chatId = UUID.randomUUID()

        jdbcTemplate.update(
            "INSERT INTO users (id, display_name, first_name) VALUES (?, ?, 'Alice'), (?, ?, 'Bob')",
            aliceId,
            "Alice",
            bobId,
            "Bob"
        )

        jdbcTemplate.update(
            "INSERT INTO chats (id, type) VALUES (?, ?)",
            chatId,
            "GROUP"
        )

        jdbcTemplate.update(
            "INSERT INTO chat_members (chat_id, user_id) VALUES (?, ?), (?, ?)",
            chatId,
            aliceId,
            chatId,
            bobId
        )

        val clientId = UUID.randomUUID()
        val saved = repository.save(
            chatId = chatId,
            senderId = aliceId,
            content = "Hello, Bob!",
            clientMessageId = clientId
        )

        assertEquals(clientId, saved.clientMessageId)
        assertEquals(saved, repository.save(chatId, aliceId, "Retried text", clientId))
        assertNotNull(saved.id)
        assertEquals(chatId, saved.chatId)
        assertEquals(aliceId, saved.senderId)
        assertEquals("Hello, Bob!", saved.content)
        assertNotNull(saved.createdAt)

        val page = repository.findByChatId(chatId)

        assertEquals(1, page.items.size)
        assertEquals(saved, page.items.single())
        assertEquals(null, page.nextCursor)
    }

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

    @Test
    fun `should paginate messages using cursor`() {
        val aliceId = UUID.randomUUID()
        val bobId = UUID.randomUUID()
        val chatId = UUID.randomUUID()

        jdbcTemplate.update(
            "INSERT INTO users (id, display_name, first_name) VALUES (?, ?, 'Alice'), (?, ?, 'Bob')",
            aliceId,
            "Alice",
            bobId,
            "Bob"
        )

        jdbcTemplate.update(
            "INSERT INTO chats (id, type) VALUES (?, ?)",
            chatId,
            "GROUP"
        )

        jdbcTemplate.update(
            "INSERT INTO chat_members (chat_id, user_id) VALUES (?, ?), (?, ?)",
            chatId,
            aliceId,
            chatId,
            bobId
        )

        jdbcTemplate.update(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, client_message_id, created_at)
            SELECT gen_random_uuid(), ?, ?, 'Message ' || n, gen_random_uuid(), NOW()
            FROM generate_series(1, 205) AS n
            """.trimIndent(),
            chatId, aliceId
        )

        val firstPage = repository.findByChatId(chatId, limit = 200)
        assertEquals(200, firstPage.items.size)
        assertNotNull(firstPage.nextCursor)

        val secondPage = repository.findByChatId(chatId, limit = 200, cursor = firstPage.nextCursor)
        assertEquals(5, secondPage.items.size)
        assertEquals(null, secondPage.nextCursor)
        assertEquals(205, (firstPage.items + secondPage.items).map { it.id }.distinct().size)
    }
}
