package com.yourcompany.authentication.strategy

import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

private val logger = KotlinLogging.logger {}

@Component
class PasswordAuthStrategy(
    private val userCredentialRepository: UserCredentialRepository,
    private val passwordEncoder: PasswordEncoder,
    private val tokenService: TokenService
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.PASSWORD

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is PasswordAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val credential = userCredentialRepository
                    .findByEmailAndAuthMethod(request.email, AuthMethod.PASSWORD)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_NOT_FOUND
                    )

                if (!credential.enabled) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_DISABLED
                    )
                }

                if (!passwordEncoder.matches(request.password, credential.credentialData)) {
                    logger.warn { "Failed password attempt for ${request.email}" }
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS
                    )
                }

                // Check if MFA is required
                val mfaEnabled = userCredentialRepository
                    .hasMfaEnabled(credential.userId)

                if (mfaEnabled) {
                    val mfaToken = tokenService.generateMfaToken(credential.userId)
                    return@withContext AuthenticationResult(
                        success = false,
                        requiresMfa = true,
                        mfaToken = mfaToken,
                        userId = credential.userId
                    )
                }

                val token = tokenService.generateAccessToken(
                    userId = credential.userId,
                    email = request.email,
                    authMethod = AuthMethod.PASSWORD
                )

                val refreshToken = tokenService.generateRefreshToken(credential.userId)

                AuthenticationResult(
                    success = true,
                    userId = credential.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.PASSWORD
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during password authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        // Password registration handled separately during user creation
        return true
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is PasswordAuthRequest
    }
}