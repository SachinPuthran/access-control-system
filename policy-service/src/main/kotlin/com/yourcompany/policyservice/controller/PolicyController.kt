package com.yourcompany.policyservice.controller

import com.yourcompany.accesscontrol.model.AccessDecision
import com.yourcompany.accesscontrol.model.AccessRequest
import com.yourcompany.policyservice.service.PolicyEvaluationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1")
class PolicyController(
    private val evaluationService: PolicyEvaluationService
) {

    @PostMapping("/evaluate")
    fun evaluate(@RequestBody request: AccessRequest): ResponseEntity<AccessDecision> {
        val decision = evaluationService.evaluate(request)
        return ResponseEntity.ok(decision)
    }

    @PostMapping("/reload")
    fun reload(): ResponseEntity<Map<String, Any>> {
        // Trigger cache invalidation across services
        // Could publish event to message queue
        return ResponseEntity.ok(mapOf("success" to true))
    }

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf("status" to "ok"))
    }
}