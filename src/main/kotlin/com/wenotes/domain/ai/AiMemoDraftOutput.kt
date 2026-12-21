package com.wenotes.domain.ai

import com.fasterxml.jackson.annotation.JsonPropertyDescription

/**
 * Claude 구조화 출력(Structured Outputs) 스키마.
 * 값이 없음을 null 대신 빈 문자열/0으로 표현해 스키마를 단순하게 유지한다.
 */
data class AiMemoDraftOutput(
    @field:JsonPropertyDescription("메모 제목. 핵심을 담은 한 줄, 60자 이내")
    val title: String = "",

    @field:JsonPropertyDescription("정리된 메모 본문. 필요하면 '- ' 글머리표 목록 사용. 사용자가 쓰지 않은 사실은 추가하지 않음")
    val content: String = "",

    @field:JsonPropertyDescription("진행상태. TODO(아직 시작 안 함), IN_PROGRESS(진행 중), DONE(완료) 중 하나")
    val status: String = "TODO",

    @field:JsonPropertyDescription("시작일 yyyy-MM-dd. 언급이 없으면 빈 문자열")
    val startDate: String = "",

    @field:JsonPropertyDescription("종료일(마감일) yyyy-MM-dd. 언급이 없으면 빈 문자열")
    val endDate: String = "",

    @field:JsonPropertyDescription("목록에 주어진 프로젝트 중 가장 알맞은 프로젝트의 id. 알맞은 것이 없으면 0")
    val projectId: Long = 0
)
