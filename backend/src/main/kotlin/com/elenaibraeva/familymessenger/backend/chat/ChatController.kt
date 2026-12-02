package com.elenaibraeva.familymessenger.backend.chat

import com.elenaibraeva.familymessenger.backend.config.userId
import java.net.URI
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/chats")
class ChatController(private val chatService: ChatService) {

    @GetMapping
    fun listChats(@AuthenticationPrincipal jwt: Jwt): List<ChatResponse> =
        chatService.listChats(jwt.userId())

    @PostMapping("/direct")
    fun createDirectChat(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestBody request: CreateDirectChatRequest,
    ): ResponseEntity<ChatResponse> {
        val (chat, created) = chatService.createDirectChat(jwt.userId(), request.participantId)
        if (created) {
            return ResponseEntity.created(URI.create("/api/v1/chats/${chat.id}")).body(chat)
        }
        return ResponseEntity.ok(chat)
    }

    @GetMapping("/{chatId}")
    fun getChat(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
    ): ChatResponse = chatService.getChat(jwt.userId(), chatId)

    @PutMapping("/{chatId}/read")
    fun markRead(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @RequestBody request: MarkReadRequest,
    ): ReadStateResponse = chatService.markRead(chatId, jwt.userId(), request.lastReadMessageId)
}
