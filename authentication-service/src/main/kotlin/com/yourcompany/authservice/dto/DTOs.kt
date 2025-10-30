package com.yourcompany.authservice.dto

import com.yourcompany.authentication.model.AuthMethod
import java.time.Instant
import java.util.UUID

data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String? = null
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class RefreshTokenRequest(
    val refreshToken: String
)

data class SendMagicLinkRequest(
    val email: String
)

data class AuthResponse(
    val success: Boolean,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAt: Instant? = null,
    val userId: UUID? = null,
    val authMethod: AuthMethod? = null,
    val requiresMfa: Boolean = false,
    val mfaToken: String? = null,
    val error: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)