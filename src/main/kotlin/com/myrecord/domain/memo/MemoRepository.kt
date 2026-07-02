package com.myrecord.domain.memo

import org.springframework.data.jpa.repository.JpaRepository

interface MemoRepository : JpaRepository<Memo, Long>, MemoRepositoryCustom {
    fun findByIdAndUserId(id: Long, userId: Long): Memo?
    fun countByUserId(userId: Long): Long
    fun countByUserIdAndStatus(userId: Long, status: MemoStatus): Long
}
