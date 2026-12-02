package com.elenaibraeva.familymessenger.backend.config

import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.server.ResponseStatusException

internal fun Jwt.userId(): UUID {
    val subject = subject
        ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing token subject")
    return try {
        UUID.fromString(subject).also {
            require(it.toString().equals(subject, ignoreCase = true))
        }
    } catch (_: IllegalArgumentException) {
        throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token subject")
    }
}
