package com.myrecord.domain.memo

interface MemoRepositoryCustom {
    fun search(userId: Long, status: MemoStatus?, keyword: String?): List<Memo>
}
