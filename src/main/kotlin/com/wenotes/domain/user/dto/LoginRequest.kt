package com.wenotes.domain.user.dto

import jakarta.validation.constraints.NotBlank

data class LoginRequest(
    @field:NotBlank val username: String,
    @field:NotBlank val password: String,
    // 로그인 상태 유지 (기본 사용)
    val rememberMe: Boolean = true
)
