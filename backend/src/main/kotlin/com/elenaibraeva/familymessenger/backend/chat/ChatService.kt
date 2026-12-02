package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.user.UserRepository
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class ChatService(
    private val chatRepository: ChatRepository,
    private val userRepository: UserRepository,
    private val chatMemberRepository: ChatMemberRepository,
) {

    fun listChats(userId: UUID): List<ChatResponse> = chatRepository.findAllForMember(userId)

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun createDirectChat(userId: UUID, participantId: UUID): DirectChatResult {
        if (userId == participantId) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose another participant")
        }
        if (userRepository.findById(userId) == null) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Create a user profile first")
        }
        if (userRepository.findById(participantId) == null) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Participant not found")
        }

        val insertedId = chatRepository.insertDirectChat(userId, participantId)
        if (insertedId != null) {
            chatRepository.insertDirectMembers(insertedId, userId, participantId)
        }
        // After a uniqueness conflict, this statement sees the committed winner.
        val chatId = insertedId ?: chatRepository.findDirectChatId(userId, participantId)
        val chat = checkNotNull(chatRepository.findForMember(chatId, userId))
        return DirectChatResult(chat, created = insertedId != null)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun markRead(chatId: UUID, userId: UUID, messageId: UUID): ReadStateResponse {
        if (!chatMemberRepository.lockMembership(chatId, userId)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found")
        }

        val lastReadMessageId = chatMemberRepository.advanceReadMarker(chatId, userId, messageId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found in chat")
        return ReadStateResponse(chatId, lastReadMessageId)
    }

    fun getChat(userId: UUID, chatId: UUID): ChatResponse {
        chatRepository.findForMember(chatId, userId)?.let { return it }
        if (chatRepository.exists(chatId)) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Chat membership required")
        }
        throw ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found")
    }
}

data class DirectChatResult(val chat: ChatResponse, val created: Boolean)
