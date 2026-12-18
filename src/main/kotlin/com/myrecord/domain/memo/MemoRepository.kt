package com.myrecord.domain.memo

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface MemoRepository : JpaRepository<Memo, Long>, MemoRepositoryCustom {
    fun findByIdAndUserId(id: Long, userId: Long): Memo?
    fun countByUserId(userId: Long): Long
    fun countByUserIdAndStatus(userId: Long, status: MemoStatus): Long

    @Modifying(flushAutomatically = true)
    @Query("update Memo m set m.project = null where m.project.id = :projectId")
    fun clearProjectByProjectId(projectId: Long)
}
