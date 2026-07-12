package com.myrecord.domain.user

import com.myrecord.domain.user.dto.AuthResponse
import com.myrecord.domain.user.dto.AuthResult
import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.SignupRequest
import com.myrecord.security.JwtTokenProvider
import com.myrecord.security.RefreshTokenService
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
        return issueTokens(user)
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
        val (user, newRawRefreshToken) = refreshTokenService.rotate(rawRefreshToken)
        val accessToken = jwtTokenProvider.generateToken(user.username)
        return AuthResult(
            response = AuthResponse(accessToken = accessToken, username = user.username, role = user.role.name),
            refreshToken = newRawRefreshToken
        )
    }

    fun logout(rawRefreshToken: String) {
        refreshTokenService.revoke(rawRefreshToken)
    }

    fun getUser(username: String): User {
        return userRepository.findByUsername(username)
            ?: throw NoSuchElementException("사용자를 찾을 수 없음")
    }

    private fun issueTokens(user: User): AuthResult {
        val accessToken = jwtTokenProvider.generateToken(user.username)
        val refreshToken = refreshTokenService.issue(user)
        return AuthResult(
            response = AuthResponse(accessToken = accessToken, username = user.username, role = user.role.name),
            refreshToken = refreshToken
        )
    }
}
