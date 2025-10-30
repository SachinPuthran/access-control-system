package com.yourcompany.policyservice.service

import com.yourcompany.policyservice.dto.*
import com.yourcompany.policyservice.entity.*
import com.yourcompany.policyservice.repository.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class AdminService(
    private val serviceRepository: ServiceRepository,
    private val resourceRepository: ResourceRepository,
    private val roleRepository: RoleRepository,
    private val permissionRepository: PermissionRepository,
    private val userRoleRepository: UserRoleRepository
) {

    @Transactional
    fun createService(request: CreateServiceRequest): ServiceResponse {
        val service = ServiceEntity(
            name = request.name,
            description = request.description,
            baseUrl = request.baseUrl
        )
        val saved = serviceRepository.save(service)
        return ServiceResponse(saved.id, saved.name, saved.description, saved.baseUrl)
    }

    @Transactional
    fun createResource(request: CreateResourceRequest): ResourceResponse {
        val service = serviceRepository.findById(request.serviceId)
            .orElseThrow { IllegalArgumentException("Service not found") }

        val resource = ResourceEntity(
            service = service,
            endpoint = request.endpoint,
            method = request.method,
            visibility = request.visibility,
            description = request.description
        )
        val saved = resourceRepository.save(resource)
        return ResourceResponse(
            saved.id,
            saved.service.id,
            saved.endpoint,
            saved.method,
            saved.visibility,
            saved.description
        )
    }

    @Transactional
    fun createRole(request: CreateRoleRequest): RoleResponse {
        val role = RoleEntity(
            name = request.name,
            description = request.description
        )
        val saved = roleRepository.save(role)
        return RoleResponse(saved.id, saved.name, saved.description)
    }

    @Transactional
    fun createPermission(request: CreatePermissionRequest): PermissionResponse {
        val role = roleRepository.findById(request.roleId)
            .orElseThrow { IllegalArgumentException("Role not found") }
        val resource = resourceRepository.findById(request.resourceId)
            .orElseThrow { IllegalArgumentException("Resource not found") }

        val permission = PermissionEntity(
            role = role,
            resource = resource,
            actions = request.actions,
            conditions = request.conditions
        )
        val saved = permissionRepository.save(permission)
        return PermissionResponse(
            saved.id,
            saved.role.id,
            saved.resource.id,
            saved.actions,
            saved.conditions
        )
    }

    @Transactional
    fun assignRoleToUser(userId: UUID, roleId: UUID, organizationId: UUID?) {
        val role = roleRepository.findById(roleId)
            .orElseThrow { IllegalArgumentException("Role not found") }

        val userRole = UserRoleEntity(
            id = UserRoleId(userId, roleId),
            organizationId = organizationId
        )
        userRoleRepository.save(userRole)
    }

    fun listServices(): List<ServiceResponse> {
        return serviceRepository.findAll().map {
            ServiceResponse(it.id, it.name, it.description, it.baseUrl)
        }
    }

    fun listRoles(): List<RoleResponse> {
        return roleRepository.findAll().map {
            RoleResponse(it.id, it.name, it.description)
        }
    }
}