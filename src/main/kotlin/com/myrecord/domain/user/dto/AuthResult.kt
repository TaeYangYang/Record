package com.myrecord.domain.user.dto

/** 응답 바디(AuthResponse)와 HttpOnly 쿠키로 내려줄 리프레시 토큰 원문을 함께 전달하기 위한 내부 결과 */
data class AuthResult(
    val response: AuthResponse,
    val refreshToken: String
)
