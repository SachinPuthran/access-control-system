package com.yourcompany.policyservice.dto

import com.yourcompany.policyservice.entity.Visibility
import java.util.UUID

data class CreateServiceRequest(
    val name: String,
    val description: String? = null,
    val baseUrl: String? = null
)

data class ServiceResponse(
    val id: UUID,
    val name: String,
    val description: String?,
    val baseUrl: String?
)

data class CreateResourceRequest(
    val serviceId: UUID,
    val endpoint: String,
    val method: String? = null,
    val visibility: Visibility,
    val description: String? = null
)

data class ResourceResponse(
    val id: UUID,
    val serviceId: UUID,
    val endpoint: String,
    val method: String?,
    val visibility: Visibility,
    val description: String?
)

data class CreateRoleRequest(
    val name: String,
    val description: String? = null
)

data class RoleResponse(
    val id: UUID,
    val name: String,
    val description: String?
)

data class CreatePermissionRequest(
    val roleId: UUID,
    val resourceId: UUID,
    val actions: List<String>,
    val conditions: Map<String, Any>? = null
)

data class PermissionResponse(
    val id: UUID,
    val roleId: UUID,
    val resourceId: UUID,
    val actions: List<String>,
    val conditions: Map<String, Any>?
)

data class AssignRoleRequest(
    val roleId: UUID,
    val organizationId: UUID? = null
)