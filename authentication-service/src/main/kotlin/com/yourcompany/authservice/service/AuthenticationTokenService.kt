package com.yourcompany.authservice.service

import com.yourcompany.authentication.model.AuthMethod
import com.yourcompany.authentication.model.AuthenticatedUser
import com.yourcompany.authentication.service.AccessToken
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.*
import javax.crypto.SecretKey

private val logger = KotlinLogging.logger {}

/**
 * Service for token generation and management
 * Token validation is handled by TokenService in authentication-sdk
 */
@Service
class AuthenticationTokenService(
    @Value("\${authentication.jwt.secret}") secretKey: String,
    @Value("\${authentication.jwt.access-token-expiry:3600}") private val accessTokenExpiry: Long,
    @Value("\${authentication.jwt.refresh-token-expiry:2592000}") private val refreshTokenExpiry: Long,
    private val redisTemplate: RedisTemplate<String, String>,
    private val baseTokenService: com.yourcompany.authentication.service.TokenService
) {

    private val key: SecretKey = Keys.hmacShaKeyFor(secretKey.toByteArray())

    fun generateAccessToken(
        userId: UUID,
        email: String,
        authMethod: AuthMethod,
        roles: List<String> = emptyList(),
        permissions: List<String> = emptyList(),
        organizationId: UUID? = null,
        metadata: Map<String, Any> = emptyMap()
    ): AccessToken {
        val now = Date()
        val expiration = Date(now.time + accessTokenExpiry * 1000)

        val token = Jwts.builder()
            .subject(userId.toString())
            .claim("email", email)
            .claim("authMethod", authMethod.name)
            .claim("roles", roles)
            .claim("permissions", permissions)
            .claim("organizationId", organizationId?.toString())
            .claim("type", "access")
            .apply {
                metadata.forEach { (key, value) ->
                    claim(key, value)
                }
            }
            .issuedAt(now)
            .expiration(expiration)
            .signWith(key)
            .compact()

        logger.debug { "Generated access token for user $userId" }

        return AccessToken(value = token, expiresAt = expiration.toInstant())
    }

    fun generateRefreshToken(userId: UUID): String {
        val now = Date()
        val expiration = Date(now.time + refreshTokenExpiry * 1000)
        val tokenId = UUID.randomUUID().toString()

        val token = Jwts.builder()
            .subject(userId.toString())
            .claim("type", "refresh")
            .claim("tokenId", tokenId)
            .issuedAt(now)
            .expiration(expiration)
            .signWith(key)
            .compact()

        val redisKey = "refresh_token:$userId:$tokenId"
        redisTemplate.opsForValue().set(redisKey, token, Duration.ofSeconds(refreshTokenExpiry))

        return token
    }

    fun generateMfaToken(userId: UUID): String {
        val now = Date()
        val expiration = Date(now.time + 300 * 1000)

        return Jwts.builder()
            .subject(userId.toString())
            .claim("type", "mfa")
            .issuedAt(now)
            .expiration(expiration)
            .signWith(key)
            .compact()
    }

    fun validateAccessToken(token: String): AuthenticatedUser? {
        return baseTokenService.validateAccessToken(token)
    }

    fun validateRefreshToken(token: String): UUID? {
        return try {
            val claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .payload

            if (claims.get("type", String::class.java) != "refresh") return null

            val userId = UUID.fromString(claims.subject)
            val tokenId = claims.get("tokenId", String::class.java)

            val redisKey = "refresh_token:$userId:$tokenId"
            val storedToken = redisTemplate.opsForValue().get(redisKey)

            if (storedToken == token) userId else null
        } catch (e: Exception) {
            logger.warn(e) { "Invalid refresh token" }
            null
        }
    }

    fun revokeRefreshToken(userId: UUID, tokenId: String) {
        val redisKey = "refresh_token:$userId:$tokenId"
        redisTemplate.delete(redisKey)
        logger.info { "Revoked refresh token for user $userId" }
    }

    fun revokeAllRefreshTokens(userId: UUID) {
        val pattern = "refresh_token:$userId:*"
        val keys = redisTemplate.keys(pattern)
        if (keys.isNotEmpty()) {
            redisTemplate.delete(keys)
            logger.info { "Revoked ${keys.size} refresh tokens for user $userId" }
        }
    }
}