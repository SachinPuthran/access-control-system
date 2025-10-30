package com.yourcompany.policyservice.controller

import com.yourcompany.policyservice.dto.*
import com.yourcompany.policyservice.service.AdminService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin")
class AdminController(
    private val adminService: AdminService
) {

    @PostMapping("/services")
    fun createService(@RequestBody request: CreateServiceRequest): ResponseEntity<ServiceResponse> {
        val service = adminService.createService(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(service)
    }

    @PostMapping("/resources")
    fun createResource(@RequestBody request: CreateResourceRequest): ResponseEntity<ResourceResponse> {
        val resource = adminService.createResource(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(resource)
    }

    @PostMapping("/roles")
    fun createRole(@RequestBody request: CreateRoleRequest): ResponseEntity<RoleResponse> {
        val role = adminService.createRole(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(role)
    }

    @PostMapping("/permissions")
    fun createPermission(@RequestBody request: CreatePermissionRequest): ResponseEntity<PermissionResponse> {
        val permission = adminService.createPermission(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(permission)
    }

    @PostMapping("/users/{userId}/roles")
    fun assignRole(
        @PathVariable userId: UUID,
        @RequestBody request: AssignRoleRequest
    ): ResponseEntity<Map<String, Any>> {
        adminService.assignRoleToUser(userId, request.roleId, request.organizationId)
        return ResponseEntity.ok(mapOf("success" to true))
    }

    @GetMapping("/services")
    fun listServices(): ResponseEntity<List<ServiceResponse>> {
        return ResponseEntity.ok(adminService.listServices())
    }

    @GetMapping("/roles")
    fun listRoles(): ResponseEntity<List<RoleResponse>> {
        return ResponseEntity.ok(adminService.listRoles())
    }
}