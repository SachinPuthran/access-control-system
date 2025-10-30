package com.yourcompany.accesscontrol.extension

import com.yourcompany.accesscontrol.filter.AccessControlFilter
import com.yourcompany.accesscontrol.model.AccessDecision
import com.yourcompany.authentication.model.AuthenticatedUser
import jakarta.servlet.http.HttpServletRequest

/**
 * Get the authenticated user from the request
 * Returns null if the request is anonymous
 */
fun HttpServletRequest.getAuthenticatedUser(): AuthenticatedUser? {
    return this.getAttribute(AccessControlFilter.USER_CONTEXT_ATTRIBUTE) as? AuthenticatedUser
}

/**
 * Get the authenticated user or throw an exception if not present
 * Use this when you expect the user to be authenticated
 */
fun HttpServletRequest.requireAuthenticatedUser(): AuthenticatedUser {
    return getAuthenticatedUser()
        ?: throw IllegalStateException("User is not authenticated")
}

/**
 * Get the access decision for this request
 */
fun HttpServletRequest.getAccessDecision(): AccessDecision? {
    return this.getAttribute(AccessControlFilter.ACCESS_DECISION_ATTRIBUTE) as? AccessDecision
}

/**
 * Check if the current user has a specific role
 */
fun HttpServletRequest.hasRole(role: String): Boolean {
    return getAuthenticatedUser()?.roles?.contains(role) ?: false
}

/**
 * Check if the current user has any of the specified roles
 */
fun HttpServletRequest.hasAnyRole(vararg roles: String): Boolean {
    val userRoles = getAuthenticatedUser()?.roles ?: return false
    return roles.any { it in userRoles }
}

/**
 * Check if the current user has all of the specified roles
 */
fun HttpServletRequest.hasAllRoles(vararg roles: String): Boolean {
    val userRoles = getAuthenticatedUser()?.roles ?: return false
    return roles.all { it in userRoles }
}

/**
 * Check if the current user has a specific permission
 */
fun HttpServletRequest.hasPermission(permission: String): Boolean {
    return getAuthenticatedUser()?.permissions?.contains(permission) ?: false
}

/**
 * Check if the request is from an authenticated user
 */
fun HttpServletRequest.isAuthenticated(): Boolean {
    return getAuthenticatedUser() != null
}

/**
 * Check if the request is anonymous (no authentication)
 */
fun HttpServletRequest.isAnonymous(): Boolean {
    return getAuthenticatedUser() == null
}

/**
 * Get the user's organization ID if present
 */
fun HttpServletRequest.getOrganizationId(): java.util.UUID? {
    return getAuthenticatedUser()?.organizationId
}

/**
 * Get the user's email
 */
fun HttpServletRequest.getUserEmail(): String? {
    return getAuthenticatedUser()?.email
}

/**
 * Get the user's ID
 */
fun HttpServletRequest.getUserId(): java.util.UUID? {
    return getAuthenticatedUser()?.id
}