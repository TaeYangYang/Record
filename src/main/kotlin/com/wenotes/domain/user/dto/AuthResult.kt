package com.wenotes.domain.user.dto

/** 응답 바디(AuthResponse)와 HttpOnly 쿠키로 내려줄 리프레시 토큰 원문을 함께 전달하기 위한 내부 결과 */
data class AuthResult(
    val response: AuthResponse,
    val refreshToken: String,
    // true면 브라우저를 닫아도 유지되는 쿠키(로그인 상태 유지), false면 브라우저를 닫으면 사라지는 쿠키
    val persistent: Boolean = true
)
