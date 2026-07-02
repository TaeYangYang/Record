package com.myrecord.domain.user

import com.myrecord.common.response.ApiResponse
import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.LoginResponse
import com.myrecord.domain.user.dto.SignupRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/auth")
class UserController(private val userService: UserService) {

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<ApiResponse<LoginResponse>> {
        val response = userService.login(request)
        return ResponseEntity.ok(ApiResponse.ok(response))
    }

    @PostMapping("/signup")
    fun signup(@Valid @RequestBody request: SignupRequest): ResponseEntity<ApiResponse<Map<String, Any>>> {
        val user = userService.signup(request)
        return ResponseEntity.ok(ApiResponse.ok(mapOf("id" to user.id, "username" to user.username)))
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal user: User): ResponseEntity<ApiResponse<Map<String, Any>>> {
        return ResponseEntity.ok(ApiResponse.ok(mapOf(
            "id" to user.id,
            "username" to user.username,
            "role" to user.role.name
        )))
    }
}
