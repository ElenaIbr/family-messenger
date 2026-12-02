package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.message.MessageResponse
import com.elenaibraeva.familymessenger.backend.user.PublicUserResponse
import java.time.OffsetDateTime
import java.util.UUID
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
class ChatRepository(private val jdbcClient: JdbcClient) {

    fun findAllForMember(userId: UUID): List<ChatResponse> =
        jdbcClient.sql("$CHAT_SUMMARIES ORDER BY chat.updated_at DESC, chat.id DESC")
            .param("userId", userId)
            .query(chatRowMapper)
            .list()

    fun findForMember(chatId: UUID, userId: UUID): ChatResponse? =
        jdbcClient.sql("$CHAT_SUMMARIES AND chat.id = :chatId")
            .param("userId", userId)
            .param("chatId", chatId)
            .query(chatRowMapper)
            .optional()
            .orElse(null)

    fun exists(chatId: UUID): Boolean =
        jdbcClient.sql("SELECT EXISTS (SELECT 1 FROM chats WHERE id = :chatId)")
            .param("chatId", chatId)
            .query(Boolean::class.java)
            .single()

    fun insertDirectChat(first: UUID, second: UUID): UUID? =
        jdbcClient.sql(
            """
            INSERT INTO chats (id, type, direct_user_low_id, direct_user_high_id)
            VALUES (:chatId, 'DIRECT', $LOW_USER, $HIGH_USER)
            ON CONFLICT ON CONSTRAINT chats_direct_pair_key DO NOTHING
            RETURNING id
            """.trimIndent()
        )
            .param("chatId", UUID.randomUUID())
            .param("first", first)
            .param("second", second)
            .query(UUID::class.java)
            .optional()
            .orElse(null)

    fun findDirectChatId(first: UUID, second: UUID): UUID =
        jdbcClient.sql(
            """
            SELECT id FROM chats
            WHERE direct_user_low_id = $LOW_USER AND direct_user_high_id = $HIGH_USER
            """.trimIndent()
        )
            .param("first", first)
            .param("second", second)
            .query(UUID::class.java)
            .single()

    fun insertDirectMembers(chatId: UUID, first: UUID, second: UUID) {
        jdbcClient.sql(
            "INSERT INTO chat_members (chat_id, user_id) VALUES (:chatId, :first), (:chatId, :second)"
        )
            .param("chatId", chatId)
            .param("first", first)
            .param("second", second)
            .update()
    }

    private val chatRowMapper = RowMapper { row, _ ->
        val chatId = row.getObject("id", UUID::class.java)
        ChatResponse(
            id = chatId,
            type = row.getString("type"),
            name = row.getString("name"),
            otherParticipant = row.getObject("participant_id", UUID::class.java)?.let { participantId ->
                PublicUserResponse(
                    id = participantId,
                    firstName = row.getString("first_name"),
                    lastName = row.getString("last_name"),
                    avatarUrl = row.getString("avatar_url"),
                )
            },
            latestMessage = row.getObject("message_id", UUID::class.java)?.let { messageId ->
                MessageResponse(
                    id = messageId,
                    chatId = chatId,
                    senderId = row.getObject("sender_id", UUID::class.java),
                    content = row.getString("content"),
                    createdAt = row.getObject("message_created_at", OffsetDateTime::class.java),
                )
            },
            unreadCount = row.getLong("unread_count"),
            lastActivityAt = row.getObject("updated_at", OffsetDateTime::class.java),
        )
    }

    private companion object {
        const val LOW_USER = "LEAST(CAST(:first AS uuid), CAST(:second AS uuid))"
        const val HIGH_USER = "GREATEST(CAST(:first AS uuid), CAST(:second AS uuid))"

        val CHAT_SUMMARIES = """
            SELECT chat.id, chat.type, chat.name, chat.updated_at,
                   participant.id AS participant_id, participant.first_name,
                   participant.last_name, participant.avatar_url,
                   latest.id AS message_id, latest.sender_id, latest.content,
                   latest.created_at AS message_created_at,
                   (
                       SELECT COUNT(*) FROM messages AS unread
                       WHERE unread.chat_id = chat.id AND unread.sender_id <> member.user_id
                         AND unread.created_at >= COALESCE(marker.created_at, '-infinity'::timestamptz)
                         AND (marker.id IS NULL OR (unread.created_at, unread.id) > (marker.created_at, marker.id))
                   ) AS unread_count
            FROM chat_members AS member
            JOIN chats AS chat ON chat.id = member.chat_id
            LEFT JOIN users AS participant ON participant.id = CASE
                WHEN chat.direct_user_low_id = member.user_id THEN chat.direct_user_high_id
                ELSE chat.direct_user_low_id
            END
            LEFT JOIN messages AS marker ON marker.chat_id = chat.id AND marker.id = member.last_read_message_id
            LEFT JOIN LATERAL (
                SELECT id, sender_id, content, created_at
                FROM messages
                WHERE chat_id = chat.id
                ORDER BY created_at DESC, id DESC
                LIMIT 1
            ) AS latest ON TRUE
            WHERE member.user_id = :userId
        """.trimIndent()
    }
}
