package com.yourcompany.authentication.service

import mu.KotlinLogging
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
class ChallengeService(
    private val redisTemplate: RedisTemplate<String, String>
) {

    fun storeChallenge(userId: UUID, challenge: String, ttl: Duration = Duration.ofMinutes(5)) {
        val key = "challenge:$userId"
        redisTemplate.opsForValue().set(key, challenge, ttl)
        logger.debug { "Stored challenge for user $userId" }
    }

    fun getChallenge(userId: UUID): String? {
        val key = "challenge:$userId"
        return redisTemplate.opsForValue().get(key)
    }

    fun clearChallenge(userId: UUID) {
        val key = "challenge:$userId"
        redisTemplate.delete(key)
        logger.debug { "Cleared challenge for user $userId" }
    }

    fun storeOtp(identifier: String, code: String, ttl: Duration = Duration.ofMinutes(10)) {
        val key = "otp:$identifier"
        redisTemplate.opsForValue().set(key, code, ttl)
        logger.debug { "Stored OTP for $identifier" }
    }

    fun getOtp(identifier: String): String? {
        val key = "otp:$identifier"
        return redisTemplate.opsForValue().get(key)
    }

    fun clearOtp(identifier: String) {
        val key = "otp:$identifier"
        redisTemplate.delete(key)
        logger.debug { "Cleared OTP for $identifier" }
    }
}