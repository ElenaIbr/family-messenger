package com.elenaibraeva.familymessenger.backend.message

import java.time.OffsetDateTime
import java.util.UUID

data class Message(
    val id: UUID,
    val chatId: UUID,
    val senderId: UUID,
    val content: String?,
    val createdAt: OffsetDateTime,
    val clientMessageId: UUID,
    val editedAt: OffsetDateTime?,
    val deletedAt: OffsetDateTime?,
    val revision: Long,
    val replyTo: ReplyPreview?,
    val originalContentHash: String,
)

data class ReplyPreview(
    val id: UUID,
    val senderId: UUID,
    val senderName: String,
    val text: String?,
    val deleted: Boolean,
)
