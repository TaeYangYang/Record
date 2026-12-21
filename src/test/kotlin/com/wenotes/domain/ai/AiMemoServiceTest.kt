package com.wenotes.domain.ai

import com.sun.net.httpserver.HttpServer
import com.wenotes.domain.memo.MemoStatus
import com.wenotes.domain.project.Project
import com.wenotes.domain.project.ProjectRepository
import com.wenotes.domain.user.User
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.InetSocketAddress
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 실제 Claude API 대신 로컬 HTTP 서버로 요청 형식과 응답 해석을 검증한다. */
class AiMemoServiceTest {

    private val projectRepository: ProjectRepository = mockk()
    private val user = User(username = "user", password = "encoded").apply { id = 1 }
    private val project = Project(name = "업무", color = null, user = user).apply { id = 7 }
    private var server: HttpServer? = null
    private var lastRequestBody = ""

    @AfterEach
    fun stop() {
        server?.stop(0)
    }

    private fun startFakeApi(status: Int, body: String): String {
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/") { exchange ->
            lastRequestBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        s.start()
        server = s
        return "http://127.0.0.1:${s.address.port}"
    }

    private fun messageResponse(text: String, stopReason: String = "end_turn") = """
        {"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-5",
         "content":[{"type":"text","text":${com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(text)}}],
         "stop_reason":"$stopReason","stop_sequence":null,
         "usage":{"input_tokens":10,"output_tokens":10}}
    """.trimIndent()

    @Test
    fun `AI 응답을 메모 초안으로 변환하고 본인 프로젝트만 인정`() {
        every { projectRepository.findByUserIdOrderByIdAsc(1) } returns listOf(project)
        val json = """{"title":"보고서 제출","content":"- 지표 정리\n- 이슈 요약","status":"IN_PROGRESS","startDate":"2026-12-21","endDate":"2026-12-24","projectId":7}"""
        val url = startFakeApi(200, messageResponse(json))
        val service = AiMemoService(projectRepository, "test-key", "claude-opus-5-5", url)

        val draft = service.draft(user, "금요일까지 보고서 내야함 지표정리 이슈요약 하는중")

        assertEquals("보고서 제출", draft.title)
        assertEquals(MemoStatus.IN_PROGRESS, draft.status)
        assertEquals(LocalDate.of(2026, 12, 24), draft.endDate)
        assertEquals(7L, draft.projectId)
        assertTrue(lastRequestBody.contains("\"output_config\""))
        assertTrue(lastRequestBody.contains("\"fallbacks\""))
        assertTrue(lastRequestBody.contains("업무"))
    }

    @Test
    fun `목록에 없는 프로젝트 id와 잘못된 날짜는 비움`() {
        every { projectRepository.findByUserIdOrderByIdAsc(1) } returns listOf(project)
        val json = """{"title":"장보기","content":"우유","status":"WHATEVER","startDate":"모름","endDate":"","projectId":99}"""
        val url = startFakeApi(200, messageResponse(json))
        val service = AiMemoService(projectRepository, "test-key", "claude-opus-5-5", url)

        val draft = service.draft(user, "우유 사기")

        assertNull(draft.projectId)
        assertNull(draft.startDate)
        assertNull(draft.endDate)
        assertEquals(MemoStatus.TODO, draft.status)
    }

    @Test
    fun `API 키가 없으면 AI 기능 비활성`() {
        every { projectRepository.findByUserIdOrderByIdAsc(1) } returns emptyList()
        val service = AiMemoService(projectRepository, "", "claude-opus-5-5")

        assertThrows<AiUnavailableException> { service.draft(user, "아무거나") }
    }

    @Test
    fun `API 오류는 AI 사용 불가 예외로 변환`() {
        every { projectRepository.findByUserIdOrderByIdAsc(1) } returns emptyList()
        val url = startFakeApi(400, """{"type":"error","error":{"type":"invalid_request_error","message":"bad"}}""")
        val service = AiMemoService(projectRepository, "test-key", "claude-opus-5-5", url)

        assertThrows<AiUnavailableException> { service.draft(user, "아무거나") }
    }
}
