package com.myrecord.domain.project

import com.myrecord.domain.memo.MemoRepository
import com.myrecord.domain.project.dto.ProjectCreateRequest
import com.myrecord.domain.project.dto.ProjectUpdateRequest
import com.myrecord.domain.user.User
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProjectServiceTest {

    private val projectRepository: ProjectRepository = mockk()
    private val memoRepository: MemoRepository = mockk()
    private val projectService = ProjectService(projectRepository, memoRepository)

    private val user = User(username = "user", password = "encoded").apply { id = 1 }

    @Test
    fun `프로젝트 생성 성공`() {
        every { projectRepository.existsByUserIdAndNameIgnoreCase(1, "업무") } returns false
        val saved = slot<Project>()
        every { projectRepository.save(capture(saved)) } answers { saved.captured.apply { id = 7 } }

        val result = projectService.create(user, ProjectCreateRequest(name = " 업무 ", color = "#3B82F6"))

        assertEquals(7, result.id)
        assertEquals("업무", result.name)
        assertEquals("#3b82f6", result.color)
        assertEquals(user, saved.captured.user)
    }

    @Test
    fun `색상 없이 프로젝트 생성 가능`() {
        every { projectRepository.existsByUserIdAndNameIgnoreCase(1, "개인") } returns false
        val saved = slot<Project>()
        every { projectRepository.save(capture(saved)) } answers { saved.captured.apply { id = 8 } }

        val result = projectService.create(user, ProjectCreateRequest(name = "개인", color = "  "))

        assertNull(result.color)
        assertNull(saved.captured.color)
    }

    @Test
    fun `중복된 이름의 프로젝트 생성 실패`() {
        every { projectRepository.existsByUserIdAndNameIgnoreCase(1, "업무") } returns true

        assertThrows<IllegalArgumentException> {
            projectService.create(user, ProjectCreateRequest(name = "업무"))
        }
        verify(exactly = 0) { projectRepository.save(any()) }
    }

    @Test
    fun `공백 이름으로 프로젝트 생성 실패`() {
        assertThrows<IllegalArgumentException> {
            projectService.create(user, ProjectCreateRequest(name = "   "))
        }
    }

    @Test
    fun `잘못된 색상 형식으로 프로젝트 생성 실패`() {
        assertThrows<IllegalArgumentException> {
            projectService.create(user, ProjectCreateRequest(name = "업무", color = "blue"))
        }
    }

    @Test
    fun `프로젝트 수정 성공`() {
        val project = Project(name = "업무", color = "#3b82f6", user = user).apply { id = 7 }
        every { projectRepository.findByIdAndUserId(7, 1) } returns project
        every { projectRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(1, "개인", 7) } returns false

        val result = projectService.update(user, 7, ProjectUpdateRequest(name = "개인", color = "#22c55e"))

        assertEquals("개인", result.name)
        assertEquals("#22c55e", result.color)
        assertEquals("개인", project.name)
    }

    @Test
    fun `다른 사용자의 프로젝트 수정 시 예외`() {
        every { projectRepository.findByIdAndUserId(7, 1) } returns null

        assertThrows<NoSuchElementException> {
            projectService.update(user, 7, ProjectUpdateRequest(name = "개인"))
        }
    }

    @Test
    fun `다른 프로젝트와 겹치는 이름으로 수정 실패`() {
        val project = Project(name = "업무", color = null, user = user).apply { id = 7 }
        every { projectRepository.findByIdAndUserId(7, 1) } returns project
        every { projectRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(1, "개인", 7) } returns true

        assertThrows<IllegalArgumentException> {
            projectService.update(user, 7, ProjectUpdateRequest(name = "개인"))
        }
        assertEquals("업무", project.name)
    }

    @Test
    fun `프로젝트 삭제 시 메모를 미분류로 돌린 뒤 프로젝트 삭제`() {
        val project = Project(name = "업무", color = null, user = user).apply { id = 7 }
        every { projectRepository.findByIdAndUserId(7, 1) } returns project
        every { memoRepository.clearProjectByProjectId(7) } returns Unit
        every { projectRepository.delete(project) } returns Unit

        projectService.delete(user, 7)

        verify(exactly = 1) { memoRepository.clearProjectByProjectId(7) }
        verify(exactly = 1) { projectRepository.delete(project) }
    }

    @Test
    fun `존재하지 않는 프로젝트 삭제 시 예외`() {
        every { projectRepository.findByIdAndUserId(99, 1) } returns null

        assertThrows<NoSuchElementException> {
            projectService.delete(user, 99)
        }
        verify(exactly = 0) { memoRepository.clearProjectByProjectId(any()) }
    }
}
