package com.yourcompany.policyservice.service

import com.yourcompany.accesscontrol.model.AccessDecision
import com.yourcompany.accesscontrol.model.AccessRequest
import com.yourcompany.accesscontrol.model.Permission
import com.yourcompany.policyservice.entity.AccessLogEntity
import com.yourcompany.policyservice.entity.Visibility
import com.yourcompany.policyservice.repository.*
import mu.KotlinLogging
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
class PolicyEvaluationService(
    private val resourceRepository: ResourceRepository,
    private val userRoleRepository: UserRoleRepository,
    private val permissionRepository: PermissionRepository,
    private val accessLogRepository: AccessLogRepository
) {

    @Transactional
    fun evaluate(request: AccessRequest): AccessDecision {
        logger.debug { "Evaluating access for: $request" }

        try {
            // Extract endpoint from resource (format: service:endpoint)
            val endpoint = request.resource.substringAfter(":")

            // Find resource
            val resource = resourceRepository.findByEndpointAndMethod(endpoint, null)

            if (resource == null) {
                logger.warn { "Resource not found: ${request.resource}" }
                return logAndReturn(request, false, "Resource not found")
            }

            // Check if public endpoint
            if (resource.visibility == Visibility.PUBLIC && request.action == "read") {
                return logAndReturn(request, true, "Public endpoint", resource.id)
            }

            // Check if anonymous user trying to access non-public
            if (request.userId == "anonymous") {
                return logAndReturn(request, false, "Authentication required", resource.id)
            }

            // Get user roles
            val userId = try {
                UUID.fromString(request.userId)
            } catch (e: Exception) {
                return logAndReturn(request, false, "Invalid user ID", resource.id)
            }

            val userRoles = userRoleRepository.findByIdUserId(userId)

            if (userRoles.isEmpty()) {
                return logAndReturn(request, false, "No roles assigned", resource.id)
            }

            val roleIds = userRoles.map { it.id.roleId }

            // Get permissions for user's roles
            val permissions = permissionRepository.findByRoleIdIn(roleIds)

            val matchingPermissions = permissions.filter { perm ->
                perm.resource.id == resource.id && request.action in perm.actions
            }

            if (matchingPermissions.isEmpty()) {
                return logAndReturn(request, false, "No matching permissions", resource.id)
            }

            // Check conditions
            for (permission in matchingPermissions) {
                if (permission.conditions != null) {
                    if (!evaluateConditions(permission.conditions, request.context)) {
                        continue
                    }
                }

                // Permission granted
                val decision = AccessDecision(
                    allowed = true,
                    reason = "Permission granted",
                    permission = Permission(
                        resource = resource.endpoint,
                        actions = permission.actions
                    )
                )

                logAccess(request, true, "Permission granted", resource.id)
                return decision
            }

            return logAndReturn(request, false, "Conditions not met", resource.id)

        } catch (e: Exception) {
            logger.error(e) { "Error evaluating policy" }
            return logAndReturn(request, false, "Internal error: ${e.message}")
        }
    }

    private fun evaluateConditions(conditions: Map<String, Any>, context: Map<String, Any>): Boolean {
        // Example condition evaluation
        if (conditions["ownerOnly"] == true) {
            val resourceOwnerId = context["resourceOwnerId"] as? String
            val userId = context["userId"] as? String
            if (resourceOwnerId != userId) {
                return false
            }
        }

        if (conditions["organizationMatch"] == true) {
            val resourceOrgId = context["resourceOrganizationId"] as? String
            val userOrgId = context["organizationId"] as? String
            if (resourceOrgId != userOrgId) {
                return false
            }
        }

        if (conditions.containsKey("requiredRole")) {
            val requiredRole = conditions["requiredRole"] as String
            val userRoles = context["roles"] as? List<String> ?: emptyList()
            if (requiredRole !in userRoles) {
                return false
            }
        }

        return true
    }

    private fun logAndReturn(
        request: AccessRequest,
        allowed: Boolean,
        reason: String,
        resourceId: UUID? = null
    ): AccessDecision {
        logAccess(request, allowed, reason, resourceId)
        return AccessDecision(allowed = allowed, reason = reason)
    }

    private fun logAccess(
        request: AccessRequest,
        allowed: Boolean,
        reason: String,
        resourceId: UUID? = null
    ) {
        try {
            val userId = try {
                UUID.fromString(request.userId)
            } catch (e: Exception) {
                UUID.randomUUID() // Fallback for anonymous
            }

            val resource = resourceId?.let { resourceRepository.findById(it).orElse(null) }

            val log = AccessLogEntity(
                userId = userId,
                resource = resource,
                action = request.action,
                allowed = allowed,
                reason = reason,
                ipAddress = request.context["ip"] as? String,
                userAgent = request.context["userAgent"] as? String
            )

            accessLogRepository.save(log)
        } catch (e: Exception) {
            logger.error(e) { "Error logging access" }
        }
    }
}