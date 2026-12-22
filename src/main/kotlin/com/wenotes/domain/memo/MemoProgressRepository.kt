package com.wenotes.domain.memo

import org.springframework.data.jpa.repository.JpaRepository

interface MemoProgressRepository : JpaRepository<MemoProgress, Long> {
    fun findByMemoIdOrderByCreatedAtDesc(memoId: Long): List<MemoProgress>
    fun deleteByMemoId(memoId: Long)
    fun findByIdAndMemoId(id: Long, memoId: Long): MemoProgress?
}
