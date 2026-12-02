
package com.elenaibraeva.familymessenger.backend.message

import java.sql.ResultSet
import java.time.OffsetDateTime
import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class MessageRepository(private val jdbcTemplate: JdbcTemplate) {

    fun save(
        chatId: UUID,
        senderId: UUID,
        content: String,
        clientMessageId: UUID = UUID.randomUUID()
    ): Message {
        val inserted = jdbcTemplate.query(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, client_message_id)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT ON CONSTRAINT messages_client_message_key DO NOTHING
            RETURNING id, chat_id, sender_id, content, created_at, client_message_id
            """.trimIndent(),
            { rs, _ -> rs.toMessage() },
            UUID.randomUUID(),
            chatId,
            senderId,
            content,
            clientMessageId
        ).singleOrNull()

        // At READ COMMITTED this statement sees the winning row after a concurrent insert.
        return inserted ?: jdbcTemplate.queryForObject(
            """
            SELECT id, chat_id, sender_id, content, created_at, client_message_id
            FROM messages
            WHERE chat_id = ? AND sender_id = ? AND client_message_id = ?
            """.trimIndent(),
            { rs, _ -> rs.toMessage() },
            chatId,
            senderId,
            clientMessageId
        )
    }

    fun findByChatId(chatId: UUID, limit: Int = 50, cursor: String? = null): MessagePage {
        require(limit in 1..200)

        val decodedCursor = cursor?.let(MessageCursor::decode)

        val sql = buildString {
            append(
                """
            SELECT id, chat_id, sender_id, content, created_at, client_message_id
            FROM messages
            WHERE chat_id = ?
                """.trimIndent()
            )

            if (decodedCursor != null) {
                append(
                    """
                
                AND (created_at, id) < (?, ?)
                    """.trimIndent()
                )
            }

            append(
                """
            
            ORDER BY created_at DESC, id DESC
            LIMIT ?
                """.trimIndent()
            )
        }

        val args = mutableListOf<Any>(chatId)

        if (decodedCursor != null) {
            args.add(decodedCursor.createdAt)
            args.add(decodedCursor.id)
        }

        args.add(limit + 1)

        val messages = jdbcTemplate.query(
            sql,
            { rs, _ -> rs.toMessage() },
            *args.toTypedArray()
        )

        val hasMore = messages.size > limit
        val items = messages.take(limit)

        val nextCursor = if (hasMore) {
            items.last().let {
                MessageCursor(it.createdAt, it.id).encode()
            }
        } else {
            null
        }

        return MessagePage(
            items = items,
            nextCursor = nextCursor
        )
    }

    private fun ResultSet.toMessage(): Message = Message(
        id = getObject("id", UUID::class.java),
        chatId = getObject("chat_id", UUID::class.java),
        senderId = getObject("sender_id", UUID::class.java),
        content = getString("content"),
        createdAt = getObject("created_at", OffsetDateTime::class.java),
        clientMessageId = getObject("client_message_id", UUID::class.java)
    )
}
