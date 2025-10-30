package com.yourcompany.authentication.entity

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "yubikey_credentials")
data class YubiKeyCredentialEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val userId: UUID,

    @Column(unique = true, nullable = false)
    val publicId: String, // 12-character YubiKey public ID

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
)