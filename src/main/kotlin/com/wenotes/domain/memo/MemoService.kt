package com.wenotes.domain.memo

import com.wenotes.domain.memo.dto.MemoCreateRequest
import com.wenotes.domain.memo.dto.MemoOrderUpdateRequest
import com.wenotes.domain.memo.dto.MemoProgressCreateRequest
import com.wenotes.domain.memo.dto.MemoProgressUpdateRequest
import com.wenotes.domain.memo.dto.MemoSizeUpdateRequest
import com.wenotes.domain.memo.dto.MemoProgressResponse
import com.wenotes.domain.memo.dto.MemoResponse
import com.wenotes.domain.memo.dto.MemoStatusUpdateRequest
import com.wenotes.domain.memo.dto.MemoSummaryResponse
import com.wenotes.domain.memo.dto.MemoUpdateRequest
import com.wenotes.domain.project.Project
import com.wenotes.domain.project.ProjectRepository
import com.wenotes.domain.user.User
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
                project = resolveProject(user, request.projectId),
                // 새 메모는 맨 앞에 오도록 현재 최소 순서보다 1 작게 둔다(아직 순서를 정한 메모가 없으면 null)
                sortOrder = memoRepository.findMinSortOrder(user.id)?.minus(1)
            )
        )
        return MemoResponse.from(memo)
    }

    /**
     * 화면에 보이는 메모들의 새 순서를 받아 저장한다.
     * 필터로 가려진 메모의 상대 위치는 유지하기 위해, 전체 순서에서 보이는 메모들이 차지하던 자리에만 새 순서대로 채워 넣은 뒤
     * 전체를 0부터 다시 번호 매긴다.
     */
    @Transactional
    fun reorder(user: User, request: MemoOrderUpdateRequest) {
        val ids = request.memoIds
        if (ids.toSet().size != ids.size) {
            throw IllegalArgumentException("중복된 메모가 포함됨")
        }
        val all = memoRepository.search(user.id, null, null)
        val allIds = all.map { it.id }
        val moving = ids.toSet()
        if (!allIds.containsAll(moving)) {
            throw NoSuchElementException("메모를 찾을 수 없음")
        }
        val queue = ArrayDeque(ids)
        val merged = allIds.map { if (it in moving) queue.removeFirst() else it }
        merged.forEachIndexed { index, id ->
            memoRepository.updateSortOrder(id, user.id, index.toLong())
        }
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

    @Transactional
    fun updateProgress(user: User, memoId: Long, progressId: Long, request: MemoProgressUpdateRequest): MemoProgressResponse {
        findOwnedMemo(user, memoId)
        val progress = findProgress(memoId, progressId)
        progress.updateContent(request.content)
        memoProgressRepository.flush()
        return MemoProgressResponse.from(progress)
    }

    @Transactional
    fun deleteProgress(user: User, memoId: Long, progressId: Long) {
        findOwnedMemo(user, memoId)
        memoProgressRepository.delete(findProgress(memoId, progressId))
    }

    @Transactional
    fun changeSize(user: User, id: Long, request: MemoSizeUpdateRequest): MemoResponse {
        findOwnedMemo(user, id)
        memoRepository.updateSize(id, user.id, request.width!!, request.height!!)
        return MemoResponse.from(findOwnedMemo(user, id))
    }

    private fun findProgress(memoId: Long, progressId: Long): MemoProgress =
        memoProgressRepository.findByIdAndMemoId(progressId, memoId)
            ?: throw NoSuchElementException("진행 기록을 찾을 수 없음")

    private fun findOwnedMemo(user: User, id: Long): Memo =
        memoRepository.findByIdAndUserId(id, user.id)
            ?: throw NoSuchElementException("메모를 찾을 수 없음")

    private fun resolveProject(user: User, projectId: Long?): Project? =
        projectId?.let {
            projectRepository.findByIdAndUserId(it, user.id)
                ?: throw NoSuchElementException("프로젝트를 찾을 수 없음")
        }
}
