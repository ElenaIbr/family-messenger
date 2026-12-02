package com.elenaibraeva.familymessenger.backend.message

import com.elenaibraeva.familymessenger.backend.config.userId
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/chats/{chatId}/messages")
class MessageController(private val messageService: MessageService) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun sendMessage(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @RequestBody request: SendMessageRequest,
    ): MessageResponse = messageService.sendMessage(
        chatId = chatId,
        senderId = jwt.userId(),
        content = request.content,
        clientMessageId = request.clientMessageId,
        replyToMessageId = request.replyToMessageId,
    ).toResponse()

    @GetMapping
    fun getMessages(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @RequestParam(defaultValue = "50") limit: Int,
        @RequestParam(required = false) cursor: String?,
    ): MessagePageResponse = messageService.getMessages(
        chatId = chatId,
        userId = jwt.userId(),
        limit = limit,
        cursor = cursor,
    ).toResponse()

    @PatchMapping("/{messageId}")
    fun editMessage(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @PathVariable messageId: UUID,
        @RequestBody request: EditMessageRequest,
    ): MessageResponse = messageService.editMessage(chatId, jwt.userId(), messageId, request.text).toResponse()

    @DeleteMapping("/{messageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteMessage(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @PathVariable messageId: UUID,
    ) {
        messageService.deleteMessage(chatId, jwt.userId(), messageId)
    }

    @GetMapping("/changes")
    fun getChanges(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable chatId: UUID,
        @RequestParam(defaultValue = "0") cursor: Long,
        @RequestParam(defaultValue = "50") limit: Int,
    ): MessageChangesResponse = messageService.getChanges(chatId, jwt.userId(), cursor, limit)
}
