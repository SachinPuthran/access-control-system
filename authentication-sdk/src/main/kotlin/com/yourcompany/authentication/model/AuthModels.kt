package com.yourcompany.authentication.model

import java.time.Instant
import java.util.UUID

/**
 * Authentication method types
 */
enum class AuthMethod {
    PASSWORD,
    PASSKEY,           // WebAuthn/FIDO2
    MAGIC_LINK,        // Passwordless email
    SMS_OTP,           // SMS one-time password
    TOTP,              // Time-based OTP (Google Authenticator)
    OAUTH,             // OAuth 2.0 / OIDC
    API_KEY,           // API key authentication
    CERTIFICATE        // Client certificate
}

/**
 * Authentication result
 */
data class AuthenticationResult(
    val success: Boolean,
    val userId: UUID? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val expiresAt: Instant? = null,
    val authMethod: AuthMethod? = null,
    val requiresMfa: Boolean = false,
    val mfaToken: String? = null,
    val error: AuthError? = null,
    val metadata: Map<String, Any> = emptyMap()
)

/**
 * Authentication request
 */
sealed class AuthenticationRequest {
    abstract val metadata: Map<String, Any>
}

data class PasswordAuthRequest(
    val email: String,
    val password: String,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class PasskeyAuthRequest(
    val credentialId: String,
    val authenticatorData: ByteArray,
    val clientDataJSON: String,
    val signature: ByteArray,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class MagicLinkAuthRequest(
    val token: String,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class OtpAuthRequest(
    val identifier: String, // email or phone
    val code: String,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class OAuthAuthRequest(
    val provider: String,
    val code: String,
    val redirectUri: String,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class ApiKeyAuthRequest(
    val apiKey: String,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

/**
 * Registration request for new auth methods
 */
sealed class RegistrationRequest {
    abstract val userId: UUID
}

data class PasskeyRegistrationRequest(
    override val userId: UUID,
    val credentialId: String,
    val publicKey: ByteArray,
    val counter: Long,
    val deviceName: String? = null,
    val authenticatorType: String
) : RegistrationRequest()

data class TotpRegistrationRequest(
    override val userId: UUID,
    val secret: String,
    val deviceName: String? = null
) : RegistrationRequest()

/**
 * Auth errors
 */
enum class AuthError {
    INVALID_CREDENTIALS,
    USER_NOT_FOUND,
    USER_DISABLED,
    INVALID_TOKEN,
    TOKEN_EXPIRED,
    MFA_REQUIRED,
    RATE_LIMIT_EXCEEDED,
    AUTHENTICATOR_NOT_FOUND,
    INVALID_SIGNATURE,
    INTERNAL_ERROR
}

/**
 * User context with auth metadata
 */
data class AuthenticatedUser(
    val id: UUID,
    val email: String,
    val roles: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val organizationId: UUID? = null,
    val authMethod: AuthMethod,
    val authenticatedAt: Instant = Instant.now(),
    val metadata: Map<String, Any> = emptyMap()
)