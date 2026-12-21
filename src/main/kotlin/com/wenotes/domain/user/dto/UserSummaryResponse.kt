package com.wenotes.domain.user.dto

import com.wenotes.domain.user.User
import java.time.LocalDateTime

data class UserSummaryResponse(
    val id: Long,
    val username: String,
    val email: String?,
    val role: String,
    val createdAt: LocalDateTime
) {
    companion object {
        fun from(user: User) = UserSummaryResponse(
            id = user.id,
            username = user.username,
            email = user.email,
            role = user.role.name,
            createdAt = user.createdAt
        )
    }
}
