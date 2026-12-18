package com.myrecord.domain.project

import com.myrecord.common.response.ApiResponse
import com.myrecord.domain.project.dto.ProjectCreateRequest
import com.myrecord.domain.project.dto.ProjectResponse
import com.myrecord.domain.project.dto.ProjectUpdateRequest
import com.myrecord.domain.user.User
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/projects")
class ProjectController(private val projectService: ProjectService) {

    @GetMapping
    fun list(@AuthenticationPrincipal user: User): ResponseEntity<ApiResponse<List<ProjectResponse>>> =
        ResponseEntity.ok(ApiResponse.ok(projectService.getProjects(user)))

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody request: ProjectCreateRequest
    ): ResponseEntity<ApiResponse<ProjectResponse>> =
        ResponseEntity.ok(ApiResponse.ok(projectService.create(user, request), "프로젝트 생성됨"))

    @PatchMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectUpdateRequest
    ): ResponseEntity<ApiResponse<ProjectResponse>> =
        ResponseEntity.ok(ApiResponse.ok(projectService.update(user, id, request), "프로젝트 수정됨"))

    @DeleteMapping("/{id}")
    fun delete(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<Nothing>> {
        projectService.delete(user, id)
        return ResponseEntity.ok(ApiResponse.ok<Nothing>(message = "프로젝트 삭제됨"))
    }
}
