package com.yourcompany.authentication.service

import com.yourcompany.authentication.model.AuthenticationRequest
import com.yourcompany.authentication.model.AuthenticationResult
import com.yourcompany.authentication.model.RegistrationRequest
import com.yourcompany.authentication.strategy.AuthenticationStrategy
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class AuthenticationService(
    private val strategies: List<AuthenticationStrategy>
) {

    /**
     * Authenticate using the appropriate strategy
     */
    suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        val strategy = strategies.firstOrNull { it.supports(request) }
            ?: return AuthenticationResult(
                success = false,
                error = com.yourcompany.authentication.model.AuthError.INVALID_CREDENTIALS
            )

        logger.debug { "Authenticating with ${strategy.authMethod}" }
        return strategy.authenticate(request)
    }

    /**
     * Initiate authentication (for multi-step flows)
     */
    suspend fun initiateAuth(method: com.yourcompany.authentication.model.AuthMethod, identifier: String): Map<String, Any> {
        val strategy = strategies.firstOrNull { it.authMethod == method }
            ?: return mapOf("error" to "Authentication method not supported")

        return strategy.initiate(identifier)
    }

    /**
     * Register a new authentication method
     */
    suspend fun registerAuthMethod(request: RegistrationRequest): Boolean {
        // Determine which strategy to use based on request type
        val strategy = when (request) {
            is com.yourcompany.authentication.model.PasskeyRegistrationRequest ->
                strategies.firstOrNull { it.authMethod == com.yourcompany.authentication.model.AuthMethod.PASSKEY }
            is com.yourcompany.authentication.model.TotpRegistrationRequest ->
                strategies.firstOrNull { it.authMethod == com.yourcompany.authentication.model.AuthMethod.TOTP }
            else -> null
        }

        return strategy?.register(request) ?: false
    }

    /**
     * Get available authentication methods for a user
     */
    suspend fun getAvailableAuthMethods(email: String): List<com.yourcompany.authentication.model.AuthMethod> {
        // Query database for user's registered auth methods
        // This is a simplified example
        return listOf(
            com.yourcompany.authentication.model.AuthMethod.PASSWORD,
            com.yourcompany.authentication.model.AuthMethod.PASSKEY,
            com.yourcompany.authentication.model.AuthMethod.MAGIC_LINK
        )
    }
}