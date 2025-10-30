package com.yourcompany.authentication.strategy

import com.yubico.client.v2.YubicoClient
import com.yubico.client.v2.exceptions.YubicoValidationFailure
import com.yubico.client.v2.exceptions.YubicoVerificationException
import com.yourcompany.authentication.entity.YubiKeyCredentialEntity
import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.repository.YubiKeyCredentialRepository
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.*

private val logger = KotlinLogging.logger {}

/**
 * YubiKey OTP authentication strategy
 * Supports YubiCloud validation and self-hosted validation servers
 */
@Component
class YubiKeyOtpStrategy(
    private val userCredentialRepository: UserCredentialRepository,
    private val yubiKeyCredentialRepository: YubiKeyCredentialRepository,
    private val tokenService: TokenService,
    @Value("\${authentication.yubikey.client-id}") private val clientId: String,
    @Value("\${authentication.yubikey.api-key}") private val apiKey: String,
    @Value("\${authentication.yubikey.validation-servers:}") private val validationServers: String?
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.API_KEY // Using API_KEY enum for hardware tokens

    private val yubicoClient: YubicoClient by lazy {
        val servers = validationServers?.split(",")?.toTypedArray()
        if (servers != null && servers.isNotEmpty()) {
            YubicoClient.getClient(clientId.toInt(), apiKey, servers)
        } else {
            YubicoClient.getClient(clientId.toInt(), apiKey)
        }
    }

    override suspend fun initiate(identifier: String): Map<String, Any> {
        return withContext(Dispatchers.IO) {
            try {
                val user = userCredentialRepository.findByEmail(identifier)
                    ?: return@withContext mapOf("error" to "User not found")

                val yubiKeys = yubiKeyCredentialRepository.findByUserId(user.userId)

                if (yubiKeys.isEmpty()) {
                    return@withContext mapOf(
                        "error" to "No YubiKeys registered",
                        "canRegister" to true
                    )
                }

                mapOf(
                    "requiresYubiKey" to true,
                    "registeredKeys" to yubiKeys.map {
                        mapOf(
                            "id" to it.id,
                            "publicId" to it.publicId,
                            "nickname" to (it.nickname ?: "YubiKey")
                        )
                    },
                    "message" to "Touch your YubiKey"
                )

            } catch (e: Exception) {
                logger.error(e) { "Error initiating YubiKey auth" }
                mapOf("error" to "Failed to initiate authentication")
            }
        }
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is YubiKeyOtpRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                // Extract public ID from OTP (first 12 characters)
                val otp = request.otp
                if (otp.length < 32 || otp.length > 48) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS,
                        metadata = mapOf("reason" to "Invalid OTP format")
                    )
                }

                val publicId = otp.substring(0, 12)

                // Find credential by public ID
                val credential = yubiKeyCredentialRepository.findByPublicId(publicId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.AUTHENTICATOR_NOT_FOUND
                    )

                if (!credential.enabled) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_DISABLED
                    )
                }

                // Validate OTP with Yubico servers
                val verificationResponse = try {
                    yubicoClient.verify(otp)
                } catch (e: YubicoValidationFailure) {
                    logger.warn { "YubiKey OTP validation failed: ${e.message}" }
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS,
                        metadata = mapOf("reason" to "OTP validation failed")
                    )
                } catch (e: YubicoVerificationException) {
                    logger.error(e) { "YubiKey verification error" }
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INTERNAL_ERROR
                    )
                }

                if (!verificationResponse.isOk) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS,
                        metadata = mapOf("reason" to verificationResponse.status.toString())
                    )
                }

                val user = userCredentialRepository.findById(credential.userId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_NOT_FOUND
                    )

                // Check for replay attacks
                val currentCounter = verificationResponse.counter
                val currentSession = verificationResponse.sessionCounter

                if (credential.lastCounter != null && currentCounter <= credential.lastCounter!!) {
                    logger.error { "Possible replay attack detected for YubiKey ${credential.publicId}" }
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS,
                        metadata = mapOf("reason" to "Counter rollback detected")
                    )
                }

                // Update credential
                credential.lastCounter = currentCounter
                credential.lastSession = currentSession
                credential.lastUsedAt = Instant.now()
                yubiKeyCredentialRepository.save(credential)

                // Generate tokens
                val token = tokenService.generateAccessToken(
                    userId = user.userId,
                    email = user.email,
                    authMethod = AuthMethod.API_KEY,
                    metadata = mapOf(
                        "yubikey" to true,
                        "publicId" to publicId
                    )
                )

                val refreshToken = tokenService.generateRefreshToken(user.userId)

                logger.info { "User authenticated via YubiKey: ${user.email}" }

                AuthenticationResult(
                    success = true,
                    userId = user.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.API_KEY,
                    metadata = mapOf(
                        "yubikey" to true,
                        "publicId" to publicId
                    )
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during YubiKey authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        if (request !is YubiKeyRegistrationRequest) {
            return false
        }

        return withContext(Dispatchers.IO) {
            try {
                // Validate the OTP to ensure it's a valid YubiKey
                val otp = request.otp
                val publicId = otp.substring(0, 12)

                val verificationResponse = try {
                    yubicoClient.verify(otp)
                } catch (e: Exception) {
                    logger.error(e) { "Error validating YubiKey during registration" }
                    return@withContext false
                }

                if (!verificationResponse.isOk) {
                    logger.warn { "Invalid OTP during YubiKey registration" }
                    return@withContext false
                }

                // Check if YubiKey is already registered
                val existing = yubiKeyCredentialRepository.findByPublicId(publicId)
                if (existing != null) {
                    logger.warn { "YubiKey $publicId already registered" }
                    return@withContext false
                }

                // Store credential
                val credential = YubiKeyCredentialEntity(
                    userId = request.userId,
                    publicId = publicId,
                    nickname = request.nickname,
                    lastCounter = verificationResponse.counter,
                    lastSession = verificationResponse.sessionCounter
                )

                yubiKeyCredentialRepository.save(credential)
                logger.info { "Registered YubiKey for user ${request.userId}" }
                true

            } catch (e: Exception) {
                logger.error(e) { "Error registering YubiKey" }
                false
            }
        }
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is YubiKeyOtpRequest
    }

    /**
     * Get user's registered YubiKeys
     */
    suspend fun getUserYubiKeys(userId: UUID): List<YubiKeyInfo> {
        return withContext(Dispatchers.IO) {
            yubiKeyCredentialRepository.findByUserId(userId).map {
                YubiKeyInfo(
                    id = it.id,
                    publicId = it.publicId,
                    nickname = it.nickname ?: "YubiKey",
                    createdAt = it.createdAt,
                    lastUsedAt = it.lastUsedAt,
                    enabled = it.enabled
                )
            }
        }
    }

    /**
     * Remove a YubiKey
     */
    suspend fun removeYubiKey(userId: UUID, keyId: UUID): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val credential = yubiKeyCredentialRepository.findById(keyId).orElse(null)
                    ?: return@withContext false

                if (credential.userId != userId) {
                    return@withContext false
                }

                yubiKeyCredentialRepository.delete(credential)
                logger.info { "Removed YubiKey for user $userId" }
                true
            } catch (e: Exception) {
                logger.error(e) { "Error removing YubiKey" }
                false
            }
        }
    }
}

// Additional models
data class YubiKeyOtpRequest(
    val otp: String, // 32-48 character OTP from YubiKey
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class YubiKeyRegistrationRequest(
    override val userId: UUID,
    val otp: String,
    val nickname: String? = null
) : RegistrationRequest()

data class YubiKeyInfo(
    val id: UUID,
    val publicId: String,
    val nickname: String,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
    val enabled: Boolean
)