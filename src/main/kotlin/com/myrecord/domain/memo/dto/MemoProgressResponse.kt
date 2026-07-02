package com.myrecord.domain.memo.dto

import com.myrecord.domain.memo.MemoProgress
import java.time.LocalDateTime

data class MemoProgressResponse(
    val id: Long,
    val content: String,
    val createdAt: LocalDateTime
) {
    companion object {
        fun from(progress: MemoProgress) = MemoProgressResponse(
            id = progress.id,
            content = progress.content,
            createdAt = progress.createdAt
        )
    }
}
