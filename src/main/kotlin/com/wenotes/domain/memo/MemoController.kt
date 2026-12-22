package com.wenotes.domain.memo

import com.wenotes.common.response.ApiResponse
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
import com.wenotes.domain.user.User
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/memos")
class MemoController(private val memoService: MemoService) {

    @GetMapping
    fun list(
        @AuthenticationPrincipal user: User,
        @RequestParam(required = false) status: MemoStatus?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false) projectId: Long?,
        @RequestParam(required = false) unassigned: Boolean?
    ): ResponseEntity<ApiResponse<List<MemoResponse>>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.getMemos(user, status, keyword, projectId, unassigned)))

    @GetMapping("/summary")
    fun summary(@AuthenticationPrincipal user: User): ResponseEntity<ApiResponse<MemoSummaryResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.getSummary(user)))

    @GetMapping("/{id}")
    fun detail(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<MemoResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.getMemo(user, id)))

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody request: MemoCreateRequest
    ): ResponseEntity<ApiResponse<MemoResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.create(user, request), "메모 생성됨"))

    @PutMapping("/order")
    fun reorder(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody request: MemoOrderUpdateRequest
    ): ResponseEntity<ApiResponse<Nothing>> {
        memoService.reorder(user, request)
        return ResponseEntity.ok(ApiResponse.ok<Nothing>(message = "순서 변경됨"))
    }

    @PutMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: MemoUpdateRequest
    ): ResponseEntity<ApiResponse<MemoResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.update(user, id, request), "메모 수정됨"))

    @PatchMapping("/{id}/status")
    fun changeStatus(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: MemoStatusUpdateRequest
    ): ResponseEntity<ApiResponse<MemoResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.changeStatus(user, id, request), "상태 변경됨"))

    @DeleteMapping("/{id}")
    fun delete(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<Nothing>> {
        memoService.delete(user, id)
        return ResponseEntity.ok(ApiResponse.ok<Nothing>(message = "메모 삭제됨"))
    }

    @GetMapping("/{id}/progresses")
    fun progresses(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<List<MemoProgressResponse>>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.getProgresses(user, id)))

    @PostMapping("/{id}/progresses")
    fun addProgress(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: MemoProgressCreateRequest
    ): ResponseEntity<ApiResponse<MemoProgressResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.addProgress(user, id, request), "진행 기록 추가됨"))

    @PutMapping("/{id}/progresses/{progressId}")
    fun updateProgress(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @PathVariable progressId: Long,
        @Valid @RequestBody request: MemoProgressUpdateRequest
    ): ResponseEntity<ApiResponse<MemoProgressResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.updateProgress(user, id, progressId, request), "진행 기록 수정됨"))

    @DeleteMapping("/{id}/progresses/{progressId}")
    fun deleteProgress(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @PathVariable progressId: Long
    ): ResponseEntity<ApiResponse<Nothing>> {
        memoService.deleteProgress(user, id, progressId)
        return ResponseEntity.ok(ApiResponse.ok<Nothing>(message = "진행 기록 삭제됨"))
    }

    @PatchMapping("/{id}/size")
    fun changeSize(
        @AuthenticationPrincipal user: User,
        @PathVariable id: Long,
        @Valid @RequestBody request: MemoSizeUpdateRequest
    ): ResponseEntity<ApiResponse<MemoResponse>> =
        ResponseEntity.ok(ApiResponse.ok(memoService.changeSize(user, id, request)))
}
