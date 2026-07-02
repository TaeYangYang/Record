package com.myrecord.domain.user

import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.LoginResponse
import com.myrecord.domain.user.dto.SignupRequest
import com.myrecord.security.JwtTokenProvider
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class UserService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokenProvider: JwtTokenProvider
) {
    fun login(request: LoginRequest): LoginResponse {
        val user = userRepository.findByUsername(request.username)
            ?: throw BadCredentialsException("아이디 또는 비밀번호가 올바르지 않음")
        if (!passwordEncoder.matches(request.password, user.password)) {
            throw BadCredentialsException("아이디 또는 비밀번호가 올바르지 않음")
        }
        val token = jwtTokenProvider.generateToken(user.username)
        return LoginResponse(token = token, username = user.username, role = user.role.name)
    }

    @Transactional
    fun signup(request: SignupRequest): User {
        if (userRepository.existsByUsername(request.username)) {
            throw IllegalArgumentException("이미 사용 중인 아이디")
        }
        return userRepository.save(
            User(
                username = request.username,
                password = passwordEncoder.encode(request.password)!!,
                email = request.email
            )
        )
    }

    fun getUser(username: String): User {
        return userRepository.findByUsername(username)
            ?: throw NoSuchElementException("사용자를 찾을 수 없음")
    }
}
