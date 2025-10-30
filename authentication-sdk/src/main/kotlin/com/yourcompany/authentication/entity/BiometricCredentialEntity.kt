package com.yourcompany.authentication.entity

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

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

    val aaguid: String? = null, // Authenticator Attestation GUID

    var enabled: Boolean = true,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
)