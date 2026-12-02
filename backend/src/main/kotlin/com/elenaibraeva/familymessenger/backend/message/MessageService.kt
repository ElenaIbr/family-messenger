package com.elenaibraeva.familymessenger.backend.message

import com.elenaibraeva.familymessenger.backend.chat.ChatMemberRepository
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class MessageService(
    private val messageRepository: MessageRepository,
    private val chatMemberRepository: ChatMemberRepository,
) {

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun sendMessage(
        chatId: UUID,
        senderId: UUID,
        content: String,
        clientMessageId: UUID,
        replyToMessageId: UUID?,
    ): Message {
        validateText(content)
        requireMembership(chatId, senderId)
        messageRepository.lockChat(chatId)

        messageRepository.findByClientId(chatId, senderId, clientMessageId)?.let { existing ->
            val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.toByteArray()))
            if (existing.originalContentHash != hash || existing.replyTo?.id != replyToMessageId) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Client message ID already used with a different payload")
            }
            return existing
        }

        if (replyToMessageId != null) {
            val target = findMessage(chatId, replyToMessageId)
            if (target.deletedAt != null) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Cannot reply to a deleted message")
            }
        }
        return messageRepository.save(chatId, senderId, content, clientMessageId, replyToMessageId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun editMessage(chatId: UUID, userId: UUID, messageId: UUID, text: String): Message {
        validateText(text)
        val message = lockOwnedMessage(chatId, userId, messageId)
        if (message.deletedAt != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Cannot edit a deleted message")
        }
        return messageRepository.edit(chatId, messageId, text)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun deleteMessage(chatId: UUID, userId: UUID, messageId: UUID) {
        lockOwnedMessage(chatId, userId, messageId)
        messageRepository.delete(chatId, messageId)
    }

    @Transactional(readOnly = true)
    fun getChanges(chatId: UUID, userId: UUID, cursor: Long, limit: Int): MessageChangesResponse {
        if (cursor < 0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid change cursor")
        }
        validateLimit(limit)
        requireMembership(chatId, userId)

        val changes = messageRepository.findChanges(chatId, cursor, limit)
        val items = changes.take(limit)
        return MessageChangesResponse(
            items = items.map { it.toResponse() },
            nextCursor = items.lastOrNull()?.revision ?: cursor,
            hasMore = changes.size > limit,
        )
    }

    @Transactional(readOnly = true)
    fun getMessages(chatId: UUID, userId: UUID, limit: Int, cursor: String?): MessagePage {
        validateLimit(limit)
        requireMembership(chatId, userId)

        return try {
            messageRepository.findByChatId(chatId, limit, cursor)
        } catch (e: InvalidMessageCursorException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid message cursor", e)
        }
    }

    private fun validateText(text: String) {
        if (text.isBlank() || '\u0000' in text) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Message must contain valid text")
        }
        if (text.codePointCount(0, text.length) > 4000) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content exceeds 4000 characters")
        }
    }

    private fun validateLimit(limit: Int) {
        if (limit !in 1..200) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 200")
        }
    }

    private fun lockOwnedMessage(chatId: UUID, userId: UUID, messageId: UUID): Message {
        requireMembership(chatId, userId)
        messageRepository.lockChat(chatId)
        val message = findMessage(chatId, messageId)
        if (message.senderId != userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Only the sender can change this message")
        }
        return message
    }

    private fun findMessage(chatId: UUID, messageId: UUID): Message =
        messageRepository.findById(chatId, messageId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found in chat")

    private fun requireMembership(chatId: UUID, userId: UUID) {
        if (!chatMemberRepository.isMember(chatId, userId)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found")
        }
    }
}
