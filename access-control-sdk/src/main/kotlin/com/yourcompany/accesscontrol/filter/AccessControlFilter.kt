package com.yourcompany.accesscontrol.filter

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.yourcompany.accesscontrol.client.PolicyClient
import com.yourcompany.accesscontrol.model.AccessRequest
import com.yourcompany.accesscontrol.model.HttpAction
import com.yourcompany.authentication.model.AuthenticatedUser
import com.yourcompany.authentication.service.TokenService
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import mu.KotlinLogging
import org.springframework.util.AntPathMatcher
import org.springframework.web.filter.OncePerRequestFilter
import java.io.IOException

private val logger = KotlinLogging.logger {}

/**
 * Filter that enforces access control on all HTTP requests.
 *
 * Dependencies:
 * - TokenService (from authentication-sdk): Validates JWT tokens
 * - PolicyClient (from access-control-sdk): Checks permissions
 *
 * Flow:
 * 1. Extract JWT token from request
 * 2. Validate token using TokenService
 * 3. Build access request with user context
 * 4. Query PolicyClient to check permissions
 * 5. Allow or deny request based on policy decision
 */
class AccessControlFilter(
    private val policyClient: PolicyClient,
    private val tokenService: TokenService,
    private val serviceName: String,
    private val excludedPaths: List<String> = emptyList()
) : OncePerRequestFilter() {

    private val pathMatcher = AntPathMatcher()
    private val objectMapper: ObjectMapper = jacksonObjectMapper()

    companion object {
        const val USER_CONTEXT_ATTRIBUTE = "authenticatedUser"
        const val ACCESS_DECISION_ATTRIBUTE = "accessDecision"
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val startTime = System.currentTimeMillis()

        try {
            // Step 1: Check if path is excluded from access control
            if (isExcluded(request.requestURI)) {
                logger.debug { "Path excluded from access control: ${request.requestURI}" }
                filterChain.doFilter(request, response)
                return
            }

            // Step 2: Extract token from request
            val token = extractToken(request)

            // Step 3: Validate token and get authenticated user
            val authenticatedUser = validateAndExtractUser(token)

            val userId = authenticatedUser?.id?.toString() ?: "anonymous"

            // Step 4: Build access request
            val accessRequest = buildAccessRequest(
                request = request,
                userId = userId,
                authenticatedUser = authenticatedUser
            )

            // Step 5: Check access using policy service
            val decision = policyClient.checkAccess(accessRequest)

            if (decision.allowed) {
                // Access granted - set user context and continue
                if (authenticatedUser != null) {
                    request.setAttribute(USER_CONTEXT_ATTRIBUTE, authenticatedUser)
                }
                request.setAttribute(ACCESS_DECISION_ATTRIBUTE, decision)

                val duration = System.currentTimeMillis() - startTime
                logger.info {
                    "Access granted: $userId (${authenticatedUser?.authMethod}) -> ${request.method} ${request.requestURI} [${duration}ms]"
                }

                filterChain.doFilter(request, response)
            } else {
                // Access denied
                val duration = System.currentTimeMillis() - startTime
                logger.warn {
                    "Access denied: $userId -> ${request.method} ${request.requestURI}, reason: ${decision.reason} [${duration}ms]"
                }

                sendErrorResponse(
                    response = response,
                    status = 403,
                    error = "Access Denied",
                    message = decision.reason ?: "You don't have permission to access this resource"
                )
            }

        } catch (e: Exception) {
            logger.error("Error in access control filter: ${e.message}")
            sendErrorResponse(
                response = response,
                status = 500,
                error = "Internal Server Error",
                message = "An error occurred while processing your request"
            )
        }
    }

    private fun isExcluded(path: String): Boolean {
        return excludedPaths.any { pattern ->
            pathMatcher.match(pattern, path)
        }
    }

    private fun extractToken(request: HttpServletRequest): String? {
        // 1. Try Authorization header (most common)
        val authHeader = request.getHeader("Authorization")
        if (authHeader != null) {
            when {
                authHeader.startsWith("Bearer ", ignoreCase = true) -> {
                    val token = authHeader.substring(7).trim()
                    if (token.isNotEmpty()) {
                        logger.debug { "Token extracted from Authorization header" }
                        return token
                    }
                }
            }
        }

        // 2. Try X-API-Key header (for API keys)
        val apiKey = request.getHeader("X-API-Key")
        if (!apiKey.isNullOrBlank()) {
            logger.debug { "Token extracted from X-API-Key header" }
            return apiKey
        }

        // 3. Try cookie (for browser-based applications)
        val cookies = request.cookies
        if (cookies != null) {
            val tokenCookie = cookies.firstOrNull { it.name == "access_token" || it.name == "token" }
            if (tokenCookie != null && tokenCookie.value.isNotBlank()) {
                logger.debug { "Token extracted from cookie: ${tokenCookie.name}" }
                return tokenCookie.value
            }
        }

        logger.debug { "No token found in request" }
        return null
    }

    private fun validateAndExtractUser(token: String?): AuthenticatedUser? {
        if (token.isNullOrBlank()) {
            logger.debug { "No token provided - treating as anonymous" }
            return null
        }

        return try {
            // Use TokenService from authentication-sdk
            val user = tokenService.validateAccessToken(token)
            if (user != null) {
                logger.debug { "Token validated successfully for user: ${user.email}" }
            } else {
                logger.warn { "Token validation failed - invalid or expired token" }
            }
            user
        } catch (e: Exception) {
            logger.warn("Error validating token: ${e.message}")
            null
        }
    }

    private fun buildAccessRequest(
        request: HttpServletRequest,
        userId: String,
        authenticatedUser: AuthenticatedUser?
    ): AccessRequest {
        val resource = buildResourceIdentifier(request)
        val action = HttpAction.fromMethod(request.method).name.lowercase()
        val context = buildContext(request, authenticatedUser)

        return AccessRequest(
            userId = userId,
            resource = resource,
            action = action,
            service = serviceName,
            context = context
        )
    }

    private fun buildResourceIdentifier(request: HttpServletRequest): String {
        val path = request.requestURI
        return "$serviceName:$path"
    }

    private fun buildContext(
        request: HttpServletRequest,
        authenticatedUser: AuthenticatedUser?
    ): Map<String, Any> {
        val context = mutableMapOf<String, Any>()

        // Request metadata
        context["ip"] = getClientIpAddress(request)
        context["userAgent"] = request.getHeader("User-Agent") ?: "Unknown"
        context["method"] = request.method
        context["path"] = request.requestURI

        // User context (if authenticated)
        authenticatedUser?.let { user ->
            context["userId"] = user.id.toString()
            context["email"] = user.email
            context["roles"] = user.roles
            context["permissions"] = user.permissions
            context["authMethod"] = user.authMethod.name
            context["authenticatedAt"] = user.authenticatedAt.toString()

            user.organizationId?.let { orgId ->
                context["organizationId"] = orgId.toString()
            }

            context.putAll(user.metadata)
        }

        return context
    }

    private fun getClientIpAddress(request: HttpServletRequest): String {
        val headers = listOf(
            "X-Forwarded-For",
            "X-Real-IP",
            "Proxy-Client-IP"
        )

        for (header in headers) {
            val ip = request.getHeader(header)
            if (!ip.isNullOrBlank() && ip != "unknown") {
                return ip.split(",").first().trim()
            }
        }

        return request.remoteAddr ?: "Unknown"
    }

    private fun sendErrorResponse(
        response: HttpServletResponse,
        status: Int,
        error: String,
        message: String?
    ) {
        if (response.isCommitted) {
            logger.warn { "Response already committed, cannot send error response" }
            return
        }

        try {
            response.status = status
            response.contentType = "application/json"
            response.characterEncoding = "UTF-8"

            val errorBody = mapOf(
                "error" to error,
                "message" to message,
                "status" to status,
                "timestamp" to System.currentTimeMillis()
            )

            response.writer.write(objectMapper.writeValueAsString(errorBody))
            response.writer.flush()
        } catch (e: IOException) {
            logger.error("Failed to write error response: ${e.message}")
        }
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        // Allow OPTIONS requests through (for CORS preflight)
        if (request.method.equals("OPTIONS", ignoreCase = true)) {
            logger.debug { "Skipping filter for OPTIONS request" }
            return true
        }
        return false
    }
}