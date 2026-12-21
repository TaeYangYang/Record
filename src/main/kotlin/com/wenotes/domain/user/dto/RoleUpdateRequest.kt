package com.wenotes.domain.user.dto

import com.wenotes.domain.user.UserRole
import jakarta.validation.constraints.NotNull

data class RoleUpdateRequest(
    @field:NotNull val role: UserRole?
)
