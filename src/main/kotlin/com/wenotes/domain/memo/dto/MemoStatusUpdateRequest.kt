package com.wenotes.domain.memo.dto

import com.wenotes.domain.memo.MemoStatus
import jakarta.validation.constraints.NotNull

data class MemoStatusUpdateRequest(
    @field:NotNull val status: MemoStatus
)
