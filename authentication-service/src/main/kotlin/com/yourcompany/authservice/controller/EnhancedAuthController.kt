package com.yourcompany.authservice.controller

import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.service.AuthenticationService
import com.yourcompany.authentication.strategy.BiometricAuthStrategy
import com.yourcompany.authentication.strategy.BiometricRegistrationRequest
import com.yourcompany.authentication.strategy.GoogleOAuthStrategy
import com.yourcompany.authentication.strategy.YubiKeyOtpStrategy
import com.yourcompany.authentication.strategy.YubiKeyFido2Strategy
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1/auth")
class EnhancedAuthController(
    private val authenticationService: AuthenticationService,
    private val googleOAuthStrategy: GoogleOAuthStrategy,
    private val biometricAuthStrategy: BiometricAuthStrategy,
    private val yubiKeyOtpStrategy: YubiKeyOtpStrategy,
    private val yubiKeyFido2Strategy: YubiKeyFido2Strategy
) {

    // ============= Google OAuth =============

    @GetMapping("/oauth/google/authorize")
    suspend fun googleAuthorize(): ResponseEntity<Map<String, Any>> {
        val result = googleOAuthStrategy.initiate("")
        return ResponseEntity.ok(result)
    }

    @PostMapping("/oauth/google/callback")
    suspend fun googleCallback(
        @RequestBody request: OAuthCallbackRequest
    ): ResponseEntity<AuthResponse> {
        val authRequest = OAuthAuthRequest(
            provider = "google",
            code = request.code,
            redirectUri = request.redirectUri
        )

        val result = authenticationService.authenticate(authRequest)
        return handleAuthResult(result)
    }

    @PostMapping("/oauth/google/disconnect")
    suspend fun disconnectGoogle(
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)
        val success = googleOAuthStrategy.disconnect(userId)
        return ResponseEntity.ok(mapOf("success" to success))
    }

    // ============= Biometric Authentication =============

    @PostMapping("/biometric/register/initiate")
    suspend fun initiateBiometricRegistration(
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)
        val options = biometricAuthStrategy.initiateRegistration(userId)
        return ResponseEntity.ok(options)
    }

    @PostMapping("/biometric/register/complete")
    suspend fun completeBiometricRegistration(
        @RequestHeader("Authorization") token: String,
        @RequestBody request: BiometricRegistrationDto
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)

        val registrationRequest = BiometricRegistrationRequest(
            userId = userId,
            credentialId = request.credentialId,
            publicKey = request.publicKey,
            clientDataJSON = request.clientDataJSON,
            attestationObject = request.attestationObject,
            authenticatorType = request.authenticatorType,
            platform = request.platform,
            browser = request.browser,
            deviceName = request.deviceName,
            aaguid = request.aaguid
        )

        val success = biometricAuthStrategy.completeRegistration(userId, registrationRequest)
        return ResponseEntity.ok(mapOf("success" to success))
    }

    @PostMapping("/biometric/login/initiate")
    suspend fun initiateBiometricLogin(
        @RequestBody request: InitiateBiometricRequest
    ): ResponseEntity<Map<String, Any>> {
        val options = biometricAuthStrategy.initiate(request.email)
        return ResponseEntity.ok(options)
    }

    @PostMapping("/biometric/login/verify")
    suspend fun verifyBiometric(
        @RequestBody request: BiometricVerificationRequest
    ): ResponseEntity<AuthResponse> {
        val authRequest = BiometricAuthRequest(
            credentialId = request.credentialId,
            authenticatorData = request.authenticatorData,
            clientDataJSON = request.clientDataJSON,
            signature = request.signature
        )

        val result = authenticationService.authenticate(authRequest)
        return handleAuthResult(result)
    }

    @GetMapping("/biometric/devices")
    suspend fun getBiometricDevices(
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<List<BiometricDeviceInfo>> {
        val userId = extractUserIdFromToken(token)
        val devices = biometricAuthStrategy.getUserBiometricDevices(userId)
        return ResponseEntity.ok(devices)
    }

    @DeleteMapping("/biometric/devices/{credentialId}")
    suspend fun disableBiometricDevice(
        @RequestHeader("Authorization") token: String,
        @PathVariable credentialId: String
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)
        val success = biometricAuthStrategy.disableBiometricCredential(userId, credentialId)
        return ResponseEntity.ok(mapOf("success" to success))
    }

    // ============= YubiKey OTP =============

    @PostMapping("/yubikey/otp/register")
    suspend fun registerYubiKeyOtp(
        @RequestHeader("Authorization") token: String,
        @RequestBody request: YubiKeyOtpRegistrationDto
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)

        val registrationRequest = YubiKeyRegistrationRequest(
            userId = userId,
            otp = request.otp,
            nickname = request.nickname
        )

        val success = authenticationService.registerAuthMethod(registrationRequest)
        return ResponseEntity.ok(mapOf("success" to success))
    }

    @PostMapping("/yubikey/otp/login/initiate")
    suspend fun initiateYubiKeyOtpLogin(
        @RequestBody request: InitiateYubiKeyRequest
    ): ResponseEntity<Map<String, Any>> {
        val options = yubiKeyOtpStrategy.initiate(request.email)
        return ResponseEntity.ok(options)
    }

    @PostMapping("/yubikey/otp/login/verify")
    suspend fun verifyYubiKeyOtp(
        @RequestBody request: YubiKeyOtpVerificationRequest
    ): ResponseEntity<AuthResponse> {
        val authRequest = YubiKeyOtpRequest(otp = request.otp)
        val result = authenticationService.authenticate(authRequest)
        return handleAuthResult(result)
    }

    @GetMapping("/yubikey/otp/keys")
    suspend fun getYubiKeys(
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<List<YubiKeyInfo>> {
        val userId = extractUserIdFromToken(token)
        val keys = yubiKeyOtpStrategy.getUserYubiKeys(userId)
        return ResponseEntity.ok(keys)
    }

    @DeleteMapping("/yubikey/otp/keys/{keyId}")
    suspend fun removeYubiKey(
        @RequestHeader("Authorization") token: String,
        @PathVariable keyId: UUID
    ): ResponseEntity<Map<String, Any>> {
        val userId = extractUserIdFromToken(token)
        val success = yubiKeyOtpStrategy.removeYubiKey(userId, keyId)
        return ResponseEntity.ok(mapOf("success" to success))
    }

    // ============= YubiKey FIDO2 =============

    @GetMapping("/yubikey/fido2/keys")
    suspend fun getYubiKeyFido2Keys(
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<List<YubiKeyFido2Info>> {
        val userId = extractUserIdFromToken(token)
        val keys = yubiKeyFido2Strategy.getUserYubiKeyFido2Keys(userId)
        return ResponseEntity.ok(keys)
    }

    // Helper function
    private fun handleAuthResult(result: AuthenticationResult): ResponseEntity<AuthResponse> {
        return if (result.success) {
            ResponseEntity.ok(
                AuthResponse(
                    success = true,
                    accessToken = result.token,
                    refreshToken = result.refreshToken,
                    expiresAt = result.expiresAt,
                    authMethod = result.authMethod,
                    metadata = result.metadata
                )
            )
        } else if (result.requiresMfa) {
            ResponseEntity.ok(
                AuthResponse(
                    success = false,
                    requiresMfa = true,
                    mfaToken = result.mfaToken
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

    private fun extractUserIdFromToken(token: String): UUID {
        // Extract from JWT - implement based on your TokenService
        TODO("Implement token extraction")
    }
}

// DTOs
data class OAuthCallbackRequest(
    val code: String,
    val redirectUri: String,
    val state: String? = null
)

data class BiometricRegistrationDto(
    val credentialId: String,
    val publicKey: ByteArray,
    val clientDataJSON: String,
    val attestationObject: ByteArray,
    val authenticatorType: String,
    val platform: String,
    val browser: String?,
    val deviceName: String,
    val aaguid: String?
)

data class InitiateBiometricRequest(val email: String)

data class BiometricVerificationRequest(
    val credentialId: String,
    val authenticatorData: ByteArray,
    val clientDataJSON: String,
    val signature: ByteArray
)

data class YubiKeyOtpRegistrationDto(
    val otp: String,
    val nickname: String?
)

data class InitiateYubiKeyRequest(val email: String)

data class YubiKeyOtpVerificationRequest(val otp: String)

data class AuthResponse(
    val success: Boolean,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAt: Instant? = null,
    val authMethod: AuthMethod? = null,
    val requiresMfa: Boolean = false,
    val mfaToken: String? = null,
    val error: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)