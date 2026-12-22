package com.wenotes.domain.project

import com.wenotes.domain.user.dto.SignupRequest
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import redis.embedded.RedisServer
import tools.jackson.databind.ObjectMapper

@SpringBootTest
@AutoConfigureMockMvc
class ProjectMemoIntegrationTest {

    companion object {
        private const val REDIS_PORT = 16401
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

    private fun signup(username: String): String {
        val result = mockMvc.post("/api/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(SignupRequest(username, "password123", "$username@example.com"))
        }.andExpect { status { isOk() } }.andReturn()
        return objectMapper.readTree(result.response.contentAsString).at("/data/accessToken").asText()
    }

    private fun createProject(token: String, name: String, color: String? = "#3b82f6"): Long {
        val result = mockMvc.post("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to name, "color" to color))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value(name) }
        }.andReturn()
        return objectMapper.readTree(result.response.contentAsString).at("/data/id").asLong()
    }

    private fun createMemo(token: String, title: String, projectId: Long?): Long {
        val body = mutableMapOf<String, Any?>("title" to title, "content" to "내용", "status" to "TODO")
        if (projectId != null) body["projectId"] = projectId
        val result = mockMvc.post("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(body)
        }.andExpect { status { isOk() } }.andReturn()
        return objectMapper.readTree(result.response.contentAsString).at("/data/id").asLong()
    }

    @Test
    fun `프로젝트 CRUD 및 메모 배정 필터 삭제 후 미분류 유지 전체 흐름`() {
        val token = signup("projflowuser")

        // 1) 프로젝트 생성 + 목록 조회
        val projectId = createProject(token, "업무", "#3B82F6")
        mockMvc.get("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(1) }
            jsonPath("$.data[0].id") { value(projectId) }
            jsonPath("$.data[0].name") { value("업무") }
            jsonPath("$.data[0].color") { value("#3b82f6") }
        }

        // 2) 같은 이름으로 중복 생성 시 400
        mockMvc.post("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "업무"))
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
        }

        // 3) 빈 이름 생성 시 400
        mockMvc.post("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "  "))
        }.andExpect { status { isBadRequest() } }

        // 4) 프로젝트에 메모 생성 + 미분류 메모 생성
        val projectMemoId = createMemo(token, "업무 메모", projectId)
        val unassignedMemoId = createMemo(token, "미분류 메모", null)

        // 5) 프로젝트 필터 조회
        mockMvc.get("/api/memos?projectId=$projectId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(1) }
            jsonPath("$.data[0].id") { value(projectMemoId) }
            jsonPath("$.data[0].projectId") { value(projectId) }
            jsonPath("$.data[0].projectName") { value("업무") }
            jsonPath("$.data[0].projectColor") { value("#3b82f6") }
        }

        // 6) 미분류 필터 조회
        mockMvc.get("/api/memos?unassigned=true") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(1) }
            jsonPath("$.data[0].id") { value(unassignedMemoId) }
            jsonPath("$.data[0].projectId") { doesNotExist() }
        }

        // 7) 전체 조회는 두 메모 모두
        mockMvc.get("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(2) }
        }

        // 8) 프로젝트 이름/색상 수정 -> 메모 응답에도 반영
        mockMvc.patch("/api/projects/$projectId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "업무2", "color" to "#ef4444"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("업무2") }
            jsonPath("$.data.color") { value("#ef4444") }
        }
        mockMvc.get("/api/memos/$projectMemoId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.projectName") { value("업무2") }
            jsonPath("$.data.projectColor") { value("#ef4444") }
        }

        // 9) 수정 시 projectId를 null로 보내면 미분류로 변경, 다시 배정 가능
        mockMvc.put("/api/memos/$projectMemoId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("title" to "업무 메모", "content" to "내용", "status" to "TODO", "projectId" to null)
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.projectId") { doesNotExist() }
        }
        mockMvc.get("/api/memos?unassigned=true") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data.length()") { value(2) } }

        mockMvc.put("/api/memos/$projectMemoId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("title" to "업무 메모", "content" to "내용", "status" to "TODO", "projectId" to projectId)
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.projectId") { value(projectId) }
            jsonPath("$.data.projectName") { value("업무2") }
        }

        // 10) 프로젝트 삭제 -> 메모는 남아 미분류로 이동
        mockMvc.delete("/api/projects/$projectId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
        }
        mockMvc.get("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data.length()") { value(0) } }

        mockMvc.get("/api/memos/$projectMemoId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.title") { value("업무 메모") }
            jsonPath("$.data.projectId") { doesNotExist() }
            jsonPath("$.data.projectName") { doesNotExist() }
        }
        mockMvc.get("/api/memos?unassigned=true") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data.length()") { value(2) } }
    }

    @Test
    fun `다른 사용자의 프로젝트는 수정하거나 삭제할 수 없고 메모에도 배정할 수 없음`() {
        val ownerToken = signup("projowner")
        val otherToken = signup("projother")
        val projectId = createProject(ownerToken, "비밀 프로젝트", null)

        mockMvc.patch("/api/projects/$projectId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $otherToken")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "탈취"))
        }.andExpect { status { isNotFound() } }

        mockMvc.delete("/api/projects/$projectId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $otherToken")
        }.andExpect { status { isNotFound() } }

        mockMvc.post("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $otherToken")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("title" to "남의 프로젝트", "status" to "TODO", "projectId" to projectId)
            )
        }.andExpect { status { isNotFound() } }

        // 프로젝트 목록은 소유자별로 분리됨
        mockMvc.get("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $otherToken")
        }.andExpect { jsonPath("$.data.length()") { value(0) } }

        mockMvc.get("/api/projects") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $ownerToken")
        }.andExpect {
            jsonPath("$.data.length()") { value(1) }
            jsonPath("$.data[0].name") { value("비밀 프로젝트") }
        }
    }

    @Test
    fun `메모 순서 변경이 목록 조회에 반영되고 수정일은 바뀌지 않음`() {
        val token = signup("orderuser")
        val first = createMemo(token, "첫째", null)
        val second = createMemo(token, "둘째", null)
        val third = createMemo(token, "셋째", null)

        val before = mockMvc.get("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andReturn()
        val beforeUpdatedAt = objectMapper.readTree(before.response.contentAsString).at("/data")
            .associate { it.at("/id").asLong() to it.at("/updatedAt").asText() }

        mockMvc.put("/api/memos/order") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("memoIds" to listOf(first, third, second)))
        }.andExpect { status { isOk() } }

        val after = mockMvc.get("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].id") { value(first) }
            jsonPath("$.data[1].id") { value(third) }
            jsonPath("$.data[2].id") { value(second) }
        }.andReturn()
        objectMapper.readTree(after.response.contentAsString).at("/data").forEach {
            kotlin.test.assertEquals(beforeUpdatedAt[it.at("/id").asLong()], it.at("/updatedAt").asText())
        }

        // 순서를 정한 뒤 새로 만든 메모는 맨 앞에 온다
        val fourth = createMemo(token, "넷째", null)
        mockMvc.get("/api/memos") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data[0].id") { value(fourth) } }
    }

    @Test
    fun `진행 기록 수정 삭제와 메모 크기 변경, 다른 사용자는 접근 불가`() {
        val token = signup("progressuser")
        val other = signup("progressother")
        val memoId = createMemo(token, "진행 메모", null)

        val added = mockMvc.post("/api/memos/$memoId/progresses") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("content" to "초안 작성"))
        }.andExpect { status { isOk() } }.andReturn()
        val progressId = objectMapper.readTree(added.response.contentAsString).at("/data/id").asLong()
        // 새로 쓴 기록은 작성일=수정일이어야 화면에 "(수정됨)"이 붙지 않음
        val addedJson = objectMapper.readTree(added.response.contentAsString).at("/data")
        kotlin.test.assertEquals(addedJson.get("createdAt").asText(), addedJson.get("updatedAt").asText())

        mockMvc.put("/api/memos/$memoId/progresses/$progressId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("content" to "초안 작성 완료"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.content") { value("초안 작성 완료") }
        }

        // 다른 사용자는 남의 진행 기록을 수정할 수 없음
        mockMvc.put("/api/memos/$memoId/progresses/$progressId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $other")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("content" to "해킹"))
        }.andExpect { status { isNotFound() } }

        val before = mockMvc.get("/api/memos/$memoId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data.noteWidth") { doesNotExist() } }.andReturn()
        val beforeUpdatedAt = objectMapper.readTree(before.response.contentAsString).at("/data/updatedAt").asText()

        mockMvc.patch("/api/memos/$memoId/size") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = """{"width":420,"height":320}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.noteWidth") { value(420) }
            jsonPath("$.data.noteHeight") { value(320) }
            jsonPath("$.data.updatedAt") { value(beforeUpdatedAt) }
        }

        // 허용 범위를 벗어난 크기는 거부
        mockMvc.patch("/api/memos/$memoId/size") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = """{"width":50,"height":320}"""
        }.andExpect { status { isBadRequest() } }

        mockMvc.delete("/api/memos/$memoId/progresses/$progressId") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { status { isOk() } }
        mockMvc.get("/api/memos/$memoId/progresses") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { jsonPath("$.data.length()") { value(0) } }
    }
}
