package com.elenaibraeva.familymessenger.backend.message

import com.fasterxml.jackson.annotation.JsonAlias
import java.time.OffsetDateTime
import java.util.UUID

data class SendMessageRequest(
    @JsonAlias("text") val content: String,
    val clientMessageId: UUID,
    val replyToMessageId: UUID? = null,
)

data class EditMessageRequest(val text: String)

data class MessageResponse(
    val id: UUID,
    val chatId: UUID,
    val senderId: UUID,
    val content: String?,
    val createdAt: OffsetDateTime,
    val clientMessageId: UUID,
    val editedAt: OffsetDateTime?,
    val deletedAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime,
    val deleted: Boolean,
    val revision: Long,
    val replyTo: ReplyPreview?,
) {
    val text: String? get() = content
}

fun Message.toResponse() = MessageResponse(
    id = id,
    chatId = chatId,
    senderId = senderId,
    content = content,
    createdAt = createdAt,
    clientMessageId = clientMessageId,
    editedAt = editedAt,
    deletedAt = deletedAt,
    updatedAt = deletedAt ?: editedAt ?: createdAt,
    deleted = deletedAt != null,
    revision = revision,
    replyTo = replyTo,
)

data class MessagePageResponse(val items: List<MessageResponse>, val nextCursor: String?)

fun MessagePage.toResponse() = MessagePageResponse(
    items = items.map { it.toResponse() },
    nextCursor = nextCursor
)

data class MessageChangesResponse(
    val items: List<MessageResponse>,
    val nextCursor: Long,
    val hasMore: Boolean,
)
