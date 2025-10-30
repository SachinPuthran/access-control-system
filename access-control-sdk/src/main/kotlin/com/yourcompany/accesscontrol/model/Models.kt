package com.yourcompany.accesscontrol.model

data class AccessRequest(
    val userId: String,
    val resource: String,
    val action: String,
    val service: String,
    val context: Map<String, Any> = emptyMap()
)

data class AccessDecision(
    val allowed: Boolean,
    val reason: String? = null,
    val permission: Permission? = null
)

data class Permission(
    val resource: String,
    val actions: List<String>
)

data class UserContext(
    val id: String,
    val roles: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val organizationId: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)

enum class HttpAction {
    READ, CREATE, UPDATE, DELETE;

    companion object {
        fun fromMethod(method: String): HttpAction {
            return when (method.uppercase()) {
                "GET" -> READ
                "POST" -> CREATE
                "PUT", "PATCH" -> UPDATE
                "DELETE" -> DELETE
                else -> READ
            }
        }
    }
}