package com.wenotes.domain.user

import com.wenotes.domain.user.dto.LoginRequest
import com.wenotes.domain.user.dto.PasswordChangeRequest
import com.wenotes.domain.user.dto.SignupRequest
import com.wenotes.security.JwtTokenProvider
import com.wenotes.security.RefreshTokenService
import com.wenotes.security.RotationResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
        val request = SignupRequest("newuser", "password123", "new@wenotes.com")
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
        every { refreshTokenService.rotate("old-refresh") } returns RotationResult(user, "new-refresh", false)
        every { jwtTokenProvider.generateToken("user") } returns "new-access"

        val result = userService.refresh("old-refresh")

        assertEquals("new-access", result.response.accessToken)
        assertEquals("new-refresh", result.refreshToken)
        // 로그인 상태 유지 여부는 회전 후에도 그대로 이어짐
        assertEquals(false, result.persistent)
    }

    @Test
    fun `로그아웃 시 리프레시 토큰 폐기`() {
        every { refreshTokenService.revoke("refresh-token") } returns Unit

        userService.logout("refresh-token")

        verify(exactly = 1) { refreshTokenService.revoke("refresh-token") }
    }

    @Test
    fun `비밀번호 변경 시 기존 리프레시 토큰을 모두 폐기하고 새 토큰을 발급`() {
        val user = User(username = "user", password = passwordEncoder.encode("old-pass")!!).apply { id = 1 }
        every { userRepository.findById(1) } returns Optional.of(user)
        every { userRepository.save(user) } returns user
        every { refreshTokenService.revokeAllForUser(1) } returns Unit
        every { jwtTokenProvider.generateToken("user") } returns "new-access"
        every { refreshTokenService.issue(user) } returns "new-refresh"

        val result = userService.changePassword(user, PasswordChangeRequest("old-pass", "new-pass"))

        assertTrue(passwordEncoder.matches("new-pass", user.password))
        assertEquals("new-access", result.response.accessToken)
        assertEquals("new-refresh", result.refreshToken)
        verify(exactly = 1) { refreshTokenService.revokeAllForUser(1) }
    }

    @Test
    fun `현재 비밀번호가 틀리면 비밀번호 변경 실패`() {
        val user = User(username = "user", password = passwordEncoder.encode("old-pass")!!).apply { id = 1 }
        every { userRepository.findById(1) } returns Optional.of(user)

        assertThrows<IllegalArgumentException> {
            userService.changePassword(user, PasswordChangeRequest("wrong", "new-pass"))
        }
        assertTrue(passwordEncoder.matches("old-pass", user.password))
    }

    @Test
    fun `현재와 같은 비밀번호로는 변경 불가`() {
        val user = User(username = "user", password = passwordEncoder.encode("old-pass")!!).apply { id = 1 }
        every { userRepository.findById(1) } returns Optional.of(user)

        assertThrows<IllegalArgumentException> {
            userService.changePassword(user, PasswordChangeRequest("old-pass", "old-pass"))
        }
    }
}
