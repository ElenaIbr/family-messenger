package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.message.MessageResponse
import com.elenaibraeva.familymessenger.backend.user.PublicUserResponse
import java.time.OffsetDateTime
import java.util.UUID

data class CreateDirectChatRequest(val participantId: UUID)

data class ChatResponse(
    val id: UUID,
    val type: String,
    val name: String?,
    val otherParticipant: PublicUserResponse?,
    val latestMessage: MessageResponse?,
    val unreadCount: Long,
    val lastActivityAt: OffsetDateTime,
)

data class MarkReadRequest(val lastReadMessageId: UUID)

data class ReadStateResponse(val chatId: UUID, val lastReadMessageId: UUID)
