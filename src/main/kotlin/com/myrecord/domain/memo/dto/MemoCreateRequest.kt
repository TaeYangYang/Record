package com.myrecord.domain.memo.dto

import com.myrecord.domain.memo.MemoStatus
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class MemoCreateRequest(
    @field:NotBlank @field:Size(max = 200) val title: String,
    val content: String? = null,
    val status: MemoStatus = MemoStatus.TODO,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val projectId: Long? = null
)
