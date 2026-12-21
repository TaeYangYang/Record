package com.wenotes.domain.memo

import com.wenotes.domain.memo.dto.MemoCreateRequest
import com.wenotes.domain.memo.dto.MemoOrderUpdateRequest
import com.wenotes.domain.memo.dto.MemoProgressCreateRequest
import com.wenotes.domain.memo.dto.MemoStatusUpdateRequest
import com.wenotes.domain.memo.dto.MemoUpdateRequest
import com.wenotes.domain.project.Project
import com.wenotes.domain.project.ProjectRepository
import com.wenotes.domain.user.User
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MemoServiceTest {

    private val memoRepository: MemoRepository = mockk()
    private val memoProgressRepository: MemoProgressRepository = mockk()
    private val projectRepository: ProjectRepository = mockk()
    private val memoService = MemoService(memoRepository, memoProgressRepository, projectRepository)

    private val user = User(username = "user", password = "encoded").apply { id = 1 }
    private val project = Project(name = "업무", color = "#3b82f6", user = user).apply { id = 7 }
    private val otherProject = Project(name = "개인", color = "#22c55e", user = user).apply { id = 8 }

    init {
        every { memoRepository.findMinSortOrder(any()) } returns null
    }

    @Test
    fun `메모 생성 성공`() {
        val request = MemoCreateRequest(title = "할 일", content = "내용", status = MemoStatus.TODO)
        val saved = slot<Memo>()
        every { memoRepository.save(capture(saved)) } answers { saved.captured.apply { id = 10 } }

        val result = memoService.create(user, request)

        assertEquals("할 일", result.title)
        assertEquals(MemoStatus.TODO, result.status)
        assertEquals("할 일", result.statusLabel)
        assertEquals(user, saved.captured.user)
        assertNull(result.projectId)
        assertNull(result.projectName)
        verify(exactly = 1) { memoRepository.save(any()) }
    }

    @Test
    fun `프로젝트를 지정해 메모 생성 성공`() {
        val request = MemoCreateRequest(title = "업무 메모", projectId = 7)
        val saved = slot<Memo>()
        every { projectRepository.findByIdAndUserId(7, 1) } returns project
        every { memoRepository.save(capture(saved)) } answers { saved.captured.apply { id = 10 } }

        val result = memoService.create(user, request)

        assertEquals(project, saved.captured.project)
        assertEquals(7, result.projectId)
        assertEquals("업무", result.projectName)
        assertEquals("#3b82f6", result.projectColor)
    }

    @Test
    fun `본인 소유가 아니거나 없는 프로젝트로 메모 생성 시 예외`() {
        every { projectRepository.findByIdAndUserId(7, 1) } returns null

        assertThrows<NoSuchElementException> {
            memoService.create(user, MemoCreateRequest(title = "업무 메모", projectId = 7))
        }
        verify(exactly = 0) { memoRepository.save(any()) }
    }

    @Test
    fun `메모 수정으로 프로젝트 재배정 성공`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.TODO, user = user, project = project)
            .apply { id = 5 }
        every { memoRepository.findByIdAndUserId(5, 1) } returns memo
        every { projectRepository.findByIdAndUserId(8, 1) } returns otherProject

        val result = memoService.update(
            user,
            5,
            MemoUpdateRequest(title = "작업", status = MemoStatus.TODO, projectId = 8)
        )

        assertEquals(otherProject, memo.project)
        assertEquals(8, result.projectId)
        assertEquals("개인", result.projectName)
    }

    @Test
    fun `메모 수정에서 projectId를 비우면 미분류로 변경`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.TODO, user = user, project = project)
            .apply { id = 5 }
        every { memoRepository.findByIdAndUserId(5, 1) } returns memo

        val result = memoService.update(
            user,
            5,
            MemoUpdateRequest(title = "작업", status = MemoStatus.TODO, projectId = null)
        )

        assertNull(memo.project)
        assertNull(result.projectId)
        assertNull(result.projectName)
    }

    @Test
    fun `프로젝트 필터로 메모 목록 조회 시 조건이 전달됨`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.TODO, user = user, project = project)
            .apply { id = 5 }
        every { memoRepository.search(1, null, null, 7L, null) } returns listOf(memo)

        val result = memoService.getMemos(user, null, null, projectId = 7L)

        assertEquals(1, result.size)
        assertEquals(7, result[0].projectId)
        verify(exactly = 1) { memoRepository.search(1, null, null, 7L, null) }
    }

    @Test
    fun `미분류 필터로 메모 목록 조회 시 조건이 전달됨`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.TODO, user = user).apply { id = 6 }
        every { memoRepository.search(1, null, null, null, true) } returns listOf(memo)

        val result = memoService.getMemos(user, null, null, unassigned = true)

        assertEquals(1, result.size)
        assertNull(result[0].projectId)
        verify(exactly = 1) { memoRepository.search(1, null, null, null, true) }
    }

    @Test
    fun `상태 변경 성공`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.TODO, user = user).apply { id = 5 }
        every { memoRepository.findByIdAndUserId(5, 1) } returns memo

        val result = memoService.changeStatus(user, 5, MemoStatusUpdateRequest(MemoStatus.DONE))

        assertEquals(MemoStatus.DONE, result.status)
        assertEquals("완료", result.statusLabel)
    }

    @Test
    fun `존재하지 않는 메모 조회 시 예외`() {
        every { memoRepository.findByIdAndUserId(99, 1) } returns null

        assertThrows<NoSuchElementException> {
            memoService.getMemo(user, 99)
        }
    }

    @Test
    fun `다른 사용자의 메모는 조회되지 않아 예외`() {
        // 소유자 조건(findByIdAndUserId)에 걸려 null 반환됨을 검증
        every { memoRepository.findByIdAndUserId(5, 1) } returns null

        assertThrows<NoSuchElementException> {
            memoService.changeStatus(user, 5, MemoStatusUpdateRequest(MemoStatus.DONE))
        }
    }

    @Test
    fun `진행 기록 추가 성공`() {
        val memo = Memo(title = "작업", content = null, status = MemoStatus.IN_PROGRESS, user = user).apply { id = 5 }
        every { memoRepository.findByIdAndUserId(5, 1) } returns memo
        val saved = slot<MemoProgress>()
        every { memoProgressRepository.save(capture(saved)) } answers { saved.captured.apply { id = 100 } }

        val result = memoService.addProgress(user, 5, MemoProgressCreateRequest("오늘 여기까지 진행함"))

        assertEquals("오늘 여기까지 진행함", result.content)
        assertEquals(memo, saved.captured.memo)
        verify(exactly = 1) { memoProgressRepository.save(any()) }
    }

    @Test
    fun `본인 메모가 아니면 진행 기록을 추가할 수 없음`() {
        every { memoRepository.findByIdAndUserId(5, 1) } returns null

        assertThrows<NoSuchElementException> {
            memoService.addProgress(user, 5, MemoProgressCreateRequest("내용"))
        }
    }

    @Test
    fun `새 메모는 기존 최소 순서보다 앞에 배치됨`() {
        val saved = slot<Memo>()
        every { memoRepository.findMinSortOrder(1) } returns 3
        every { memoRepository.save(capture(saved)) } answers { saved.captured.apply { id = 11 } }

        memoService.create(user, MemoCreateRequest(title = "새 메모"))

        assertEquals(2L, saved.captured.sortOrder)
    }

    @Test
    fun `필터로 보이는 메모만 재정렬해도 숨겨진 메모의 자리는 유지됨`() {
        // 전체 순서: 1, 2, 3, 4 / 화면에는 1, 3, 4만 보이고 3 -> 4 -> 1 순으로 옮김
        val memos = listOf(1L, 2L, 3L, 4L).map { Memo(title = "m$it", user = user).apply { id = it } }
        every { memoRepository.search(1, null, null) } returns memos
        every { memoRepository.updateSortOrder(any(), 1, any()) } returns 1

        memoService.reorder(user, MemoOrderUpdateRequest(listOf(3L, 4L, 1L)))

        verify { memoRepository.updateSortOrder(3, 1, 0) }
        verify { memoRepository.updateSortOrder(2, 1, 1) }
        verify { memoRepository.updateSortOrder(4, 1, 2) }
        verify { memoRepository.updateSortOrder(1, 1, 3) }
    }

    @Test
    fun `본인 메모가 아닌 id가 섞이면 재정렬 실패`() {
        val memos = listOf(Memo(title = "m1", user = user).apply { id = 1 })
        every { memoRepository.search(1, null, null) } returns memos

        assertThrows<NoSuchElementException> {
            memoService.reorder(user, MemoOrderUpdateRequest(listOf(1L, 99L)))
        }
        verify(exactly = 0) { memoRepository.updateSortOrder(any(), any(), any()) }
    }
}
