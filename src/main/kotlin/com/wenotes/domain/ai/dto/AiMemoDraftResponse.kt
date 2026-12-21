package com.wenotes.domain.ai.dto

import com.wenotes.domain.memo.MemoStatus
import java.time.LocalDate

data class AiMemoDraftResponse(
    val title: String,
    val content: String,
    val status: MemoStatus,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val projectId: Long?
)
