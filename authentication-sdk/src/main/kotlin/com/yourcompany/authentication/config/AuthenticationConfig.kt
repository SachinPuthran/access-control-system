package com.yourcompany.authentication.config

import com.webauthn4j.WebAuthnManager
import com.webauthn4j.converter.util.ObjectConverter
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

@Configuration
class AuthenticationConfig {

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BCryptPasswordEncoder(12)
    }

    @Bean
    fun webAuthnManager(): WebAuthnManager {
        return WebAuthnManager.createNonStrictWebAuthnManager()
    }

    @Bean
    fun objectConverter(): ObjectConverter {
        return ObjectConverter()
    }
}

@ConfigurationProperties(prefix = "authentication")
data class AuthenticationProperties(
    val jwt: JwtConfig = JwtConfig(),
    val passkey: PasskeyConfig = PasskeyConfig(),
    val magicLink: MagicLinkConfig = MagicLinkConfig(),
    val oauth: OAuthConfig = OAuthConfig()
)

data class JwtConfig(
    val secret: String = "your-secret-key",
    val accessTokenExpiry: Long = 3600, // seconds
    val refreshTokenExpiry: Long = 2592000 // 30 days
)

data class PasskeyConfig(
    val rpId: String = "example.com",
    val rpName: String = "Example App",
    val rpOrigin: String = "https://example.com"
)

data class MagicLinkConfig(
    val expiryMinutes: Long = 15,
    val baseUrl: String = "https://example.com"
)

data class OAuthConfig(
    val providers: Map<String, OAuthProvider> = emptyMap()
)

data class OAuthProvider(
    val clientId: String,
    val clientSecret: String,
    val authorizationUri: String,
    val tokenUri: String,
    val userInfoUri: String
)