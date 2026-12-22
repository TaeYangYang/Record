package com.wenotes.domain.user

import com.wenotes.common.response.ApiResponse
import com.wenotes.domain.user.dto.AuthResponse
import com.wenotes.domain.user.dto.AuthResult
import com.wenotes.domain.user.dto.LoginRequest
import com.wenotes.domain.user.dto.PasswordChangeRequest
import com.wenotes.domain.user.dto.SignupRequest
import com.wenotes.security.InvalidRefreshTokenException
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

private const val REFRESH_COOKIE_NAME = "refreshToken"
private const val REFRESH_COOKIE_PATH = "/api/auth"

@RestController
@RequestMapping("/api/auth")
class UserController(
    private val userService: UserService,
    @Value("\${security.jwt.refresh-token-expiration}") private val refreshTokenExpiration: Long,
    @Value("\${security.jwt.cookie-secure}") private val cookieSecure: Boolean
) {

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<ApiResponse<AuthResponse>> {
        val result = userService.login(request)
        return withRefreshCookie(result)
    }

    @PostMapping("/signup")
    fun signup(@Valid @RequestBody request: SignupRequest): ResponseEntity<ApiResponse<AuthResponse>> {
        val result = userService.signup(request)
        return withRefreshCookie(result)
    }

    @PostMapping("/refresh")
    fun refresh(request: HttpServletRequest): ResponseEntity<ApiResponse<AuthResponse>> {
        val rawRefreshToken = resolveRefreshToken(request) ?: throw InvalidRefreshTokenException()
        val result = userService.refresh(rawRefreshToken)
        return withRefreshCookie(result)
    }

    @PostMapping("/logout")
    fun logout(request: HttpServletRequest): ResponseEntity<ApiResponse<Unit>> {
        resolveRefreshToken(request)?.let { userService.logout(it) }
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, clearedRefreshCookie().toString())
            .body(ApiResponse.ok())
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal user: User): ResponseEntity<ApiResponse<Map<String, Any>>> {
        return ResponseEntity.ok(ApiResponse.ok(mapOf(
            "id" to user.id,
            "username" to user.username,
            "role" to user.role.name
        )))
    }

    @PatchMapping("/password")
    fun changePassword(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody request: PasswordChangeRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<AuthResponse>> {
        // 비밀번호를 바꿔도 현재 기기의 "로그인 상태 유지" 선택은 그대로 이어간다
        val persistent = userService.isPersistentSession(resolveRefreshToken(httpRequest))
        val result = userService.changePassword(user, request, persistent)
        return withRefreshCookie(result)
    }

    private fun withRefreshCookie(result: AuthResult): ResponseEntity<ApiResponse<AuthResponse>> {
        val cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, result.refreshToken)
            .httpOnly(true)
            .secure(cookieSecure)
            .sameSite("Lax")
            .path(REFRESH_COOKIE_PATH)
            // 유지 안 함이면 maxAge를 주지 않아 브라우저를 닫으면 사라지는 세션 쿠키가 된다
            .apply { if (result.persistent) maxAge(refreshTokenExpiration / 1000) }
            .build()
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .body(ApiResponse.ok(result.response))
    }

    private fun clearedRefreshCookie(): ResponseCookie =
        ResponseCookie.from(REFRESH_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(cookieSecure)
            .sameSite("Lax")
            .path(REFRESH_COOKIE_PATH)
            .maxAge(0)
            .build()

    private fun resolveRefreshToken(request: HttpServletRequest): String? =
        request.cookies?.firstOrNull { it.name == REFRESH_COOKIE_NAME }?.value
}
