package com.wenotes.domain.memo.dto

import com.wenotes.domain.memo.MemoProgress
import java.time.LocalDateTime

data class MemoProgressResponse(
    val id: Long,
    val content: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
) {
    companion object {
        fun from(progress: MemoProgress) = MemoProgressResponse(
            id = progress.id,
            content = progress.content,
            createdAt = progress.createdAt,
            updatedAt = progress.updatedAt
        )
    }
}
