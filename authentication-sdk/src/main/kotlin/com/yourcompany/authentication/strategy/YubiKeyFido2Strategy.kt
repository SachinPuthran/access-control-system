package com.yourcompany.authentication.strategy

import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.repository.YubiKeyFido2CredentialRepository
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.stereotype.Component
import java.util.*

private val logger = KotlinLogging.logger {}

/**
 * YubiKey FIDO2/WebAuthn authentication
 * This extends the passkey strategy specifically for YubiKeys as cross-platform authenticators
 */
@Component
class YubiKeyFido2Strategy(
    private val passkeyAuthStrategy: PasskeyAuthStrategy, // Delegate to existing passkey logic
    private val yubiKeyFido2CredentialRepository: YubiKeyFido2CredentialRepository,
    private val userCredentialRepository: UserCredentialRepository,
    private val tokenService: TokenService
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.PASSKEY

    override suspend fun initiate(identifier: String): Map<String, Any> {
        return withContext(Dispatchers.IO) {
            val baseOptions = passkeyAuthStrategy.initiate(identifier)

            // Filter to only show YubiKey FIDO2 credentials
            val user = userCredentialRepository.findByEmail(identifier)
                ?: return@withContext mapOf("error" to "User not found")

            val yubiKeyCredentials = yubiKeyFido2CredentialRepository.findByUserId(user.userId)

            if (yubiKeyCredentials.isEmpty()) {
                return@withContext mapOf(
                    "error" to "No YubiKeys registered",
                    "canRegister" to true
                )
            }

            baseOptions + mapOf(
                "authenticatorSelection" to mapOf(
                    "authenticatorAttachment" to "cross-platform", // External security key
                    "userVerification" to "preferred"
                ),
                "allowCredentials" to yubiKeyCredentials.map {
                    mapOf(
                        "type" to "public-key",
                        "id" to it.credentialId,
                        "transports" to listOf("usb", "nfc")
                    )
                },
                "message" to "Insert and touch your YubiKey"
            )
        }
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        // Delegate to passkey strategy but track that it's a YubiKey
        if (request !is PasskeyAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        val result = passkeyAuthStrategy.authenticate(request)

        // Add YubiKey-specific metadata
        return if (result.success) {
            result.copy(
                metadata = result.metadata + mapOf("yubikey_fido2" to true)
            )
        } else {
            result
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        if (request !is PasskeyRegistrationRequest) {
            return false
        }

        // Delegate to passkey strategy
        return passkeyAuthStrategy.register(request)
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is PasskeyAuthRequest
    }

    /**
     * Get user's registered YubiKey FIDO2 keys
     */
    suspend fun getUserYubiKeyFido2Keys(userId: UUID): List<YubiKeyFido2Info> {
        return withContext(Dispatchers.IO) {
            yubiKeyFido2CredentialRepository.findByUserId(userId).map {
                YubiKeyFido2Info(
                    id = it.id,
                    credentialId = it.credentialId,
                    nickname = it.nickname ?: "YubiKey",
                    serialNumber = it.serialNumber,
                    firmwareVersion = it.firmwareVersion,
                    createdAt = it.createdAt,
                    lastUsedAt = it.lastUsedAt,
                    enabled = it.enabled
                )
            }
        }
    }
}

data class YubiKeyFido2Info(
    val id: UUID,
    val credentialId: String,
    val nickname: String,
    val serialNumber: String?,
    val firmwareVersion: String?,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
    val enabled: Boolean
)