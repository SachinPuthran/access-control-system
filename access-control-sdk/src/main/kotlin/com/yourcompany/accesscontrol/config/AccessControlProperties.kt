package com.yourcompany.accesscontrol.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "access-control")
data class AccessControlProperties(
    val serviceName: String,
    val policyServiceUrl: String,
    val cacheTtlSeconds: Long = 60,
    val excludedPaths: List<String> = listOf("/actuator/**", "/error"),
    val jwt: JwtProperties = JwtProperties()
)

data class JwtProperties(
    val secret: String = "your-secret-key-change-this-in-production"
)