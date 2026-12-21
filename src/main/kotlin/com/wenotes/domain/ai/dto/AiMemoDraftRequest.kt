package com.wenotes.domain.ai.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AiMemoDraftRequest(
    @field:NotBlank @field:Size(max = 4000) val text: String
)
