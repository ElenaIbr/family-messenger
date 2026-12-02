package com.elenaibraeva.familymessenger.backend.user

import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/users")
class UserSearchController(
    private val userService: UserService,
) {

    @GetMapping
    fun searchUsers(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestParam query: String,
    ): List<PublicUserResponse> {
        val currentUserId = UUID.fromString(jwt.subject)

        return userService.searchUsers(
            currentUserId = currentUserId,
            query = query,
        )
    }
}
