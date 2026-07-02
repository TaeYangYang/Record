package com.myrecord.domain.memo.dto

import com.myrecord.domain.memo.Memo
import com.myrecord.domain.memo.MemoStatus
import java.time.LocalDateTime

data class MemoResponse(
    val id: Long,
    val title: String,
    val content: String?,
    val status: MemoStatus,
    val statusLabel: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
) {
    companion object {
        fun from(memo: Memo) = MemoResponse(
            id = memo.id,
            title = memo.title,
            content = memo.content,
            status = memo.status,
            statusLabel = memo.status.label,
            createdAt = memo.createdAt,
            updatedAt = memo.updatedAt
        )
    }
}
