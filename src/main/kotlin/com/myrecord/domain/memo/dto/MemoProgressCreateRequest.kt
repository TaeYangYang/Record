package com.myrecord.domain.memo.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class MemoProgressCreateRequest(
    @field:NotBlank @field:Size(max = 1000) val content: String
)
