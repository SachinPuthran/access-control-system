package com.yourcompany.authentication.strategy

import com.webauthn4j.WebAuthnManager
import com.webauthn4j.authenticator.AuthenticatorImpl
import com.webauthn4j.data.*
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.server.ServerProperty
import com.webauthn4j.util.Base64UrlUtil
import com.yourcompany.authentication.entity.BiometricCredentialEntity
import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.BiometricCredentialRepository
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.service.ChallengeService
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.time.Instant
import java.util.*
import com.yourcompany.authentication.model.AuthenticationRequest
import com.yourcompany.authentication.model.RegistrationRequest

private val logger = KotlinLogging.logger {}

/**
 * Biometric authentication using WebAuthn with platform authenticators
 * (Touch ID, Face ID, Windows Hello, Android biometrics)
 */
@Component
class BiometricAuthStrategy(
    private val biometricCredentialRepository: BiometricCredentialRepository,
    private val userCredentialRepository: UserCredentialRepository,
    private val tokenService: TokenService,
    private val challengeService: ChallengeService,
    private val webAuthnManager: WebAuthnManager,
    @Value("\${authentication.webauthn.rp-id}") private val rpId: String,
    @Value("\${authentication.webauthn.rp-name}") private val rpName: String,
    @Value("\${authentication.webauthn.rp-origin}") private val rpOrigin: String
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.PASSKEY // Biometrics use WebAuthn

    /**
     * Initiate biometric registration
     */
    suspend fun initiateRegistration(userId: UUID): Map<String, Any> = withContext(Dispatchers.IO) {
        try {
            val user = userCredentialRepository.findById(userId)
                ?: return@withContext mapOf("error" to "User not found")

            val challenge = generateChallenge()
            val challengeString = Base64UrlUtil.encodeToString(challenge)

            // Store challenge
            challengeService.storeChallenge(userId, challengeString)

            mapOf(
                "challenge" to challengeString,
                "rp" to mapOf(
                    "name" to rpName,
                    "id" to rpId
                ),
                "user" to mapOf(
                    "id" to Base64UrlUtil.encodeToString(userId.toString().toByteArray()),
                    "name" to user.email,
                    "displayName" to (user.email.substringBefore("@"))
                ),
                "pubKeyCredParams" to listOf(
                    mapOf("type" to "public-key", "alg" to -7),  // ES256
                    mapOf("type" to "public-key", "alg" to -257) // RS256
                ),
                "authenticatorSelection" to mapOf(
                    "authenticatorAttachment" to "platform", // Platform = biometric
                    "userVerification" to "required",
                    "residentKey" to "preferred",
                    "requireResidentKey" to false
                ),
                "timeout" to 60000,
                "attestation" to "direct"
            )

        } catch (e: Exception) {
            logger.error(e) { "Error initiating biometric registration" }
            mapOf("error" to "Failed to initiate registration")
        }
    }

    /**
     * Complete biometric registration
     */
    suspend fun completeRegistration(
        userId: UUID,
        request: BiometricRegistrationRequest
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            // Verify the attestation
            val verified = verifyAttestation(
                userId = userId,
                clientDataJSON = request.clientDataJSON,
                attestationObject = request.attestationObject
            )

            if (!verified) {
                logger.warn { "Failed to verify biometric attestation for user $userId" }
                return@withContext false
            }

            // Store credential
            val credential = BiometricCredentialEntity(
                userId = userId,
                credentialId = request.credentialId,
                publicKey = request.publicKey,
                counter = 0,
                authenticatorType = request.authenticatorType,
                deviceInfo = mapOf(
                    "platform" to request.platform,
                    "browser" to request.browser,
                    "deviceName" to request.deviceName
                ),
                aaguid = request.aaguid
            )

            biometricCredentialRepository.save(credential)
            logger.info { "Registered biometric credential for user $userId on ${request.platform}" }
            true

        } catch (e: Exception) {
            logger.error(e) { "Error completing biometric registration" }
            false
        }
    }

    override suspend fun initiate(identifier: String): Map<String, Any> {
        return withContext(Dispatchers.IO) {
            try {
                val user = userCredentialRepository.findByEmail(identifier)
                    ?: return@withContext mapOf("error" to "User not found")

                val credentials = biometricCredentialRepository.findByUserId(user.userId)

                if (credentials.isEmpty()) {
                    return@withContext mapOf("error" to "No biometric credentials registered")
                }

                val challenge = generateChallenge()
                val challengeString = Base64UrlUtil.encodeToString(challenge)

                // Store challenge
                challengeService.storeChallenge(user.userId, challengeString)

                mapOf(
                    "challenge" to challengeString,
                    "rpId" to rpId,
                    "allowCredentials" to credentials.map {
                        mapOf(
                            "type" to "public-key",
                            "id" to it.credentialId,
                            "transports" to listOf("internal") // Platform authenticator
                        )
                    },
                    "userVerification" to "required",
                    "timeout" to 60000
                )

            } catch (e: Exception) {
                logger.error(e) { "Error initiating biometric auth" }
                mapOf("error" to "Failed to initiate authentication")
            }
        }
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is BiometricAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val credential = biometricCredentialRepository
                    .findByCredentialId(request.credentialId)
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

                val user = userCredentialRepository.findById(credential.userId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_NOT_FOUND
                    )

                // Verify the assertion
                val verified = verifyBiometricAssertion(
                    userId = credential.userId,
                    credentialId = request.credentialId,
                    authenticatorData = request.authenticatorData,
                    clientDataJSON = request.clientDataJSON,
                    signature = request.signature,
                    publicKey = credential.publicKey,
                    counter = credential.counter
                )

                if (!verified) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_SIGNATURE
                    )
                }

                // Update counter and last used
                credential.counter++
                credential.lastUsedAt = Instant.now()
                biometricCredentialRepository.save(credential)

                val token = tokenService.generateAccessToken(
                    userId = user.userId,
                    email = user.email,
                    authMethod = AuthMethod.PASSKEY,
                    metadata = mapOf(
                        "biometric" to true,
                        "platform" to (credential.deviceInfo["platform"] ?: "unknown")
                    )
                )

                val refreshToken = tokenService.generateRefreshToken(user.userId)

                logger.info { "User authenticated via biometrics: ${user.email}" }

                AuthenticationResult(
                    success = true,
                    userId = user.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.PASSKEY,
                    metadata = mapOf(
                        "biometric" to true,
                        "credentialId" to request.credentialId
                    )
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during biometric authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        return if (request is BiometricRegistrationRequest) {
            completeRegistration(request.userId, request)
        } else {
            false
        }
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is BiometricAuthRequest
    }

    private fun verifyAttestation(
        userId: UUID,
        clientDataJSON: String,
        attestationObject: ByteArray
    ): Boolean {
        return try {
            val challenge = challengeService.getChallenge(userId)
                ?: throw IllegalStateException("Challenge not found")

            val registrationRequest = RegistrationRequest(
                attestationObject,
                clientDataJSON.toByteArray()
            )

            val serverProperty = ServerProperty(
                Origin.create(rpOrigin),
                rpId,
                DefaultChallenge(Base64UrlUtil.decode(challenge)),
                null
            )

            val registrationParameters = RegistrationParameters(
                serverProperty,
                null,
                false,
                true
            )

            val registrationData = webAuthnManager.parse(registrationRequest)
            webAuthnManager.validate(registrationData, registrationParameters)

            // Clear challenge
            challengeService.clearChallenge(userId)

            true
        } catch (e: Exception) {
            logger.error(e) { "Attestation verification failed" }
            false
        }
    }

    private fun verifyBiometricAssertion(
        userId: UUID,
        credentialId: String,
        authenticatorData: ByteArray,
        clientDataJSON: String,
        signature: ByteArray,
        publicKey: ByteArray,
        counter: Long
    ): Boolean {
        return try {
            val challenge = challengeService.getChallenge(userId)
                ?: throw IllegalStateException("Challenge not found")

            val authenticationRequest = AuthenticationRequest(
                Base64UrlUtil.decode(credentialId),
                authenticatorData,
                clientDataJSON.toByteArray(),
                signature
            )

            val serverProperty = ServerProperty(
                Origin.create(rpOrigin),
                rpId,
                DefaultChallenge(Base64UrlUtil.decode(challenge)),
                null
            )

            val authenticator = AuthenticatorImpl(
                null,
                credentialId.toByteArray(),
                publicKey.toAttestedCredentialData(),
                null,
                counter
            )

            val authenticationParameters = AuthenticationParameters(
                serverProperty,
                authenticator,
                null,
                false,
                true
            )

            val authenticationData = webAuthnManager.parse(authenticationRequest)
            webAuthnManager.validate(authenticationData, authenticationParameters)

            // Clear challenge
            challengeService.clearChallenge(userId)

            true
        } catch (e: Exception) {
            logger.error(e) { "Biometric assertion verification failed" }
            false
        }
    }

    private fun generateChallenge(): ByteArray {
        val challenge = ByteArray(32)
        SecureRandom().nextBytes(challenge)
        return challenge
    }

    private fun ByteArray.toAttestedCredentialData(): com.webauthn4j.data.attestation.authenticator.AttestedCredentialData {
        // Implementation for parsing public key
        TODO("Implement based on your key format")
    }

    /**
     * Get user's registered biometric devices
     */
    suspend fun getUserBiometricDevices(userId: UUID): List<BiometricDeviceInfo> {
        return withContext(Dispatchers.IO) {
            biometricCredentialRepository.findByUserId(userId).map {
                BiometricDeviceInfo(
                    id = it.id,
                    credentialId = it.credentialId,
                    platform = it.deviceInfo["platform"] as? String ?: "unknown",
                    deviceName = it.deviceInfo["deviceName"] as? String ?: "Unknown Device",
                    authenticatorType = it.authenticatorType,
                    createdAt = it.createdAt,
                    lastUsedAt = it.lastUsedAt,
                    enabled = it.enabled
                )
            }
        }
    }

    /**
     * Disable a biometric credential
     */
    suspend fun disableBiometricCredential(userId: UUID, credentialId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val credential = biometricCredentialRepository.findByCredentialId(credentialId)
                    ?: return@withContext false

                if (credential.userId != userId) {
                    return@withContext false
                }

                credential.enabled = false
                biometricCredentialRepository.save(credential)
                true
            } catch (e: Exception) {
                logger.error(e) { "Error disabling biometric credential" }
                false
            }
        }
    }
}

// Additional models
data class BiometricAuthRequest(
    val credentialId: String,
    val authenticatorData: ByteArray,
    val clientDataJSON: String,
    val signature: ByteArray,
    override val metadata: Map<String, Any> = emptyMap()
) : AuthenticationRequest()

data class BiometricRegistrationRequest(
    override val userId: UUID,
    val credentialId: String,
    val publicKey: ByteArray,
    val clientDataJSON: String,
    val attestationObject: ByteArray,
    val authenticatorType: String,
    val platform: String, // "ios", "android", "windows", "macos"
    val browser: String?,
    val deviceName: String,
    val aaguid: String?
) : RegistrationRequest()

data class BiometricDeviceInfo(
    val id: UUID,
    val credentialId: String,
    val platform: String,
    val deviceName: String,
    val authenticatorType: String,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
    val enabled: Boolean
)