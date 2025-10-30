package com.yourcompany.policyservice.entity

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "services")
data class ServiceEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(unique = true, nullable = false)
    val name: String,

    val description: String? = null,
    val baseUrl: String? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "resources")
data class ResourceEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    val service: ServiceEntity,

    @Column(nullable = false)
    val endpoint: String,

    val method: String? = null,

    @Enumerated(EnumType.STRING)
    val visibility: Visibility = Visibility.INTERNAL,

    val description: String? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

enum class Visibility {
    PUBLIC, INTERNAL, PARTNER
}

@Entity
@Table(name = "roles")
data class RoleEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(unique = true, nullable = false)
    val name: String,

    val description: String? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "permissions")
data class PermissionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    val role: RoleEntity,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resource_id")
    val resource: ResourceEntity,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    val actions: List<String>,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val conditions: Map<String, Any>? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "user_roles")
data class UserRoleEntity(
    @EmbeddedId
    val id: UserRoleId,

    val organizationId: UUID? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Embeddable
data class UserRoleId(
    val userId: UUID,

    @Column(name = "role_id")
    val roleId: UUID
) : java.io.Serializable

@Entity
@Table(name = "access_logs")
data class AccessLogEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    val userId: UUID,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resource_id")
    val resource: ResourceEntity? = null,

    val action: String,
    val allowed: Boolean,
    val reason: String? = null,

    val ipAddress: String? = null,
    val userAgent: String? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)