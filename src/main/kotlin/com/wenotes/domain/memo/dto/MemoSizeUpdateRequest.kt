package com.wenotes.domain.memo.dto

import com.wenotes.domain.memo.MemoSize
import jakarta.validation.constraints.NotNull

data class MemoSizeUpdateRequest(
    @field:NotNull val size: MemoSize?
)
