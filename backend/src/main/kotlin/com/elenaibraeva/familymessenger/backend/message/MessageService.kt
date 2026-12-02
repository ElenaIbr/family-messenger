package com.elenaibraeva.familymessenger.backend.message

import com.elenaibraeva.familymessenger.backend.chat.ChatMemberRepository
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
    fun sendMessage(chatId: UUID, senderId: UUID, content: String, clientMessageId: UUID): Message {
        if (content.isBlank() || '\u0000' in content) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Message must contain valid text")
        }
        if (content.codePointCount(0, content.length) > 4000) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content exceeds 4000 characters")
        }

        requireMembership(chatId, senderId)
        val message = messageRepository.save(chatId, senderId, content, clientMessageId)
        if (message.content != content) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Client message ID already used with different content")
        }
        return message
    }

    @Transactional(readOnly = true)
    fun getMessages(chatId: UUID, userId: UUID, limit: Int, cursor: String?): MessagePage {
        if (limit !in 1..200) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 200")
        }
        requireMembership(chatId, userId)

        return try {
            messageRepository.findByChatId(chatId, limit, cursor)
        } catch (e: InvalidMessageCursorException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid message cursor", e)
        }
    }

    private fun requireMembership(chatId: UUID, userId: UUID) {
        if (!chatMemberRepository.isMember(chatId, userId)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found")
        }
    }
}
