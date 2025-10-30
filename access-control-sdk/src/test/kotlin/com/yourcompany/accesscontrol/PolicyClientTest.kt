package com.yourcompany.accesscontrol

import com.yourcompany.accesscontrol.client.PolicyClient
import com.yourcompany.accesscontrol.model.AccessDecision
import com.yourcompany.accesscontrol.model.AccessRequest
import io.mockk.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import org.springframework.web.reactive.function.client.WebClient

class PolicyClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var policyClient: PolicyClient
    private lateinit var redisTemplate: RedisTemplate<String, String>
    private lateinit var valueOps: ValueOperations<String, String>

    @BeforeEach
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        redisTemplate = mockk(relaxed = true)
        valueOps = mockk(relaxed = true)
        every { redisTemplate.opsForValue() } returns valueOps

        val webClient = WebClient.builder()
            .baseUrl(mockWebServer.url("/").toString())
            .build()

        policyClient = PolicyClient(
            webClient = webClient,
            redisTemplate = redisTemplate,
            policyServiceUrl = mockWebServer.url("/").toString(),
            cacheTtlSeconds = 60
        )
    }

    @AfterEach
    fun teardown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `should return allowed decision`() {
        // Given
        val request = AccessRequest(
            userId = "user-123",
            resource = "user-service:/api/users",
            action = "read",
            service = "user-service"
        )

        val responseBody = """
            {
                "allowed": true,
                "reason": "Permission granted"
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setBody(responseBody)
                .setHeader("Content-Type", "application/json")
        )

        every { valueOps.get(any()) } returns null

        // When
        val decision = policyClient.checkAccess(request)

        // Then
        assertTrue(decision.allowed)
        assertEquals("Permission granted", decision.reason)

        verify { valueOps.set(any(), any(), any()) }
    }
}