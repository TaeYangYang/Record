package com.myrecord.domain.project

import com.myrecord.domain.memo.MemoRepository
import com.myrecord.domain.project.dto.ProjectCreateRequest
import com.myrecord.domain.project.dto.ProjectResponse
import com.myrecord.domain.project.dto.ProjectUpdateRequest
import com.myrecord.domain.user.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class ProjectService(
    private val projectRepository: ProjectRepository,
    private val memoRepository: MemoRepository
) {
    fun getProjects(user: User): List<ProjectResponse> =
        projectRepository.findByUserIdOrderByIdAsc(user.id).map(ProjectResponse::from)

    @Transactional
    fun create(user: User, request: ProjectCreateRequest): ProjectResponse {
        val name = normalizeName(request.name)
        val color = normalizeColor(request.color)
        if (projectRepository.existsByUserIdAndNameIgnoreCase(user.id, name)) {
            throw IllegalArgumentException("이미 같은 이름의 프로젝트가 있음")
        }
        val project = projectRepository.save(Project(name = name, color = color, user = user))
        return ProjectResponse.from(project)
    }

    @Transactional
    fun update(user: User, id: Long, request: ProjectUpdateRequest): ProjectResponse {
        val project = findOwnedProject(user, id)
        val name = normalizeName(request.name)
        val color = normalizeColor(request.color)
        if (projectRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(user.id, name, id)) {
            throw IllegalArgumentException("이미 같은 이름의 프로젝트가 있음")
        }
        project.update(name, color)
        return ProjectResponse.from(project)
    }

    @Transactional
    fun delete(user: User, id: Long) {
        val project = findOwnedProject(user, id)
        // 프로젝트를 삭제해도 메모는 남겨야 하므로, 참조하는 메모를 먼저 미분류(project = null)로 돌린다.
        memoRepository.clearProjectByProjectId(id)
        projectRepository.delete(project)
    }

    private fun findOwnedProject(user: User, id: Long): Project =
        projectRepository.findByIdAndUserId(id, user.id)
            ?: throw NoSuchElementException("프로젝트를 찾을 수 없음")

    private fun normalizeName(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty()) { "프로젝트 이름을 입력해주세요" }
        require(name.length <= MAX_NAME_LENGTH) { "프로젝트 이름은 ${MAX_NAME_LENGTH}자 이하여야 함" }
        return name
    }

    private fun normalizeColor(raw: String?): String? {
        val color = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        require(HEX_COLOR_REGEX.matches(color)) { "색상은 #RRGGBB 형식이어야 함" }
        return color.lowercase()
    }

    companion object {
        private const val MAX_NAME_LENGTH = 50
        private val HEX_COLOR_REGEX = Regex("^#[0-9a-fA-F]{6}$")
    }
}
