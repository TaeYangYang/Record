package com.myrecord.domain.user

import tools.jackson.databind.ObjectMapper
import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.SignupRequest
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.MockMvc
import redis.embedded.RedisServer

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerTest {

    companion object {
        private const val REDIS_PORT = 16400
        private lateinit var redisServer: RedisServer

        @JvmStatic
        @BeforeAll
        fun startRedis() {
            redisServer = RedisServer(REDIS_PORT)
            redisServer.start()
        }

        @JvmStatic
        @AfterAll
        fun stopRedis() {
            redisServer.stop()
        }

        @JvmStatic
        @DynamicPropertySource
        fun redisProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.data.redis.host") { "localhost" }
            registry.add("spring.data.redis.port") { REDIS_PORT }
        }
    }

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun loginAndGetRefreshCookie(username: String, password: String): Cookie {
        val result = mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest(username, password))
        }.andReturn()
        return result.response.getCookie("refreshToken")!!
    }

    @Test
    fun `기본 계정으로 로그인 성공`() {
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("user", "user123"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.accessToken") { isNotEmpty() }
            jsonPath("$.data.username") { value("user") }
            cookie { exists("refreshToken") }
        }
    }

    @Test
    fun `잘못된 비밀번호로 로그인 시 401 반환`() {
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("user", "wrongpassword"))
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.success") { value(false) }
        }
    }

    @Test
    fun `빈 아이디로 로그인 시 400 반환`() {
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("", "password"))
        }.andExpect {
            status { isBadRequest() }
        }
    }

    @Test
    fun `토큰 없이 me 엔드포인트 접근 시 401 반환`() {
        mockMvc.get("/api/auth/me")
            .andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `로그인 후 me 엔드포인트 접근 성공`() {
        val loginResult = mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("admin", "admin123"))
        }.andReturn()

        val token = objectMapper.readTree(loginResult.response.contentAsString)
            .at("/data/accessToken").asText()

        mockMvc.get("/api/auth/me") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.username") { value("admin") }
            jsonPath("$.data.role") { value("ADMIN") }
        }
    }

    @Test
    fun `회원가입 성공 시 토큰과 함께 자동 로그인됨`() {
        val request = SignupRequest("signupuser", "password123", "signup@record.com")

        mockMvc.post("/api/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.accessToken") { isNotEmpty() }
            jsonPath("$.data.username") { value("signupuser") }
            cookie { exists("refreshToken") }
        }
    }

    @Test
    fun `이미 사용 중인 아이디로 회원가입 시 400 반환`() {
        mockMvc.post("/api/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(SignupRequest("user", "password123"))
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
        }
    }

    @Test
    fun `리프레시 쿠키로 새 토큰 쌍 발급 및 재사용 시 거부`() {
        val refreshCookie = loginAndGetRefreshCookie("user", "user123")

        val refreshResult = mockMvc.post("/api/auth/refresh") {
            cookie(refreshCookie)
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.accessToken") { isNotEmpty() }
            cookie { exists("refreshToken") }
        }.andReturn()

        val rotatedCookie = refreshResult.response.getCookie("refreshToken")!!

        // 회전으로 무효화된 기존 리프레시 토큰 재사용 시도 -> 거부되어야 함(RTR 재사용 탐지)
        mockMvc.post("/api/auth/refresh") {
            cookie(refreshCookie)
        }.andExpect {
            status { isUnauthorized() }
        }

        // 재사용 탐지로 전체 세션이 폐기되어 방금 회전된 토큰도 더 이상 사용할 수 없어야 함
        mockMvc.post("/api/auth/refresh") {
            cookie(rotatedCookie)
        }.andExpect {
            status { isUnauthorized() }
        }
    }

    @Test
    fun `리프레시 쿠키 없이 refresh 호출 시 401 반환`() {
        mockMvc.post("/api/auth/refresh")
            .andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `로그아웃 후 해당 리프레시 토큰은 더 이상 사용할 수 없음`() {
        val refreshCookie = loginAndGetRefreshCookie("user", "user123")

        mockMvc.post("/api/auth/logout") {
            cookie(refreshCookie)
        }.andExpect {
            status { isOk() }
        }

        mockMvc.post("/api/auth/refresh") {
            cookie(refreshCookie)
        }.andExpect {
            status { isUnauthorized() }
        }
    }
}
