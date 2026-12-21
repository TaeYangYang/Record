package com.wenotes.domain.user

import com.wenotes.common.response.ApiResponse
import com.wenotes.domain.user.dto.RoleUpdateRequest
import com.wenotes.domain.user.dto.UserSummaryResponse
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

// 관리자 전용 사용자 관리 API (SecurityConfig에서 /api/admin 하위는 ROLE_ADMIN만 허용)
@RestController
@RequestMapping("/api/admin/users")
class UserAdminController(private val userAdminService: UserAdminService) {

    @GetMapping
    fun list(): ResponseEntity<ApiResponse<List<UserSummaryResponse>>> =
        ResponseEntity.ok(ApiResponse.ok(userAdminService.getUsers()))

    @PatchMapping("/{id}/role")
    fun changeRole(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: RoleUpdateRequest
    ): ResponseEntity<ApiResponse<UserSummaryResponse>> =
        ResponseEntity.ok(ApiResponse.ok(userAdminService.changeRole(user, id, request.role!!)))
}
