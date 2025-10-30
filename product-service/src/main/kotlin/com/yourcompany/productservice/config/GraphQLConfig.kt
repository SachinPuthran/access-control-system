package com.yourcompany.productservice.config

import com.yourcompany.authentication.model.AuthenticatedUser
import com.yourcompany.authentication.service.TokenService
import graphql.scalars.ExtendedScalars
import graphql.schema.DataFetchingEnvironment
import jakarta.servlet.http.HttpServletRequest
import mu.KotlinLogging
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.graphql.execution.RuntimeWiringConfigurer
import org.springframework.graphql.server.WebGraphQlInterceptor
import org.springframework.graphql.server.WebGraphQlRequest
import org.springframework.graphql.server.WebGraphQlResponse
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import reactor.core.publisher.Mono

private val logger = KotlinLogging.logger {}

@Configuration
class GraphQLConfig(
    private val tokenService: TokenService
) {

    @Bean
    fun runtimeWiringConfigurer(): RuntimeWiringConfigurer {
        return RuntimeWiringConfigurer { builder ->
            builder
                .scalar(ExtendedScalars.GraphQLBigDecimal)
                .scalar(ExtendedScalars.DateTime)
                .scalar(ExtendedScalars.UUID)
        }
    }

    @Bean
    fun authenticationInterceptor(): WebGraphQlInterceptor {
        return WebGraphQlInterceptor { request, chain ->
            val token = extractToken(request)

            val authenticatedUser = token?.let {
                try {
                    tokenService.validateAccessToken(it)
                } catch (e: Exception) {
                    logger.warn { "Invalid token in GraphQL request" }
                    null
                }
            }

            // Add authenticated user to GraphQL context
            val modifiedRequest = request.configureExecutionInput { _, builder ->
                builder.graphQLContext { contextBuilder ->
                    contextBuilder.put("authenticatedUser", authenticatedUser)
                }.build()
            }

            chain.next(modifiedRequest)
        }
    }

    private fun extractToken(request: WebGraphQlRequest): String? {
        val headers = request.headers

        // Try Authorization header
        val authHeader = headers.getFirst("Authorization")
        if (authHeader?.startsWith("Bearer ") == true) {
            return authHeader.substring(7)
        }

        // Try X-API-Key header
        return headers.getFirst("X-API-Key")
    }
}