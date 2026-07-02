package com.myrecord.domain.memo.dto

data class MemoSummaryResponse(
    val total: Long,
    val todo: Long,
    val inProgress: Long,
    val done: Long
)
