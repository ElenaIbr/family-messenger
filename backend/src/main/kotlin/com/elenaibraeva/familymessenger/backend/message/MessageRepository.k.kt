package com.elenaibraeva.familymessenger.backend.message

import java.sql.ResultSet
import java.time.OffsetDateTime
import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class MessageRepository(private val jdbcTemplate: JdbcTemplate) {

    fun lockChat(chatId: UUID) {
        jdbcTemplate.queryForList(
            "SELECT id FROM chats WHERE id = ? FOR NO KEY UPDATE", UUID::class.java, chatId
        )
    }

    fun save(
        chatId: UUID,
        senderId: UUID,
        content: String,
        clientMessageId: UUID = UUID.randomUUID(),
        replyToMessageId: UUID? = null,
    ): Message {
        jdbcTemplate.update(
            """
            INSERT INTO messages (id, chat_id, sender_id, content, client_message_id, reply_to_message_id)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT ON CONSTRAINT messages_client_message_key DO NOTHING
            """.trimIndent(),
            UUID.randomUUID(), chatId, senderId, content, clientMessageId, replyToMessageId,
        )
        return checkNotNull(findByClientId(chatId, senderId, clientMessageId))
    }

    fun findByClientId(chatId: UUID, senderId: UUID, clientMessageId: UUID): Message? =
        query("AND message.sender_id = ? AND message.client_message_id = ?", chatId, senderId, clientMessageId)
            .singleOrNull()

    fun findById(chatId: UUID, messageId: UUID): Message? =
        query("AND message.id = ?", chatId, messageId).singleOrNull()

    fun edit(chatId: UUID, messageId: UUID, text: String): Message {
        jdbcTemplate.update(
            "UPDATE messages SET content = ?, edited_at = clock_timestamp() WHERE chat_id = ? AND id = ?",
            text, chatId, messageId,
        )
        return checkNotNull(findById(chatId, messageId))
    }

    fun delete(chatId: UUID, messageId: UUID) {
        jdbcTemplate.update(
            "UPDATE messages SET deleted_at = clock_timestamp() WHERE chat_id = ? AND id = ? AND deleted_at IS NULL",
            chatId, messageId,
        )
    }

    fun findByChatId(chatId: UUID, limit: Int = 50, cursor: String? = null): MessagePage {
        require(limit in 1..200)
        val decodedCursor = cursor?.let(MessageCursor::decode)
        val order = "ORDER BY message.created_at DESC, message.id DESC LIMIT ?"
        val messages = if (decodedCursor == null) {
            query(order, chatId, limit + 1)
        } else {
            query(
                "AND (message.created_at, message.id) < (?, ?) $order",
                chatId, decodedCursor.createdAt, decodedCursor.id, limit + 1,
            )
        }
        val items = messages.take(limit)
        val nextCursor = if (messages.size > limit) {
            items.last().let { MessageCursor(it.createdAt, it.id).encode() }
        } else {
            null
        }
        return MessagePage(items, nextCursor)
    }

    fun findChanges(chatId: UUID, cursor: Long, limit: Int): List<Message> =
        query("AND message.revision > ? ORDER BY message.revision LIMIT ?", chatId, cursor, limit + 1)

    private fun query(suffix: String, chatId: UUID, vararg args: Any): List<Message> =
        jdbcTemplate.query(
            "SELECT $MESSAGE_FIELDS FROM messages AS message $MESSAGE_REPLY_JOINS WHERE message.chat_id = ? $suffix",
            { row, _ -> row.toMessage() },
            chatId, *args,
        )
}

// The same projection is used for history, sync and chat-list previews.
internal val MESSAGE_FIELDS = """
    message.id AS message_id, message.chat_id, message.sender_id,
    CASE WHEN message.deleted_at IS NULL THEN message.content END AS message_content,
    message.created_at AS message_created_at, message.client_message_id,
    message.edited_at, message.deleted_at, message.revision,
    encode(message.original_content_hash, 'hex') AS original_content_hash,
    reply.id AS reply_id, reply.sender_id AS reply_sender_id,
    reply_sender.display_name AS reply_sender_name,
    CASE WHEN reply.deleted_at IS NULL THEN reply.content END AS reply_text,
    reply.deleted_at IS NOT NULL AS reply_deleted
""".trimIndent()

internal val MESSAGE_REPLY_JOINS = """
    LEFT JOIN messages AS reply ON reply.chat_id = message.chat_id AND reply.id = message.reply_to_message_id
    LEFT JOIN users AS reply_sender ON reply_sender.id = reply.sender_id
""".trimIndent()

internal fun ResultSet.toMessage(): Message = Message(
    id = getObject("message_id", UUID::class.java),
    chatId = getObject("chat_id", UUID::class.java),
    senderId = getObject("sender_id", UUID::class.java),
    content = getString("message_content"),
    createdAt = getObject("message_created_at", OffsetDateTime::class.java),
    clientMessageId = getObject("client_message_id", UUID::class.java),
    editedAt = getObject("edited_at", OffsetDateTime::class.java),
    deletedAt = getObject("deleted_at", OffsetDateTime::class.java),
    revision = getLong("revision"),
    originalContentHash = getString("original_content_hash"),
    replyTo = getObject("reply_id", UUID::class.java)?.let { replyId ->
        ReplyPreview(
            id = replyId,
            senderId = getObject("reply_sender_id", UUID::class.java),
            senderName = getString("reply_sender_name"),
            text = getString("reply_text"),
            deleted = getBoolean("reply_deleted"),
        )
    },
)
