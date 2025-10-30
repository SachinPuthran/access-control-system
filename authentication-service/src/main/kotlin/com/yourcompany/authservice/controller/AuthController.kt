package com.yourcompany.authservice.controller

import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.service.AuthenticationService
import com.yourcompany.authservice.dto.*
import com.yourcompany.authservice.service.AuthenticationTokenService // Updated import
import com.yourcompany.authservice.service.UserProvisioningService
import mu.KotlinLogging
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authenticationService: AuthenticationService,
    private val userProvisioningService: UserProvisioningService,
    private val tokenService: AuthenticationTokenService // Updated
) {

    @PostMapping("/register")
    suspend fun register(@RequestBody request: RegisterRequest): ResponseEntity<AuthResponse> {
        return try {
            val user = userProvisioningService.createPasswordUser(
                email = request.email,
                password = request.password,
                verified = false
            )

            val token = tokenService.generateAccessToken(
                userId = user.userId,
                email = user.email,
                authMethod = AuthMethod.PASSWORD
            )

            val refreshToken = tokenService.generateRefreshToken(user.userId)

            ResponseEntity.status(HttpStatus.CREATED).body(
                AuthResponse(
                    success = true,
                    accessToken = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    userId = user.userId
                )
            )
        } catch (e: IllegalArgumentException) {
            ResponseEntity.status(HttpStatus.CONFLICT).body(
                AuthResponse(
                    success = false,
                    error = e.message
                )
            )
        } as ResponseEntity<AuthResponse>
    }

    @PostMapping("/login")
    suspend fun login(@RequestBody request: LoginRequest): ResponseEntity<AuthResponse> {
        val authRequest = PasswordAuthRequest(
            email = request.email,
            password = request.password
        )

        val result = authenticationService.authenticate(authRequest)
        return handleAuthResult(result)
    }

    @PostMapping("/refresh")
    suspend fun refresh(@RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        val userId = tokenService.validateRefreshToken(request.refreshToken)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                AuthResponse(success = false, error = "Invalid refresh token")
            )

        val user = userProvisioningService.getUserById(userId)
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                AuthResponse(success = false, error = "User not found")
            )

        val token = tokenService.generateAccessToken(
            userId = user.userId,
            email = user.email,
            authMethod = AuthMethod.PASSWORD
        )

        val newRefreshToken = tokenService.generateRefreshToken(user.userId)

        return ResponseEntity.ok(
            AuthResponse(
                success = true,
                accessToken = token.value,
                refreshToken = newRefreshToken,
                expiresAt = token.expiresAt
            )
        )
    }

    @PostMapping("/logout")
    fun logout(@RequestHeader("Authorization") authorization: String): ResponseEntity<Map<String, Any>> {
        try {
            val token = authorization.removePrefix("Bearer ")
            val user = tokenService.validateAccessToken(token)

            if (user != null) {
                tokenService.revokeAllRefreshTokens(user.id)
            }

            return ResponseEntity.ok(mapOf("success" to true))
        } catch (e: Exception) {
            logger.error(e) { "Logout error" }
            return ResponseEntity.ok(mapOf("success" to true))
        }
    }

    @GetMapping("/me")
    fun getCurrentUser(@RequestHeader("Authorization") authorization: String): ResponseEntity<Map<String, Any>> {
        try {
            val token = authorization.removePrefix("Bearer ")
            val user = tokenService.validateAccessToken(token)
                ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    mapOf("error" to "Invalid token")
                )

            return ResponseEntity.ok(
                mapOf(
                    "id" to user.id,
                    "email" to user.email,
                    "roles" to user.roles,
                    "authMethod" to user.authMethod.name
                )
            )
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                mapOf("error" to "Internal server error")
            )
        }
    }

    private fun handleAuthResult(result: AuthenticationResult): ResponseEntity<AuthResponse> {
        return (if (result.success) {
            ResponseEntity.ok(
                AuthResponse(
                    success = true,
                    accessToken = result.token,
                    refreshToken = result.refreshToken,
                    expiresAt = result.expiresAt,
                    userId = result.userId,
                    authMethod = result.authMethod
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
            ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                AuthResponse(success = false, error = result.error?.name)
            )
        }) as ResponseEntity<AuthResponse>
    }
}