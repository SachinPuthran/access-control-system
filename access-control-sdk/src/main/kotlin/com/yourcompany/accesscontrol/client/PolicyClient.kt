package com.yourcompany.accesscontrol.client

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.yourcompany.accesscontrol.model.AccessDecision
import com.yourcompany.accesscontrol.model.AccessRequest
import mu.KotlinLogging
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.bodyToMono
import reactor.core.publisher.Mono
import java.time.Duration

private val logger = KotlinLogging.logger {}

class PolicyClient(
    private val webClient: WebClient,
    private val redisTemplate: RedisTemplate<String, String>,
    private val policyServiceUrl: String,
    private val cacheTtlSeconds: Long = 60
) {
    private val objectMapper: ObjectMapper = jacksonObjectMapper()

    fun checkAccess(request: AccessRequest): AccessDecision {
        return checkAccessAsync(request).block()
            ?: AccessDecision(allowed = false, reason = "Policy service unavailable")
    }

    fun checkAccessAsync(request: AccessRequest): Mono<AccessDecision> {
        // Check cache first
        val cacheKey = buildCacheKey(request)
        val cached = getCachedDecision(cacheKey)

        if (cached != null) {
            logger.debug { "Cache hit for $cacheKey" }
            return Mono.just(cached)
        }

        // Query policy service
        return webClient.post()
            .uri("$policyServiceUrl/api/v1/evaluate")
            .bodyValue(request)
            .retrieve()
            .bodyToMono<AccessDecision>()
            .timeout(Duration.ofSeconds(5))
            .doOnNext { decision ->
                cacheDecision(cacheKey, decision)
            }
            .doOnError { error ->
                logger.error(error) { "Error checking access: ${error.message}" }
            }
            .onErrorReturn(AccessDecision(allowed = false, reason = "Policy service error"))
    }

    private fun buildCacheKey(request: AccessRequest): String {
        return "acl:${request.userId}:${request.service}:${request.resource}:${request.action}"
    }

    private fun getCachedDecision(key: String): AccessDecision? {
        return try {
            val cached = redisTemplate.opsForValue().get(key)
            cached?.let { objectMapper.readValue<AccessDecision>(it) }
        } catch (e: Exception) {
            logger.warn { "Cache read error: ${e.message}" }
            null
        }
    }

    private fun cacheDecision(key: String, decision: AccessDecision) {
        try {
            val json = objectMapper.writeValueAsString(decision)
            redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(cacheTtlSeconds))
        } catch (e: Exception) {
            logger.warn { "Cache write error: ${e.message}" }
        }
    }

    fun invalidateCache(userId: String? = null, resource: String? = null) {
        try {
            val pattern = buildCachePattern(userId, resource)
            val keys = redisTemplate.keys(pattern)
            if (keys.isNotEmpty()) {
                redisTemplate.delete(keys)
                logger.info { "Invalidated ${keys.size} cache entries" }
            }
        } catch (e: Exception) {
            logger.error(e) { "Error invalidating cache" }
        }
    }

    private fun buildCachePattern(userId: String?, resource: String?): String {
        return when {
            userId != null && resource != null -> "acl:$userId:*:$resource:*"
            userId != null -> "acl:$userId:*"
            resource != null -> "acl:*:*:$resource:*"
            else -> "acl:*"
        }
    }
}