package com.yourcompany.authentication.strategy

import com.yourcompany.authentication.entity.MagicLinkEntity
import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.MagicLinkRepository
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.service.EmailService
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

private val logger = KotlinLogging.logger {}

@Component
class MagicLinkAuthStrategy(
    private val magicLinkRepository: MagicLinkRepository,
    private val userCredentialRepository: UserCredentialRepository,
    private val emailService: EmailService,
    private val tokenService: TokenService
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.MAGIC_LINK

    override suspend fun initiate(identifier: String): Map<String, Any> {
        return withContext(Dispatchers.IO) {
            try {
                val user = userCredentialRepository.findByEmail(identifier)
                    ?: return@withContext mapOf("error" to "User not found")

                val token = generateMagicLinkToken()
                val expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES)

                val magicLink = MagicLinkEntity(
                    userId = user.userId,
                    token = token,
                    email = identifier,
                    expiresAt = expiresAt,
                    used = false
                )

                magicLinkRepository.save(magicLink)

                // Send email with magic link
                val link = "https://example.com/auth/magic-link?token=$token"
                emailService.sendMagicLink(identifier, link)

                logger.info { "Magic link sent to $identifier" }

                mapOf(
                    "success" to true,
                    "message" to "Magic link sent to your email"
                )

            } catch (e: Exception) {
                logger.error(e) { "Error initiating magic link auth" }
                mapOf("error" to "Failed to send magic link")
            }
        }
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is MagicLinkAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val magicLink = magicLinkRepository.findByToken(request.token)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_TOKEN
                    )

                if (magicLink.used) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_TOKEN
                    )
                }

                if (magicLink.expiresAt.isBefore(Instant.now())) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.TOKEN_EXPIRED
                    )
                }

                val user = userCredentialRepository.findById(magicLink.userId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_NOT_FOUND
                    )

                // Mark as used
                magicLink.used = true
                magicLinkRepository.save(magicLink)

                val token = tokenService.generateAccessToken(
                    userId = user.userId,
                    email = user.email,
                    authMethod = AuthMethod.MAGIC_LINK
                )

                val refreshToken = tokenService.generateRefreshToken(user.userId)

                AuthenticationResult(
                    success = true,
                    userId = user.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.MAGIC_LINK
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during magic link authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        // Magic link doesn't require registration
        return true
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is MagicLinkAuthRequest
    }

    private fun generateMagicLinkToken(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}