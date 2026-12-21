package com.wenotes.domain.memo

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface MemoRepository : JpaRepository<Memo, Long>, MemoRepositoryCustom {
    fun findByIdAndUserId(id: Long, userId: Long): Memo?
    fun countByUserId(userId: Long): Long
    fun countByUserIdAndStatus(userId: Long, status: MemoStatus): Long

    @Query("select min(m.sortOrder) from Memo m where m.user.id = :userId")
    fun findMinSortOrder(userId: Long): Long?

    // 벌크 업데이트라 @LastModifiedDate(수정일)가 갱신되지 않는다 - 순서 이동은 메모 수정으로 보지 않기 위함
    @Modifying(flushAutomatically = true)
    @Query("update Memo m set m.sortOrder = :sortOrder where m.id = :id and m.user.id = :userId")
    fun updateSortOrder(id: Long, userId: Long, sortOrder: Long): Int

    @Modifying(flushAutomatically = true)
    @Query("update Memo m set m.project = null where m.project.id = :projectId")
    fun clearProjectByProjectId(projectId: Long)
}
