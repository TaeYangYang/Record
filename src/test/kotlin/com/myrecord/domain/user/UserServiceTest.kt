package com.myrecord.domain.user

import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.SignupRequest
import com.myrecord.security.JwtTokenProvider
import com.myrecord.security.RefreshTokenService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import kotlin.test.assertEquals

class UserServiceTest {

    private val userRepository: UserRepository = mockk()
    private val passwordEncoder = BCryptPasswordEncoder()
    private val jwtTokenProvider: JwtTokenProvider = mockk()
    private val refreshTokenService: RefreshTokenService = mockk()
    private val userService = UserService(userRepository, passwordEncoder, jwtTokenProvider, refreshTokenService)

    @Test
    fun `로그인 성공`() {
        val encoded = passwordEncoder.encode("user123")!!
        val user = User(username = "user", password = encoded)

        every { userRepository.findByUsername("user") } returns user
        every { jwtTokenProvider.generateToken("user") } returns "access-token"
        every { refreshTokenService.issue(user) } returns "refresh-token"

        val result = userService.login(LoginRequest("user", "user123"))

        assertEquals("access-token", result.response.accessToken)
        assertEquals("user", result.response.username)
        assertEquals("refresh-token", result.refreshToken)
    }

    @Test
    fun `잘못된 비밀번호로 로그인 실패`() {
        val user = User(username = "user", password = passwordEncoder.encode("correct")!!)
        every { userRepository.findByUsername("user") } returns user

        assertThrows<BadCredentialsException> {
            userService.login(LoginRequest("user", "wrong"))
        }
    }

    @Test
    fun `존재하지 않는 아이디로 로그인 실패`() {
        every { userRepository.findByUsername("notexist") } returns null

        assertThrows<BadCredentialsException> {
            userService.login(LoginRequest("notexist", "password"))
        }
    }

    @Test
    fun `회원가입 성공 시 토큰이 함께 발급됨`() {
        val request = SignupRequest("newuser", "password123", "new@record.com")
        val savedUser = User(username = "newuser", password = passwordEncoder.encode("password123")!!)

        every { userRepository.existsByUsername("newuser") } returns false
        every { userRepository.save(any()) } returns savedUser
        every { jwtTokenProvider.generateToken("newuser") } returns "access-token"
        every { refreshTokenService.issue(savedUser) } returns "refresh-token"

        val result = userService.signup(request)

        assertEquals("newuser", result.response.username)
        assertEquals("access-token", result.response.accessToken)
        assertEquals("refresh-token", result.refreshToken)
        verify(exactly = 1) { userRepository.save(any()) }
    }

    @Test
    fun `중복 아이디 회원가입 실패`() {
        every { userRepository.existsByUsername("existing") } returns true

        assertThrows<IllegalArgumentException> {
            userService.signup(SignupRequest("existing", "password123"))
        }
    }

    @Test
    fun `리프레시 토큰으로 새 토큰 쌍 발급`() {
        val user = User(username = "user", password = "encoded")
        every { refreshTokenService.rotate("old-refresh") } returns (user to "new-refresh")
        every { jwtTokenProvider.generateToken("user") } returns "new-access"

        val result = userService.refresh("old-refresh")

        assertEquals("new-access", result.response.accessToken)
        assertEquals("new-refresh", result.refreshToken)
    }

    @Test
    fun `로그아웃 시 리프레시 토큰 폐기`() {
        every { refreshTokenService.revoke("refresh-token") } returns Unit

        userService.logout("refresh-token")

        verify(exactly = 1) { refreshTokenService.revoke("refresh-token") }
    }
}
