package com.wenotes.domain.memo.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull

// 포스트잇 크기(px). 화면에서도 같은 범위로 제한한다.
data class MemoSizeUpdateRequest(
    @field:NotNull @field:Min(180) @field:Max(1200) val width: Int?,
    @field:NotNull @field:Min(140) @field:Max(1200) val height: Int?
)
