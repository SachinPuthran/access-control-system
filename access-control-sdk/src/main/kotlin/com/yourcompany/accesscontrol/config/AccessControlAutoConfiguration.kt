package com.yourcompany.accesscontrol.config

import com.yourcompany.accesscontrol.client.PolicyClient
import com.yourcompany.accesscontrol.filter.AccessControlFilter
import com.yourcompany.authentication.service.TokenService
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.serializer.StringRedisSerializer
import org.springframework.web.reactive.function.client.WebClient

@Configuration
@EnableConfigurationProperties(AccessControlProperties::class)
class AccessControlAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    fun webClient(): WebClient {
        return WebClient.builder().build()
    }

    @Bean
    @ConditionalOnMissingBean
    fun redisTemplate(connectionFactory: RedisConnectionFactory): RedisTemplate<String, String> {
        return RedisTemplate<String, String>().apply {
            setConnectionFactory(connectionFactory)
            keySerializer = StringRedisSerializer()
            valueSerializer = StringRedisSerializer()
        }
    }

    @Bean
    @ConditionalOnMissingBean
    fun tokenService(properties: AccessControlProperties): TokenService {
        return TokenService(properties.jwt.secret)
    }

    @Bean
    fun policyClient(
        webClient: WebClient,
        redisTemplate: RedisTemplate<String, String>,
        properties: AccessControlProperties
    ): PolicyClient {
        return PolicyClient(
            webClient = webClient,
            redisTemplate = redisTemplate,
            policyServiceUrl = properties.policyServiceUrl,
            cacheTtlSeconds = properties.cacheTtlSeconds
        )
    }

    @Bean
    fun accessControlFilter(
        policyClient: PolicyClient,
        tokenService: TokenService,
        properties: AccessControlProperties
    ): AccessControlFilter {
        return AccessControlFilter(
            policyClient = policyClient,
            tokenService = tokenService,
            serviceName = properties.serviceName,
            excludedPaths = properties.excludedPaths
        )
    }
}