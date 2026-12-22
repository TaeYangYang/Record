package com.wenotes.domain.memo.dto

import com.wenotes.domain.memo.Memo
import com.wenotes.domain.memo.MemoSize
import com.wenotes.domain.memo.MemoStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class MemoResponse(
    val id: Long,
    val title: String,
    val content: String?,
    val status: MemoStatus,
    val statusLabel: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val projectId: Long?,
    val projectName: String?,
    val projectColor: String?,
    val sortOrder: Long?,
    val size: MemoSize,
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
            startDate = memo.startDate,
            endDate = memo.endDate,
            projectId = memo.project?.id,
            projectName = memo.project?.name,
            projectColor = memo.project?.color,
            sortOrder = memo.sortOrder,
            size = memo.size ?: MemoSize.MEDIUM,
            createdAt = memo.createdAt,
            updatedAt = memo.updatedAt
        )
    }
}
