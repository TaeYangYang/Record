package com.wenotes.domain.user

import tools.jackson.databind.ObjectMapper
import com.wenotes.domain.user.dto.LoginRequest
import com.wenotes.domain.user.dto.SignupRequest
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
import org.springframework.test.web.servlet.patch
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
        val request = SignupRequest("signupuser", "password123", "signup@wenotes.com")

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

    private fun accessToken(username: String, password: String): String {
        val result = mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest(username, password))
        }.andReturn()
        return objectMapper.readTree(result.response.contentAsString).at("/data/accessToken").asText()
    }

    @Test
    fun `일반 사용자는 관리자 API 접근 시 403 반환`() {
        val token = accessToken("user", "user123")
        mockMvc.get("/api/admin/users") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { status { isForbidden() } }
    }

    @Test
    fun `관리자는 사용자 목록 조회 가능`() {
        val token = accessToken("admin", "admin123")
        mockMvc.get("/api/admin/users") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].username") { value("admin") }
        }
    }

    @Test
    fun `비밀번호 변경 후 새 비밀번호로 로그인되고 기존 리프레시 토큰은 폐기됨`() {
        val signup = mockMvc.post("/api/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(SignupRequest("pwchangeuser", "oldpass1"))
        }.andReturn()
        val token = objectMapper.readTree(signup.response.contentAsString).at("/data/accessToken").asText()
        val oldRefresh = signup.response.getCookie("refreshToken")!!

        mockMvc.patch("/api/auth/password") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = """{"currentPassword":"oldpass1","newPassword":"newpass1"}"""
        }.andExpect {
            status { isOk() }
            cookie { exists("refreshToken") }
        }

        mockMvc.post("/api/auth/refresh") { cookie(oldRefresh) }
            .andExpect { status { isUnauthorized() } }
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("pwchangeuser", "newpass1"))
        }.andExpect { status { isOk() } }
    }

    @Test
    fun `현재 비밀번호가 틀리면 400 반환`() {
        val token = accessToken("user", "user123")
        mockMvc.patch("/api/auth/password") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = """{"currentPassword":"wrong-pass","newPassword":"newpass1"}"""
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    fun `로그인 상태 유지 여부에 따라 리프레시 쿠키 만료 설정이 달라짐`() {
        val persistent = mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("user", "user123", rememberMe = true))
        }.andReturn()
        kotlin.test.assertTrue(persistent.response.getHeader(HttpHeaders.SET_COOKIE)!!.contains("Max-Age="))

        val session = mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("user", "user123", rememberMe = false))
        }.andReturn()
        kotlin.test.assertFalse(session.response.getHeader(HttpHeaders.SET_COOKIE)!!.contains("Max-Age="))

        // 유지 안 함으로 로그인한 세션은 토큰을 회전해도 계속 브라우저 세션 쿠키로 발급됨
        val refreshed = mockMvc.post("/api/auth/refresh") {
            cookie(session.response.getCookie("refreshToken")!!)
        }.andExpect { status { isOk() } }.andReturn()
        kotlin.test.assertFalse(refreshed.response.getHeader(HttpHeaders.SET_COOKIE)!!.contains("Max-Age="))
    }
}
