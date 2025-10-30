package com.yourcompany.userservice.controller

import com.yourcompany.accesscontrol.extension.getUserContext
import com.yourcompany.userservice.dto.UserDto
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/users")
class UserController {

    @GetMapping
    fun getAllUsers(request: HttpServletRequest): ResponseEntity<List<UserDto>> {
        val userContext = request.getUserContext()

        // Business logic here
        val users = listOf(
            UserDto(UUID.randomUUID(), "John Doe", "john@example.com"),
            UserDto(UUID.randomUUID(), "Jane Smith", "jane@example.com")
        )

        return ResponseEntity.ok(users)
    }

    @GetMapping("/{id}")
    fun getUserById(
        @PathVariable id: UUID,
        request: HttpServletRequest
    ): ResponseEntity<UserDto> {
        val userContext = request.getUserContext()

        // Check if user is accessing their own profile or is admin
        if (userContext?.id != id.toString() && !userContext?.roles.orEmpty().contains("admin")) {
            return ResponseEntity.status(403).build()
        }

        val user = UserDto(id, "John Doe", "john@example.com")
        return ResponseEntity.ok(user)
    }

    @PostMapping
    fun createUser(
        @RequestBody user: UserDto,
        request: HttpServletRequest
    ): ResponseEntity<UserDto> {
        // Create user logic
        return ResponseEntity.ok(user)
    }
}