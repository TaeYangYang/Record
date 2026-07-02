package com.myrecord.domain.user

import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.SignupRequest
import com.myrecord.security.JwtTokenProvider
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
    private val userService = UserService(userRepository, passwordEncoder, jwtTokenProvider)

    @Test
    fun `로그인 성공`() {
        val encoded = passwordEncoder.encode("user123")!!
        val user = User(username = "user", password = encoded)

        every { userRepository.findByUsername("user") } returns user
        every { jwtTokenProvider.generateToken("user") } returns "jwt-token"

        val result = userService.login(LoginRequest("user", "user123"))

        assertEquals("jwt-token", result.token)
        assertEquals("user", result.username)
        assertEquals("USER", result.role)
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
    fun `회원가입 성공`() {
        val request = SignupRequest("newuser", "password123", "new@record.com")
        val savedUser = User(username = "newuser", password = passwordEncoder.encode("password123")!!)

        every { userRepository.existsByUsername("newuser") } returns false
        every { userRepository.save(any()) } returns savedUser

        val result = userService.signup(request)

        assertEquals("newuser", result.username)
        verify(exactly = 1) { userRepository.save(any()) }
    }

    @Test
    fun `중복 아이디 회원가입 실패`() {
        every { userRepository.existsByUsername("existing") } returns true

        assertThrows<IllegalArgumentException> {
            userService.signup(SignupRequest("existing", "password123"))
        }
    }
}
