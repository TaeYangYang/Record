package com.myrecord.domain.memo.dto

import com.myrecord.domain.memo.MemoStatus
import jakarta.validation.constraints.NotNull

data class MemoStatusUpdateRequest(
    @field:NotNull val status: MemoStatus
)
