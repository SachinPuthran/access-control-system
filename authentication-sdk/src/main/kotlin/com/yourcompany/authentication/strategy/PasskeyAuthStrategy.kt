package com.yourcompany.authentication.strategy

import com.webauthn4j.WebAuthnManager
import com.webauthn4j.authenticator.Authenticator
import com.webauthn4j.authenticator.AuthenticatorImpl
import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.data.*
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.Challenge
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.server.ServerProperty
import com.webauthn4j.util.Base64UrlUtil
import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.PasskeyCredentialRepository
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.service.TokenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.util.*

private val logger = KotlinLogging.logger {}

@Component
class PasskeyAuthStrategy(
    private val passkeyCredentialRepository: PasskeyCredentialRepository,
    private val userCredentialRepository: UserCredentialRepository,
    private val tokenService: TokenService,
    private val webAuthnManager: WebAuthnManager,
    private val rpId: String = "example.com",
    private val rpOrigin: String = "https://example.com"
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.PASSKEY

    override suspend fun initiate(identifier: String): Map<String, Any> {
        return withContext(Dispatchers.IO) {
            try {
                val user = userCredentialRepository.findByEmail(identifier)
                    ?: return@withContext mapOf("error" to "User not found")

                val credentials = passkeyCredentialRepository.findByUserId(user.userId)

                val challenge = generateChallenge()

                // Store challenge temporarily (use Redis in production)
                // challengeStore.save(user.userId, challenge, Duration.ofMinutes(5))

                mapOf(
                    "challenge" to Base64UrlUtil.encodeToString(challenge),
                    "rpId" to rpId,
                    "allowCredentials" to credentials.map {
                        mapOf(
                            "type" to "public-key",
                            "id" to it.credentialId
                        )
                    },
                    "userVerification" to "required",
                    "timeout" to 60000
                )

            } catch (e: Exception) {
                logger.error(e) { "Error initiating passkey auth" }
                mapOf("error" to "Failed to initiate authentication")
            }
        }
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is PasskeyAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val credential = passkeyCredentialRepository
                    .findByCredentialId(request.credentialId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.AUTHENTICATOR_NOT_FOUND
                    )

                val user = userCredentialRepository.findById(credential.userId)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.USER_NOT_FOUND
                    )

                // Verify the WebAuthn assertion
                val verified = verifyAssertion(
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

                // Update counter to prevent replay attacks
                credential.counter++
                passkeyCredentialRepository.save(credential)

                val token = tokenService.generateAccessToken(
                    userId = user.userId,
                    email = user.email,
                    authMethod = AuthMethod.PASSKEY
                )

                val refreshToken = tokenService.generateRefreshToken(user.userId)

                AuthenticationResult(
                    success = true,
                    userId = user.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.PASSKEY,
                    metadata = mapOf("credentialId" to request.credentialId)
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during passkey authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        if (request !is PasskeyRegistrationRequest) {
            return false
        }

        return withContext(Dispatchers.IO) {
            try {
                val credential = PasskeyCredentialEntity(
                    userId = request.userId,
                    credentialId = request.credentialId,
                    publicKey = request.publicKey,
                    counter = request.counter,
                    deviceName = request.deviceName,
                    authenticatorType = request.authenticatorType
                )

                passkeyCredentialRepository.save(credential)
                logger.info { "Registered passkey for user ${request.userId}" }
                true

            } catch (e: Exception) {
                logger.error(e) { "Error registering passkey" }
                false
            }
        }
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is PasskeyAuthRequest
    }

    private fun verifyAssertion(
        credentialId: String,
        authenticatorData: ByteArray,
        clientDataJSON: String,
        signature: ByteArray,
        publicKey: ByteArray,
        counter: Long
    ): Boolean {
        try {
            // Get stored challenge (from Redis/cache in production)
            val challenge = DefaultChallenge() // Replace with actual challenge

            val authenticationRequest = AuthenticationRequest(
                Base64UrlUtil.decode(credentialId),
                authenticatorData,
                clientDataJSON.toByteArray(),
                signature
            )

            val serverProperty = ServerProperty(
                Origin.create(rpOrigin),
                rpId,
                challenge,
                null
            )

            // Create authenticator from stored credential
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

            return true

        } catch (e: Exception) {
            logger.error(e) { "WebAuthn verification failed" }
            return false
        }
    }

    private fun generateChallenge(): ByteArray {
        val challenge = ByteArray(32)
        SecureRandom().nextBytes(challenge)
        return challenge
    }

    private fun ByteArray.toAttestedCredentialData(): com.webauthn4j.data.attestation.authenticator.AttestedCredentialData {
        // Parse public key to AttestedCredentialData
        // Implementation depends on your public key format
        TODO("Implement public key parsing")
    }
}