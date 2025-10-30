package com.yourcompany.authentication.strategy

import com.yourcompany.authentication.model.AuthenticationRequest
import com.yourcompany.authentication.model.AuthenticationResult
import com.yourcompany.authentication.model.AuthMethod
import com.yourcompany.authentication.model.RegistrationRequest

/**
 * Strategy interface for different authentication methods
 */
interface AuthenticationStrategy {

    /**
     * The authentication method this strategy handles
     */
    val authMethod: AuthMethod

    /**
     * Authenticate a user
     */
    suspend fun authenticate(request: AuthenticationRequest): AuthenticationResult

    /**
     * Register a new authentication method for a user
     */
    suspend fun register(request: RegistrationRequest): Boolean

    /**
     * Check if this method can be used for the given request
     */
    fun supports(request: AuthenticationRequest): Boolean

    /**
     * Initiate authentication (for multi-step flows)
     */
    suspend fun initiate(identifier: String): Map<String, Any> = emptyMap()
}