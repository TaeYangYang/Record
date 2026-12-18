package com.myrecord.domain.memo.dto

import com.myrecord.domain.memo.MemoStatus
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class MemoUpdateRequest(
    @field:NotBlank @field:Size(max = 200) val title: String,
    val content: String? = null,
    @field:NotNull val status: MemoStatus,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val projectId: Long? = null
)
