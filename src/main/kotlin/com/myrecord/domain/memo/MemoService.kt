package com.myrecord.domain.memo

import com.myrecord.domain.memo.dto.MemoCreateRequest
import com.myrecord.domain.memo.dto.MemoProgressCreateRequest
import com.myrecord.domain.memo.dto.MemoProgressResponse
import com.myrecord.domain.memo.dto.MemoResponse
import com.myrecord.domain.memo.dto.MemoStatusUpdateRequest
import com.myrecord.domain.memo.dto.MemoSummaryResponse
import com.myrecord.domain.memo.dto.MemoUpdateRequest
import com.myrecord.domain.project.Project
import com.myrecord.domain.project.ProjectRepository
import com.myrecord.domain.user.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class MemoService(
    private val memoRepository: MemoRepository,
    private val memoProgressRepository: MemoProgressRepository,
    private val projectRepository: ProjectRepository
) {
    fun getMemos(
        user: User,
        status: MemoStatus?,
        keyword: String?,
        projectId: Long? = null,
        unassigned: Boolean? = null
    ): List<MemoResponse> =
        memoRepository.search(user.id, status, keyword, projectId, unassigned).map(MemoResponse::from)

    fun getMemo(user: User, id: Long): MemoResponse =
        MemoResponse.from(findOwnedMemo(user, id))

    fun getSummary(user: User): MemoSummaryResponse =
        MemoSummaryResponse(
            total = memoRepository.countByUserId(user.id),
            todo = memoRepository.countByUserIdAndStatus(user.id, MemoStatus.TODO),
            inProgress = memoRepository.countByUserIdAndStatus(user.id, MemoStatus.IN_PROGRESS),
            done = memoRepository.countByUserIdAndStatus(user.id, MemoStatus.DONE)
        )

    @Transactional
    fun create(user: User, request: MemoCreateRequest): MemoResponse {
        val memo = memoRepository.save(
            Memo(
                title = request.title,
                content = request.content,
                status = request.status,
                startDate = request.startDate,
                endDate = request.endDate,
                user = user,
                project = resolveProject(user, request.projectId)
            )
        )
        return MemoResponse.from(memo)
    }

    @Transactional
    fun update(user: User, id: Long, request: MemoUpdateRequest): MemoResponse {
        val memo = findOwnedMemo(user, id)
        memo.update(
            request.title,
            request.content,
            request.status,
            request.startDate,
            request.endDate,
            resolveProject(user, request.projectId)
        )
        return MemoResponse.from(memo)
    }

    @Transactional
    fun changeStatus(user: User, id: Long, request: MemoStatusUpdateRequest): MemoResponse {
        val memo = findOwnedMemo(user, id)
        memo.changeStatus(request.status)
        return MemoResponse.from(memo)
    }

    @Transactional
    fun delete(user: User, id: Long) {
        val memo = findOwnedMemo(user, id)
        memoProgressRepository.deleteByMemoId(id)
        memoRepository.delete(memo)
    }

    fun getProgresses(user: User, memoId: Long): List<MemoProgressResponse> {
        findOwnedMemo(user, memoId)
        return memoProgressRepository.findByMemoIdOrderByCreatedAtDesc(memoId)
            .map(MemoProgressResponse::from)
    }

    @Transactional
    fun addProgress(user: User, memoId: Long, request: MemoProgressCreateRequest): MemoProgressResponse {
        val memo = findOwnedMemo(user, memoId)
        val progress = memoProgressRepository.save(MemoProgress(content = request.content, memo = memo))
        return MemoProgressResponse.from(progress)
    }

    private fun findOwnedMemo(user: User, id: Long): Memo =
        memoRepository.findByIdAndUserId(id, user.id)
            ?: throw NoSuchElementException("메모를 찾을 수 없음")

    private fun resolveProject(user: User, projectId: Long?): Project? =
        projectId?.let {
            projectRepository.findByIdAndUserId(it, user.id)
                ?: throw NoSuchElementException("프로젝트를 찾을 수 없음")
        }
}
