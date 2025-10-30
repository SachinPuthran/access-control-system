package com.yourcompany.authentication.entity

import com.yourcompany.authentication.model.AuthMethod
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "user_credentials")
data class UserCredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(nullable = false)
    var email: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val authMethod: AuthMethod,

    @Column(columnDefinition = "TEXT")
    var credentialData: String?, // Encrypted password, etc.

    var enabled: Boolean = true,
    var verified: Boolean = false,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "passkey_credentials")
data class PasskeyCredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val credentialId: String,

    @Column(columnDefinition = "BYTEA", nullable = false)
    val publicKey: ByteArray,

    var counter: Long,

    val deviceName: String? = null,
    val authenticatorType: String,

    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PasskeyCredentialEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

@Entity
@Table(name = "magic_links")
data class MagicLinkEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val token: String,

    val email: String,

    var used: Boolean = false,

    @Column(name = "expires_at")
    val expiresAt: Instant,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "used_at")
    var usedAt: Instant? = null
)

@Entity
@Table(name = "totp_secrets")
data class TotpSecretEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(nullable = false)
    val secret: String, // Encrypted

    val deviceName: String? = null,
    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "oauth_connections")
data class OAuthConnectionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(nullable = false)
    val provider: String, // google, github, etc.

    @Column(nullable = false)
    val providerId: String, // User ID from provider

    var accessToken: String? = null,
    var refreshToken: String? = null,

    @Column(name = "expires_at")
    var expiresAt: Instant? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "biometric_credentials")
data class BiometricCredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val credentialId: String,

    @Column(columnDefinition = "BYTEA", nullable = false)
    val publicKey: ByteArray,

    var counter: Long,

    val authenticatorType: String, // "platform" or "cross-platform"

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val deviceInfo: Map<String, Any> = emptyMap(),

    val aaguid: String? = null,

    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BiometricCredentialEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

@Entity
@Table(name = "yubikey_credentials")
data class YubiKeyCredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val publicId: String,

    val nickname: String? = null,

    var lastCounter: Int? = null,
    var lastSession: Int? = null,

    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
)

@Entity
@Table(name = "yubikey_fido2_credentials")
data class YubiKeyFido2CredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val credentialId: String,

    @Column(columnDefinition = "BYTEA", nullable = false)
    val publicKey: ByteArray,

    var counter: Long,

    val nickname: String? = null,
    val serialNumber: String? = null,
    val firmwareVersion: String? = null,

    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is YubiKeyFido2CredentialEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}