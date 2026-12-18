package com.myrecord.domain.project.dto

import com.myrecord.domain.project.Project
import java.time.LocalDateTime

data class ProjectResponse(
    val id: Long,
    val name: String,
    val color: String?,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
) {
    companion object {
        fun from(project: Project) = ProjectResponse(
            id = project.id,
            name = project.name,
            color = project.color,
            createdAt = project.createdAt,
            updatedAt = project.updatedAt
        )
    }
}
