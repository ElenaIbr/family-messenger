package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.message.MessageRepository
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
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
