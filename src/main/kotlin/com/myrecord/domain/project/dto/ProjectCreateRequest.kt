package com.myrecord.domain.project.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ProjectCreateRequest(
    @field:NotBlank @field:Size(max = 50) val name: String,
    val color: String? = null
)
