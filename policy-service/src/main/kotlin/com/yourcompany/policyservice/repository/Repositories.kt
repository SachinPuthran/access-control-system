package com.yourcompany.policyservice.repository

import com.yourcompany.policyservice.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface ServiceRepository : JpaRepository<ServiceEntity, UUID> {
    fun findByName(name: String): ServiceEntity?
}

@Repository
interface ResourceRepository : JpaRepository<ResourceEntity, UUID> {
    fun findByEndpoint(endpoint: String): List<ResourceEntity>

    @Query("SELECT r FROM ResourceEntity r WHERE r.endpoint = :endpoint AND (:method IS NULL OR r.method = :method)")
    fun findByEndpointAndMethod(endpoint: String, method: String?): ResourceEntity?
}

@Repository
interface RoleRepository : JpaRepository<RoleEntity, UUID> {
    fun findByName(name: String): RoleEntity?
}

@Repository
interface PermissionRepository : JpaRepository<PermissionEntity, UUID> {
    fun findByRoleIdIn(roleIds: List<UUID>): List<PermissionEntity>
}

@Repository
interface UserRoleRepository : JpaRepository<UserRoleEntity, UserRoleId> {
    fun findByIdUserId(userId: UUID): List<UserRoleEntity>
}

@Repository
interface AccessLogRepository : JpaRepository<AccessLogEntity, UUID>