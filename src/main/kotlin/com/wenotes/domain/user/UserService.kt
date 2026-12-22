package com.wenotes.domain.user

import com.wenotes.domain.user.dto.AuthResponse
import com.wenotes.domain.user.dto.AuthResult
import com.wenotes.domain.user.dto.PasswordChangeRequest
import com.wenotes.domain.user.dto.LoginRequest
import com.wenotes.domain.user.dto.SignupRequest
import com.wenotes.security.JwtTokenProvider
import com.wenotes.security.RefreshTokenService
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class UserService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokenProvider: JwtTokenProvider,
    private val refreshTokenService: RefreshTokenService
) {
    fun login(request: LoginRequest): AuthResult {
        val user = userRepository.findByUsername(request.username)
            ?: throw BadCredentialsException("아이디 또는 비밀번호가 올바르지 않음")
        if (!passwordEncoder.matches(request.password, user.password)) {
            throw BadCredentialsException("아이디 또는 비밀번호가 올바르지 않음")
        }
        return issueTokens(user, request.rememberMe)
    }

    @Transactional
    fun signup(request: SignupRequest): AuthResult {
        if (userRepository.existsByUsername(request.username)) {
            throw IllegalArgumentException("이미 사용 중인 아이디")
        }
        val user = userRepository.save(
            User(
                username = request.username,
                password = passwordEncoder.encode(request.password)!!,
                email = request.email
            )
        )
        return issueTokens(user)
    }

    // 리프레시 토큰은 Redis에 저장되어 Spring의 JPA 트랜잭션과 무관하게 즉시 반영됨(rollback 대상 아님)
    fun refresh(rawRefreshToken: String): AuthResult {
        val (user, newRawRefreshToken, persistent) = refreshTokenService.rotate(rawRefreshToken)
        val accessToken = jwtTokenProvider.generateToken(user.username)
        return AuthResult(
            response = AuthResponse(accessToken = accessToken, username = user.username, role = user.role.name),
            refreshToken = newRawRefreshToken,
            persistent = persistent
        )
    }

    fun logout(rawRefreshToken: String) {
        refreshTokenService.revoke(rawRefreshToken)
    }

    /**
     * 비밀번호 변경 후 해당 사용자의 기존 리프레시 토큰을 모두 폐기하고(다른 기기 로그아웃),
     * 현재 세션은 유지되도록 새 토큰 쌍을 발급한다.
     */
    @Transactional
    fun changePassword(principal: User, request: PasswordChangeRequest, persistent: Boolean = true): AuthResult {
        val user = userRepository.findById(principal.id)
            .orElseThrow { NoSuchElementException("사용자를 찾을 수 없음") }
        if (!passwordEncoder.matches(request.currentPassword, user.password)) {
            throw IllegalArgumentException("현재 비밀번호가 올바르지 않음")
        }
        if (passwordEncoder.matches(request.newPassword, user.password)) {
            throw IllegalArgumentException("현재 비밀번호와 다른 비밀번호를 입력해주세요")
        }
        user.updatePassword(passwordEncoder.encode(request.newPassword)!!)
        userRepository.save(user)
        refreshTokenService.revokeAllForUser(user.id)
        return issueTokens(user, persistent)
    }

    fun getUser(username: String): User {
        return userRepository.findByUsername(username)
            ?: throw NoSuchElementException("사용자를 찾을 수 없음")
    }

    fun isPersistentSession(rawRefreshToken: String?): Boolean =
        rawRefreshToken?.let { refreshTokenService.isPersistent(it) } ?: true

    private fun issueTokens(user: User, persistent: Boolean = true): AuthResult {
        val accessToken = jwtTokenProvider.generateToken(user.username)
        val refreshToken = refreshTokenService.issue(user, persistent)
        return AuthResult(
            response = AuthResponse(accessToken = accessToken, username = user.username, role = user.role.name),
            refreshToken = refreshToken,
            persistent = persistent
        )
    }
}
