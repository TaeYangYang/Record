package com.wenotes.domain.memo

interface MemoRepositoryCustom {
    fun search(
        userId: Long,
        status: MemoStatus?,
        keyword: String?,
        projectId: Long? = null,
        unassigned: Boolean? = null
    ): List<Memo>
}
