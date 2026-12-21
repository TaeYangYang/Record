package com.wenotes.domain.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.wenotes.domain.ai.dto.AiMemoDraftResponse
import com.wenotes.domain.memo.MemoStatus
import com.wenotes.domain.project.ProjectRepository
import com.wenotes.domain.user.User
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** 사용자가 대충 적은 내용을 Claude로 정리해 메모 초안(제목·본문·상태·기간·프로젝트)을 만든다. 저장은 하지 않는다. */
@Service
class AiMemoService(
    private val projectRepository: ProjectRepository,
    @Value("\${app.ai.api-key:}") private val apiKey: String,
    @Value("\${app.ai.model:claude-opus-5-5}") private val model: String,
    @Value("\${app.ai.base-url:}") private val baseUrl: String = ""
) {
    private val log = LoggerFactory.getLogger(javaClass)

    private val client: AnthropicClient? by lazy {
        apiKey.takeIf { it.isNotBlank() }?.let {
            AnthropicOkHttpClient.builder()
                .apiKey(it)
                .timeout(Duration.ofSeconds(60))
                .apply { if (baseUrl.isNotBlank()) baseUrl(baseUrl) }
                .build()
        }
    }

    fun draft(user: User, rawText: String): AiMemoDraftResponse {
        val anthropic = client ?: throw AiUnavailableException("AI 기능이 설정되지 않음(ANTHROPIC_API_KEY 필요)")
        val projects = projectRepository.findByUserIdOrderByIdAsc(user.id)
        val today = LocalDate.now(ZoneId.of("Asia/Seoul"))

        val projectList = if (projects.isEmpty()) "(없음)" else projects.joinToString("\n") { "- id=${it.id}: ${it.name}" }
        val system = """
            너는 개인 메모 앱의 정리 도우미다. 사용자가 두서없이 적은 내용을 하나의 메모로 정리한다.
            - 사용자가 쓴 내용만 정리하고, 없는 사실이나 일정을 지어내지 않는다.
            - 한국어로 쓴다. 본문은 읽기 쉽게 다듬되 원래 정보는 빠뜨리지 않는다.
            - "내일", "다음 주 금요일" 같은 상대 날짜는 오늘 날짜를 기준으로 yyyy-MM-dd로 바꾼다.
            - 프로젝트는 아래 목록에서만 고른다. 확실하지 않으면 0으로 둔다.

            오늘 날짜: $today (${today.dayOfWeek})
            프로젝트 목록:
            $projectList
        """.trimIndent()

        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(4000L)
            .system(system)
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
            .addUserMessage(rawText)
            .outputConfig(AiMemoDraftOutput::class.java)
            .build()

        val response = try {
            anthropic.beta().messages().create(params)
        } catch (e: AnthropicServiceException) {
            log.warn("Claude API 호출 실패: status={}, type={}", e.statusCode(), e.type().orElse(null))
            throw AiUnavailableException("AI 요청에 실패함. 잠시 후 다시 시도해주세요")
        }

        if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw IllegalArgumentException("AI가 이 내용을 정리할 수 없음. 직접 입력해주세요")
        }

        val output = response.content().asSequence()
            .mapNotNull { it.text().orElse(null)?.text() }
            .firstOrNull()
            ?: throw AiUnavailableException("AI 응답을 해석하지 못함")

        return AiMemoDraftResponse(
            title = output.title.trim().take(200).ifBlank { rawText.trim().lineSequence().first().take(60) },
            content = output.content.trim(),
            status = MemoStatus.entries.firstOrNull { it.name == output.status } ?: MemoStatus.TODO,
            startDate = parseDate(output.startDate),
            endDate = parseDate(output.endDate),
            // 다른 사용자의 프로젝트 id가 들어오지 않도록 본인 프로젝트 목록 안에서만 인정
            projectId = projects.firstOrNull { it.id == output.projectId }?.id
        ).let { draft ->
            if (draft.startDate != null && draft.endDate != null && draft.startDate.isAfter(draft.endDate)) {
                draft.copy(endDate = null)
            } else draft
        }
    }

    private fun parseDate(value: String): LocalDate? =
        value.trim().takeIf { it.isNotEmpty() }?.let {
            try {
                LocalDate.parse(it)
            } catch (e: DateTimeParseException) {
                null
            }
        }
}

class AiUnavailableException(message: String) : RuntimeException(message)
