package com.yourcompany.authentication.service

import com.yourcompany.authentication.model.AuthMethod
import com.yourcompany.authentication.model.AuthenticatedUser
import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.*
import javax.crypto.SecretKey

private val logger = KotlinLogging.logger {}

/**
 * Token for API access
 */
data class AccessToken(
    val value: String,
    val expiresAt: Instant
)

/**
 * Service for JWT token operations
 * This is in authentication-sdk so it can be shared across services
 */
@Service
class TokenService(
    @Value("\${authentication.jwt.secret:}") secretKey: String
) {

    private val key: SecretKey = if (secretKey.isNotBlank()) {
        Keys.hmacShaKeyFor(secretKey.toByteArray())
    } else {
        throw IllegalStateException("JWT secret must be configured")
    }

    /**
     * Validate an access token and extract user information
     * This method is used by all services to validate incoming requests
     */
    fun validateAccessToken(token: String): AuthenticatedUser? {
        return try {
            val claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .payload

            // Check token type
            if (claims.get("type", String::class.java) != "access") {
                logger.warn { "Invalid token type" }
                return null
            }

            // Extract user information
            val userId = try {
                UUID.fromString(claims.subject)
            } catch (e: Exception) {
                logger.warn { "Invalid user ID in token: ${claims.subject}" }
                return null
            }

            val email = claims.get("email", String::class.java)
                ?: run {
                    logger.warn { "Email not found in token" }
                    return null
                }

            val authMethodStr = claims.get("authMethod", String::class.java)
            val authMethod = try {
                if (authMethodStr != null) AuthMethod.valueOf(authMethodStr) else AuthMethod.PASSWORD
            } catch (e: Exception) {
                logger.warn { "Invalid auth method in token: $authMethodStr" }
                AuthMethod.PASSWORD
            }

            AuthenticatedUser(
                id = userId,
                email = email,
                roles = extractListClaim(claims, "roles"),
                permissions = extractListClaim(claims, "permissions"),
                organizationId = claims.get("organizationId", String::class.java)?.let {
                    try { UUID.fromString(it) } catch (e: Exception) { null }
                },
                authMethod = authMethod,
                authenticatedAt = claims.issuedAt?.toInstant() ?: Instant.now(),
                metadata = extractMetadata(claims)
            )
        } catch (e: io.jsonwebtoken.ExpiredJwtException) {
            logger.debug { "Token expired: ${e.message}" }
            null
        } catch (e: io.jsonwebtoken.security.SecurityException) {
            logger.warn { "Token signature validation failed: ${e.message}" }
            null
        } catch (e: io.jsonwebtoken.MalformedJwtException) {
            logger.warn { "Malformed token: ${e.message}" }
            null
        } catch (e: Exception) {
            logger.warn(e) { "Error validating token: ${e.message}" }
            null
        }
    }

    /**
     * Extract a list claim from JWT claims
     */
    @Suppress("UNCHECKED_CAST")
    private fun extractListClaim(claims: Claims, claimName: String): List<String> {
        return try {
            val claim = claims.get(claimName, List::class.java)
            claim?.map { it.toString() } ?: emptyList()
        } catch (e: Exception) {
            logger.debug { "Could not extract $claimName from claims: ${e.message}" }
            emptyList()
        }
    }

    /**
     * Extract additional metadata from claims
     */
    private fun extractMetadata(claims: Claims): Map<String, Any> {
        val metadata = mutableMapOf<String, Any>()

        // Standard claims to skip
        val standardClaims = setOf(
            "sub", "iss", "aud", "exp", "nbf", "iat", "jti",
            "type", "email", "authMethod", "roles", "permissions", "organizationId"
        )

        claims.forEach { (key, value) ->
            if (key !in standardClaims && value != null) {
                metadata[key] = value
            }
        }

        return metadata
    }

    /**
     * Validate token format without full validation (quick check)
     */
    fun isValidTokenFormat(token: String): Boolean {
        // JWT tokens have 3 parts separated by dots
        val parts = token.split(".")
        return parts.size == 3 && parts.all { it.isNotBlank() }
    }
}