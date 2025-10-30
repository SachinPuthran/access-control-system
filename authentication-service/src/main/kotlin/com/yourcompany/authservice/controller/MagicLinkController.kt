package com.yourcompany.authservice.controller

import com.yourcompany.authentication.model.MagicLinkAuthRequest
import com.yourcompany.authentication.service.AuthenticationService
import com.yourcompany.authentication.strategy.MagicLinkAuthStrategy
import com.yourcompany.authservice.dto.AuthResponse
import com.yourcompany.authservice.dto.SendMagicLinkRequest
import mu.KotlinLogging
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/api/v1/auth/magic-link")
class MagicLinkController(
    private val authenticationService: AuthenticationService,
    private val magicLinkAuthStrategy: MagicLinkAuthStrategy
) {

    @PostMapping("/send")
    suspend fun sendMagicLink(
        @RequestBody request: SendMagicLinkRequest
    ): ResponseEntity<Map<String, Any>> {
        val result = magicLinkAuthStrategy.initiate(request.email)
        return ResponseEntity.ok(result)
    }

    @PostMapping("/verify")
    suspend fun verifyMagicLink(
        @RequestParam token: String
    ): ResponseEntity<AuthResponse> {
        val authRequest = MagicLinkAuthRequest(token = token)
        val result = authenticationService.authenticate(authRequest)

        return if (result.success) {
            ResponseEntity.ok(
                AuthResponse(
                    success = true,
                    accessToken = result.token,
                    refreshToken = result.refreshToken,
                    expiresAt = result.expiresAt,
                    userId = result.userId
                )
            )
        } else {
            ResponseEntity.status(401).body(
                AuthResponse(
                    success = false,
                    error = result.error?.name
                )
            )
        }
    }
}