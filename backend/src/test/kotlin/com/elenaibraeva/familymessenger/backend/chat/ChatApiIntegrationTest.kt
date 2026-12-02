package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.message.MessageRepository
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import tools.jackson.databind.json.JsonMapper

@Testcontainers
@SpringBootTest(properties = ["spring.docker.compose.enabled=false"])
@AutoConfigureMockMvc
class ChatApiIntegrationTest {

    @Autowired
    lateinit var mvc: MockMvc

    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Autowired
    lateinit var messages: MessageRepository

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @MockitoBean
    lateinit var jwtDecoder: JwtDecoder

    @Test
    fun `creates a direct chat and returns the same chat for either participant`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val chatId = createChat(alice, bob)

        postDirect(alice, bob)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(chatId.toString()))
        postDirect(bob, alice)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(chatId.toString()))
            .andExpect(jsonPath("$.otherParticipant.id").value(alice.toString()))

        mvc.perform(get("/api/v1/chats/{chatId}", chatId).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.type").value("DIRECT"))
            .andExpect(jsonPath("$.otherParticipant.firstName").value("Bob"))
            .andExpect(jsonPath("$.otherParticipant.dateOfBirth").doesNotHaveJsonPath())
            .andExpect(jsonPath("$.otherParticipant.showBirthday").doesNotHaveJsonPath())
            .andExpect(jsonPath("$.latestMessage").isEmpty)
            .andExpect(jsonPath("$.unreadCount").value(0))
    }

    @Test
    fun `concurrent requests from both participants create only one chat and two memberships`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val start = CyclicBarrier(2)
        Executors.newFixedThreadPool(2).use { pool ->
            val requests = listOf(alice to bob, bob to alice).map { (user, participant) ->
                pool.submit<Pair<Int, String>> {
                    start.await(10, TimeUnit.SECONDS)
                    val response = postDirect(user, participant).andReturn().response
                    val chatId = jsonMapper.readTree(response.contentAsString).path("id").asString()
                    response.status to chatId
                }
            }
            val results = requests.map { it.get(15, TimeUnit.SECONDS) }
            assertEquals(listOf(200, 201), results.map { it.first }.sorted())
            val chatId = UUID.fromString(results.map { it.second }.distinct().single())
            assertEquals(
                setOf(alice, bob),
                jdbc.queryForList("SELECT user_id FROM chat_members WHERE chat_id = ?", UUID::class.java, chatId).toSet()
            )
        }
    }

    @Test
    fun `requires authentication and membership and validates the selected participant`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val outsider = register("Outsider")
        val unregistered = UUID.randomUUID().also(::mockToken)
        val chatId = createChat(alice, bob)

        mvc.perform(get("/api/v1/chats")).andExpect(status().isUnauthorized)
        mvc.perform(post("/api/v1/chats/direct").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/v1/chats/{chatId}", chatId)).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/v1/chats/{chatId}", chatId).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
            .andExpect(status().isForbidden)
        mvc.perform(get("/api/v1/chats/{chatId}", UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(status().isNotFound)
        mvc.perform(get("/api/v1/chats/{chatId}", "invalid").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(status().isBadRequest)
        mvc.perform(post("/api/v1/chats/direct").header(HttpHeaders.AUTHORIZATION, bearer(alice))
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest)
        postDirect(alice, alice).andExpect(status().isBadRequest)
        postDirect(alice, unregistered).andExpect(status().isNotFound)
        postDirect(unregistered, alice).andExpect(status().isForbidden)
    }

    @Test
    fun `lists only memberships by latest activity with unread counts and public profiles`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val carol = register("Carol")
        val activeChat = createChat(alice, bob)
        val emptyChat = createChat(alice, carol)
        createChat(bob, carol)

        val readId = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val unreadId = UUID.fromString("00000000-0000-0000-0000-000000000002")
        val activity = checkNotNull(jdbc.queryForObject("SELECT clock_timestamp()", OffsetDateTime::class.java))
        jdbc.update(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, created_at, client_message_id)
            VALUES (?, ?, ?, 'Already read', ?, gen_random_uuid()),
                   (?, ?, ?, 'New from Bob', ?, gen_random_uuid())
            """.trimIndent(),
            readId, activeChat, bob, activity, unreadId, activeChat, bob, activity
        )
        jdbc.update(
            "UPDATE chat_members SET last_read_message_id = ? WHERE chat_id = ? AND user_id = ?",
            readId, activeChat, alice
        )

        val listing = mvc.perform(get("/api/v1/chats").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(activeChat.toString()))
            .andExpect(jsonPath("$[0].otherParticipant.firstName").value("Bob"))
            .andExpect(jsonPath("$[0].otherParticipant.dateOfBirth").doesNotHaveJsonPath())
            .andExpect(jsonPath("$[0].latestMessage.id").value(unreadId.toString()))
            .andExpect(jsonPath("$[0].unreadCount").value(1))
            .andExpect(jsonPath("$[1].id").value(emptyChat.toString()))
            .andExpect(jsonPath("$[1].unreadCount").value(0))
            .andReturn().response
        val lastActivity = jsonMapper.readTree(listing.contentAsString).path(0).path("lastActivityAt").asString()
        assertEquals(activity.toInstant(), OffsetDateTime.parse(lastActivity).toInstant())

        val clientMessageId = UUID.randomUUID()
        val sent = messages.save(activeChat, alice, "My own message", clientMessageId)
        assertEquals(sent, messages.save(activeChat, alice, "Retry", clientMessageId))
        val updatedAt = jdbc.queryForObject(
            "SELECT updated_at FROM chats WHERE id = ?", OffsetDateTime::class.java, activeChat
        )
        assertEquals(sent.createdAt.toInstant(), updatedAt?.toInstant())

        mvc.perform(get("/api/v1/chats/{chatId}", activeChat).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.latestMessage.id").value(sent.id.toString()))
            .andExpect(jsonPath("$.unreadCount").value(1))
        mvc.perform(get("/api/v1/chats/{chatId}", activeChat).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.unreadCount").value(1))
    }

    @Test
    fun `sends a message and preserves chat activity and the response on retry or conflict`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val chatId = createChat(alice, bob)
        val clientId = UUID.randomUUID()

        val initial = sendMessage(alice, chatId, clientId, "Hello Bob")
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.senderId").value(alice.toString()))
            .andExpect(jsonPath("$.chatId").value(chatId.toString()))
            .andExpect(jsonPath("$.content").value("Hello Bob"))
            .andReturn().response.contentAsString
        val persisted = jsonMapper.readTree(initial)
        val createdAt = OffsetDateTime.parse(persisted.path("createdAt").asString())
        assertEquals(createdAt.toInstant(), chatActivity(chatId)?.toInstant())

        val replay = sendMessage(alice, chatId, clientId, "Hello Bob")
            .andExpect(status().isCreated)
            .andReturn().response.contentAsString
        assertEquals(persisted, jsonMapper.readTree(replay))

        sendMessage(alice, chatId, clientId, "Different content").andExpect(status().isConflict)
        assertEquals(createdAt.toInstant(), chatActivity(chatId)?.toInstant())
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE chat_id = ?", Int::class.java, chatId))
    }

    @Test
    fun `requires membership for message and read APIs and rejects invalid text`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val outsider = register("Outsider")
        val chatId = createChat(alice, bob)
        val clientId = UUID.randomUUID()

        mvc.perform(get("/api/v1/chats/{chatId}/messages", chatId)).andExpect(status().isUnauthorized)
        mvc.perform(post("/api/v1/chats/{chatId}/messages", chatId)).andExpect(status().isUnauthorized)
        mvc.perform(put("/api/v1/chats/{chatId}/read", chatId)).andExpect(status().isUnauthorized)
        sendMessage(outsider, chatId, clientId, "Hello").andExpect(status().isNotFound)
        history(outsider, chatId).andExpect(status().isNotFound)
        markRead(outsider, chatId, UUID.randomUUID()).andExpect(status().isNotFound)
        sendMessage(alice, chatId, clientId, " \t\n").andExpect(status().isBadRequest)
        sendMessage(alice, chatId, clientId, "x".repeat(4001)).andExpect(status().isBadRequest)
        history(alice, chatId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items").isEmpty)
            .andExpect(jsonPath("$.nextCursor").isEmpty)
        sendMessage(alice, chatId, clientId, "😀".repeat(4000)).andExpect(status().isCreated)
    }

    @Test
    fun `paginates tied timestamps with the default and maximum page sizes`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val chatId = createChat(alice, bob)
        jdbc.update(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, created_at, client_message_id)
            SELECT gen_random_uuid(), ?, ?, 'Message ' || n, NOW(), gen_random_uuid()
            FROM generate_series(1, 202) AS n
            """.trimIndent(),
            chatId, bob
        )
        history(alice, chatId).andExpect(status().isOk).andExpect(jsonPath("$.items.length()").value(50))
        history(alice, chatId, limit = 201).andExpect(status().isBadRequest)
        history(alice, chatId, cursor = "invalid").andExpect(status().isBadRequest)
        val invalidDate = java.util.Base64.getUrlEncoder().encodeToString("invalid|$chatId".toByteArray())
        history(alice, chatId, cursor = invalidDate).andExpect(status().isBadRequest)

        val first = history(alice, chatId, limit = 200)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items.length()").value(200))
            .andReturn().response.contentAsString.let(jsonMapper::readTree)
        val second = history(alice, chatId, cursor = first.path("nextCursor").asString())
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.nextCursor").isEmpty)
            .andReturn().response.contentAsString.let(jsonMapper::readTree)

        val actual = (first.path("items").toList() + second.path("items").toList())
            .map { UUID.fromString(it.path("id").asString()) }
        val expected = jdbc.queryForList(
            "SELECT id FROM messages WHERE chat_id = ? ORDER BY created_at DESC, id DESC",
            UUID::class.java, chatId,
        )
        assertEquals(expected, actual)
    }

    @Test
    fun `read state advances only for the caller and updates chat list unread counts`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val carol = register("Carol")
        val chatId = createChat(alice, bob)
        val otherChat = createChat(alice, carol)
        val first = UUID.fromString("00000000-0000-0000-0000-000000000003")
        val last = UUID.fromString("00000000-0000-0000-0000-000000000004")
        val own = UUID.randomUUID()
        val foreign = messages.save(otherChat, carol, "Other chat").id
        jdbc.update(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, created_at, client_message_id)
            VALUES (?, ?, ?, 'From Bob', NOW(), gen_random_uuid()),
                   (?, ?, ?, 'Also from Bob', NOW(), gen_random_uuid()),
                   (?, ?, ?, 'From Alice', NOW(), gen_random_uuid())
            """.trimIndent(),
            first, chatId, bob, last, chatId, bob, own, chatId, alice,
        )
        expectUnread(alice, chatId, 2)
        markRead(alice, chatId, foreign).andExpect(status().isNotFound)
        markRead(alice, chatId, UUID.randomUUID()).andExpect(status().isNotFound)
        markRead(alice, chatId, first)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.chatId").value(chatId.toString()))
            .andExpect(jsonPath("$.lastReadMessageId").value(first.toString()))
        expectUnread(alice, chatId, 1)
        markRead(alice, chatId, last).andExpect(status().isOk)
        markRead(alice, chatId, last)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.lastReadMessageId").value(last.toString()))
        markRead(alice, chatId, first)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.lastReadMessageId").value(last.toString()))
        expectUnread(alice, chatId, 0)
        expectUnread(bob, chatId, 1)
    }

    @Test
    fun `reply previews follow edits and deletions and retries compare the original payload`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val carol = register("Carol")
        val chatId = createChat(alice, bob)
        val otherChat = createChat(alice, carol)
        val original = messages.save(chatId, bob, "Original")
        val alternative = messages.save(chatId, bob, "Alternative")
        val foreign = messages.save(otherChat, carol, "Foreign")
        val clientId = UUID.randomUUID()

        val rawId = UUID.randomUUID()
        for (invalidTarget in listOf(rawId, foreign.id)) {
            assertThrows(DataIntegrityViolationException::class.java) {
                jdbc.update(
                    """
                    INSERT INTO messages (id, chat_id, sender_id, content, client_message_id, reply_to_message_id)
                    VALUES (?, ?, ?, 'Invalid reply', gen_random_uuid(), ?)
                    """.trimIndent(),
                    rawId, chatId, alice, invalidTarget,
                )
            }
        }

        sendReply(alice, chatId, clientId, "Reply", foreign.id).andExpect(status().isNotFound)
        val reply = sendReply(alice, chatId, clientId, "Reply", original.id)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.replyTo.id").value(original.id.toString()))
            .andExpect(jsonPath("$.replyTo.senderName").value("Bob"))
            .andExpect(jsonPath("$.replyTo.text").value("Original"))
            .andExpect(jsonPath("$.text").value("Reply"))
            .andReturn().response.contentAsString.let(jsonMapper::readTree)
        val replyId = UUID.fromString(reply.path("id").asString())
        sendReply(alice, chatId, clientId, "Reply", alternative.id).andExpect(status().isConflict)

        editMessage(alice, chatId, original.id, "Unauthorized").andExpect(status().isForbidden)
        editMessage(carol, chatId, original.id, "Unauthorized").andExpect(status().isNotFound)
        editMessage(bob, chatId, original.id, "   ").andExpect(status().isBadRequest)
        editMessage(bob, chatId, original.id, "x".repeat(4001)).andExpect(status().isBadRequest)
        val edited = editMessage(bob, chatId, original.id, "Edited original")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.editedAt").isNotEmpty)
            .andReturn().response.contentAsString.let(jsonMapper::readTree)
        assertEquals(original.id.toString(), edited.path("id").asString())
        assertEquals(original.createdAt.toInstant(), OffsetDateTime.parse(edited.path("createdAt").asString()).toInstant())
        history(alice, chatId).andExpect(jsonPath("$.items[0].replyTo.text").value("Edited original"))
        editMessage(alice, chatId, replyId, "Edited reply")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.replyTo.id").value(original.id.toString()))
        sendReply(alice, chatId, clientId, "Edited reply", original.id).andExpect(status().isConflict)

        deleteMessage(alice, chatId, original.id).andExpect(status().isForbidden)
        deleteMessage(carol, chatId, original.id).andExpect(status().isNotFound)
        deleteMessage(bob, chatId, original.id).andExpect(status().isNoContent)
        val deleted = messages.findById(chatId, original.id)
        deleteMessage(bob, chatId, original.id).andExpect(status().isNoContent)
        assertEquals(deleted, messages.findById(chatId, original.id))
        editMessage(bob, chatId, original.id, "Restore").andExpect(status().isConflict)
        sendReply(alice, chatId, UUID.randomUUID(), "New reply", original.id).andExpect(status().isConflict)
        sendReply(alice, chatId, clientId, "Reply", original.id)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.text").value("Edited reply"))
            .andExpect(jsonPath("$.replyTo.deleted").value(true))
            .andExpect(jsonPath("$.replyTo.text").isEmpty)
        history(alice, chatId)
            .andExpect(jsonPath("$.items[2].id").value(original.id.toString()))
            .andExpect(jsonPath("$.items[2].deleted").value(true))
            .andExpect(jsonPath("$.items[2].text").isEmpty)
            .andExpect(jsonPath("$.items[2].content").isEmpty)
        markRead(alice, chatId, original.id).andExpect(status().isOk)
        deleteMessage(alice, chatId, replyId).andExpect(status().isNoContent)
        mvc.perform(get("/api/v1/chats/{chatId}", chatId).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
            .andExpect(jsonPath("$.latestMessage.deleted").value(true))
            .andExpect(jsonPath("$.latestMessage.content").isEmpty)
    }

    @Test
    fun `sync pages surface old edits and tombstones independently of history`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val outsider = register("Outsider")
        val chatId = createChat(alice, bob)
        val first = messages.save(chatId, bob, "First")
        val second = messages.save(chatId, bob, "Second")
        val latest = messages.save(chatId, bob, "Latest")

        changes(outsider, chatId, 0).andExpect(status().isNotFound)
        changes(alice, chatId, -1).andExpect(status().isBadRequest)
        changes(alice, chatId, 0)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items.length()").value(3))
            .andExpect(jsonPath("$.nextCursor").value(latest.revision.toInt()))
        editMessage(bob, chatId, first.id, "Edited first").andExpect(status().isOk)
        deleteMessage(bob, chatId, second.id).andExpect(status().isNoContent)
        history(alice, chatId, limit = 1).andExpect(jsonPath("$.items[0].id").value(latest.id.toString()))

        val editPage = changes(alice, chatId, latest.revision, limit = 1)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.hasMore").value(true))
            .andExpect(jsonPath("$.items[0].id").value(first.id.toString()))
            .andExpect(jsonPath("$.items[0].text").value("Edited first"))
            .andReturn().response.contentAsString.let(jsonMapper::readTree)
        val deletePage = changes(alice, chatId, editPage.path("nextCursor").asLong())
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.hasMore").value(false))
            .andExpect(jsonPath("$.items[0].id").value(second.id.toString()))
            .andExpect(jsonPath("$.items[0].deleted").value(true))
            .andExpect(jsonPath("$.items[0].text").isEmpty)
            .andReturn().response.contentAsString.let(jsonMapper::readTree)
        val cursor = deletePage.path("nextCursor").asLong()
        changes(alice, chatId, cursor)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items").isEmpty)
            .andExpect(jsonPath("$.nextCursor").value(cursor.toInt()))
    }

    @Test
    fun `sync cannot pass a revision while its transaction is uncommitted`() {
        val alice = register("Alice")
        val bob = register("Bob")
        val chatId = createChat(alice, bob)
        val first = messages.save(chatId, bob, "First")
        val second = messages.save(chatId, bob, "Second")
        val started = CountDownLatch(1)
        Executors.newFixedThreadPool(2).use { pool ->
            val later = checkNotNull(TransactionTemplate(transactionManager).execute {
                messages.edit(chatId, first.id, "Pending edit")
                val future = pool.submit {
                    started.countDown()
                    editMessage(bob, chatId, second.id, "Later edit").andExpect(status().isOk)
                }
                assertTrue(started.await(5, TimeUnit.SECONDS))
                assertThrows(TimeoutException::class.java) { future.get(250, TimeUnit.MILLISECONDS) }
                pool.submit {
                    changes(alice, chatId, second.revision)
                        .andExpect(status().isOk)
                        .andExpect(jsonPath("$.items").isEmpty)
                        .andExpect(jsonPath("$.nextCursor").value(second.revision.toInt()))
                }.get(5, TimeUnit.SECONDS)
                future
            })
            later.get(10, TimeUnit.SECONDS)
        }
        changes(alice, chatId, second.revision)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[0].text").value("Pending edit"))
            .andExpect(jsonPath("$.items[1].text").value("Later edit"))
    }

    private fun sendReply(user: UUID, chat: UUID, clientId: UUID, text: String, replyTo: UUID): ResultActions =
        mvc.perform(
            post("/api/v1/chats/{chatId}/messages", chat)
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(mapOf("clientMessageId" to clientId, "text" to text, "replyToMessageId" to replyTo)))
        )

    private fun editMessage(user: UUID, chat: UUID, message: UUID, text: String): ResultActions = mvc.perform(
        patch("/api/v1/chats/{chatId}/messages/{messageId}", chat, message)
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonMapper.writeValueAsString(mapOf("text" to text)))
    )

    private fun deleteMessage(user: UUID, chat: UUID, message: UUID): ResultActions = mvc.perform(
        delete("/api/v1/chats/{chatId}/messages/{messageId}", chat, message)
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
    )

    private fun changes(user: UUID, chat: UUID, cursor: Long, limit: Int = 50): ResultActions = mvc.perform(
        get("/api/v1/chats/{chatId}/messages/changes", chat)
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
            .param("cursor", cursor.toString())
            .param("limit", limit.toString())
    )

    private fun sendMessage(user: UUID, chat: UUID, clientId: UUID, text: String): ResultActions = mvc.perform(
        post("/api/v1/chats/{chatId}/messages", chat)
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonMapper.writeValueAsString(mapOf("clientMessageId" to clientId, "content" to text)))
    )

    private fun history(user: UUID, chat: UUID, limit: Int? = null, cursor: String? = null): ResultActions {
        val request = get("/api/v1/chats/{chatId}/messages", chat).header(HttpHeaders.AUTHORIZATION, bearer(user))
        limit?.let { request.param("limit", it.toString()) }
        cursor?.let { request.param("cursor", it) }
        return mvc.perform(request)
    }

    private fun markRead(user: UUID, chat: UUID, message: UUID): ResultActions = mvc.perform(
        put("/api/v1/chats/{chatId}/read", chat)
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"lastReadMessageId":"$message"}""")
    )

    private fun expectUnread(user: UUID, chat: UUID, count: Int) {
        val response = mvc.perform(get("/api/v1/chats").header(HttpHeaders.AUTHORIZATION, bearer(user)))
            .andExpect(status().isOk)
            .andReturn().response
        val summary = jsonMapper.readTree(response.contentAsString)
            .single { it.path("id").asString() == chat.toString() }
        assertEquals(count, summary.path("unreadCount").asInt())
    }

    private fun chatActivity(chat: UUID): OffsetDateTime? = jdbc.queryForObject(
        "SELECT updated_at FROM chats WHERE id = ?", OffsetDateTime::class.java, chat,
    )

    private fun createChat(user: UUID, participant: UUID): UUID {
        val response = postDirect(user, participant)
            .andExpect(status().isCreated)
            .andExpect(header().exists(HttpHeaders.LOCATION))
            .andExpect(jsonPath("$.otherParticipant.id").value(participant.toString()))
            .andReturn().response
        return UUID.fromString(response.getHeader(HttpHeaders.LOCATION)!!.substringAfterLast('/'))
    }

    private fun postDirect(user: UUID, participant: UUID): ResultActions = mvc.perform(
        post("/api/v1/chats/direct")
            .header(HttpHeaders.AUTHORIZATION, bearer(user))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"participantId":"$participant"}""")
    )

    private fun register(name: String): UUID = UUID.randomUUID().also { id ->
        jdbc.update(
            "INSERT INTO users (id, display_name, first_name, date_of_birth) VALUES (?, ?, ?, DATE '1990-01-01')",
            id, name, name
        )
        mockToken(id)
    }

    private fun mockToken(id: UUID) {
        `when`(jwtDecoder.decode(id.toString())).thenReturn(
            Jwt.withTokenValue(id.toString()).header("alg", "ES256").subject(id.toString()).build()
        )
    }

    private fun bearer(id: UUID): String = "Bearer $id"

    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer("postgres:17")

        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
