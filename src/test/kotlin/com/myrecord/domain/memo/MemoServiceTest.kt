package com.myrecord.domain.memo

import com.myrecord.domain.memo.dto.MemoCreateRequest
import com.myrecord.domain.memo.dto.MemoProgressCreateRequest
import com.myrecord.domain.memo.dto.MemoStatusUpdateRequest
import com.myrecord.domain.user.User
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

class MemoServiceTest {

    private val memoRepository: MemoRepository = mockk()
    private val memoProgressRepository: MemoProgressRepository = mockk()
    private val memoService = MemoService(memoRepository, memoProgressRepository)

    private val user = User(username = "user", password = "encoded").apply { id = 1 }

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
        verify(exactly = 1) { memoRepository.save(any()) }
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
}
