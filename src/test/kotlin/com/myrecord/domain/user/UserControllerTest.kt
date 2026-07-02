package com.myrecord.domain.user

import tools.jackson.databind.ObjectMapper
import com.myrecord.domain.user.dto.LoginRequest
import com.myrecord.domain.user.dto.SignupRequest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Test
    fun `기본 계정으로 로그인 성공`() {
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(LoginRequest("user", "user123"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.token") { isNotEmpty() }
            jsonPath("$.data.username") { value("user") }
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
            .at("/data/token").asText()

        mockMvc.get("/api/auth/me") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.username") { value("admin") }
            jsonPath("$.data.role") { value("ADMIN") }
        }
    }
}
