package com.wenotes.domain.memo.dto

import jakarta.validation.constraints.NotEmpty

data class MemoOrderUpdateRequest(
    @field:NotEmpty val memoIds: List<Long>
)
