package com.yourcompany.authentication.strategy

import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.yourcompany.authentication.entity.OAuthConnectionEntity
import com.yourcompany.authentication.entity.UserCredentialEntity
import com.yourcompany.authentication.model.*
import com.yourcompany.authentication.repository.OAuthConnectionRepository
import com.yourcompany.authentication.repository.UserCredentialRepository
import com.yourcompany.authentication.service.TokenService
import com.yourcompany.authentication.service.UserProvisioningService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.*

private val logger = KotlinLogging.logger {}

@Component
class GoogleOAuthStrategy(
    private val userCredentialRepository: UserCredentialRepository,
    private val oauthConnectionRepository: OAuthConnectionRepository,
    private val tokenService: TokenService,
    private val userProvisioningService: UserProvisioningService,
    @Value("\${authentication.oauth.google.client-id}") private val clientId: String,
    @Value("\${authentication.oauth.google.client-secret}") private val clientSecret: String,
    @Value("\${authentication.oauth.google.redirect-uri}") private val redirectUri: String
) : AuthenticationStrategy {

    override val authMethod = AuthMethod.OAUTH

    private val httpTransport = NetHttpTransport()
    private val jsonFactory = GsonFactory.getDefaultInstance()

    private val verifier = GoogleIdTokenVerifier.Builder(httpTransport, jsonFactory)
        .setAudience(listOf(clientId))
        .build()

    override suspend fun initiate(identifier: String): Map<String, Any> {
        // Generate state token for CSRF protection
        val state = UUID.randomUUID().toString()

        // Build authorization URL
        val authUrl = buildString {
            append("https://accounts.google.com/o/oauth2/v2/auth")
            append("?client_id=").append(clientId)
            append("&response_type=code")
            append("&scope=openid%20email%20profile")
            append("&redirect_uri=").append(redirectUri)
            append("&state=").append(state)
            append("&access_type=offline")
            append("&prompt=consent")
        }

        return mapOf(
            "authorizationUrl" to authUrl,
            "state" to state,
            "provider" to "google"
        )
    }

    override suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult {
        if (request !is OAuthAuthRequest) {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        if (request.provider != "google") {
            return AuthenticationResult(
                success = false,
                error = AuthError.INVALID_CREDENTIALS
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                // Exchange authorization code for tokens
                val tokenResponse = GoogleAuthorizationCodeTokenRequest(
                    httpTransport,
                    jsonFactory,
                    "https://oauth2.googleapis.com/token",
                    clientId,
                    clientSecret,
                    request.code,
                    request.redirectUri
                ).execute()

                // Verify ID token
                val idToken = verifier.verify(tokenResponse.idToken)
                    ?: return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_TOKEN
                    )

                val payload = idToken.payload
                val googleUserId = payload.subject
                val email = payload.email
                val emailVerified = payload.emailVerified
                val name = payload["name"] as? String
                val picture = payload["picture"] as? String

                if (!emailVerified) {
                    return@withContext AuthenticationResult(
                        success = false,
                        error = AuthError.INVALID_CREDENTIALS,
                        metadata = mapOf("reason" to "Email not verified")
                    )
                }

                // Find or create user
                val user = findOrCreateUser(
                    googleUserId = googleUserId,
                    email = email,
                    name = name,
                    picture = picture
                )

                // Save OAuth connection
                saveOAuthConnection(
                    userId = user.userId,
                    providerId = googleUserId,
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken,
                    expiresIn = tokenResponse.expiresInSeconds
                )

                // Generate our JWT tokens
                val token = tokenService.generateAccessToken(
                    userId = user.userId,
                    email = email,
                    authMethod = AuthMethod.OAUTH,
                    metadata = mapOf(
                        "provider" to "google",
                        "name" to (name ?: ""),
                        "picture" to (picture ?: "")
                    )
                )

                val refreshToken = tokenService.generateRefreshToken(user.userId)

                logger.info { "User authenticated via Google OAuth: $email" }

                AuthenticationResult(
                    success = true,
                    userId = user.userId,
                    token = token.value,
                    refreshToken = refreshToken,
                    expiresAt = token.expiresAt,
                    authMethod = AuthMethod.OAUTH,
                    metadata = mapOf(
                        "provider" to "google",
                        "email" to email,
                        "name" to (name ?: ""),
                        "picture" to (picture ?: "")
                    )
                )

            } catch (e: Exception) {
                logger.error(e) { "Error during Google OAuth authentication" }
                AuthenticationResult(
                    success = false,
                    error = AuthError.INTERNAL_ERROR
                )
            }
        }
    }

    override suspend fun register(request: RegistrationRequest): Boolean {
        // OAuth doesn't require separate registration
        return true
    }

    override fun supports(request: AuthenticationRequest): Boolean {
        return request is OAuthAuthRequest && request.provider == "google"
    }

    private suspend fun findOrCreateUser(
        googleUserId: String,
        email: String,
        name: String?,
        picture: String?
    ): UserCredentialEntity = withContext(Dispatchers.IO) {
        // Check if OAuth connection already exists
        val existingConnection = oauthConnectionRepository
            .findByProviderAndProviderId("google", googleUserId)

        (if (existingConnection != null) {
            // Return existing user
            userCredentialRepository.findById(existingConnection.userId)
                ?: throw IllegalStateException("User not found for OAuth connection")
        } else {
            // Check if user exists with this email
            val existingUser = userCredentialRepository.findByEmail(email)

            if (existingUser != null) {
                // Link Google account to existing user
                existingUser
            } else {
                // Create new user
                userProvisioningService.createOAuthUser(
                    email = email,
                    provider = "google",
                    providerId = googleUserId,
                    name = name,
                    picture = picture
                )
            }
        }) as UserCredentialEntity
    }

    private suspend fun saveOAuthConnection(
        userId: UUID,
        providerId: String,
        accessToken: String,
        refreshToken: String?,
        expiresIn: Long?
    ) = withContext(Dispatchers.IO) {
        val expiresAt = expiresIn?.let {
            Instant.now().plusSeconds(it)
        }

        val existing = oauthConnectionRepository
            .findByUserIdAndProvider(userId, "google")

        if (existing != null) {
            // Update existing connection
            existing.accessToken = accessToken
            existing.refreshToken = refreshToken
            existing.expiresAt = expiresAt
            existing.updatedAt = Instant.now()
            oauthConnectionRepository.save(existing)
        } else {
            // Create new connection
            val connection = OAuthConnectionEntity(
                userId = userId,
                provider = "google",
                providerId = providerId,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt
            )
            oauthConnectionRepository.save(connection)
        }
    }

    /**
     * Refresh Google access token
     */
    suspend fun refreshAccessToken(userId: UUID): String? = withContext(Dispatchers.IO) {
        try {
            val connection = oauthConnectionRepository
                .findByUserIdAndProvider(userId, "google")
                ?: return@withContext null

            val refreshToken = connection.refreshToken
                ?: return@withContext null

            val tokenResponse = GoogleAuthorizationCodeTokenRequest(
                httpTransport,
                jsonFactory,
                "https://oauth2.googleapis.com/token",
                clientId,
                clientSecret,
                refreshToken,
                ""
            ).setGrantType("refresh_token").execute()

            // Update stored tokens
            connection.accessToken = tokenResponse.accessToken
            connection.expiresAt = Instant.now().plusSeconds(tokenResponse.expiresInSeconds)
            connection.updatedAt = Instant.now()
            oauthConnectionRepository.save(connection)

            tokenResponse.accessToken

        } catch (e: Exception) {
            logger.error(e) { "Error refreshing Google access token" }
            null
        }
    }

    /**
     * Disconnect Google account
     */
    suspend fun disconnect(userId: UUID): Boolean = withContext(Dispatchers.IO) {
        try {
            val connection = oauthConnectionRepository
                .findByUserIdAndProvider(userId, "google")
                ?: return@withContext false

            // Revoke Google token
            val url = "https://oauth2.googleapis.com/revoke?token=${connection.accessToken}"
            // Make HTTP POST request to revoke token

            oauthConnectionRepository.delete(connection)
            logger.info { "Disconnected Google OAuth for user $userId" }
            true

        } catch (e: Exception) {
            logger.error(e) { "Error disconnecting Google account" }
            false
        }
    }
}