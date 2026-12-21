package com.wenotes.domain.ai

import com.wenotes.common.response.ApiResponse
import com.wenotes.domain.ai.dto.AiMemoDraftRequest
import com.wenotes.domain.ai.dto.AiMemoDraftResponse
import com.wenotes.domain.user.User
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/memos")
class AiMemoController(private val aiMemoService: AiMemoService) {

    @PostMapping("/ai-draft")
    fun draft(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody request: AiMemoDraftRequest
    ): ResponseEntity<ApiResponse<AiMemoDraftResponse>> =
        ResponseEntity.ok(ApiResponse.ok(aiMemoService.draft(user, request.text)))
}
