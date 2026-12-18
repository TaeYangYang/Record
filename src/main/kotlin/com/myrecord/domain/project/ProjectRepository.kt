package com.myrecord.domain.project

import org.springframework.data.jpa.repository.JpaRepository

interface ProjectRepository : JpaRepository<Project, Long> {
    fun findByUserIdOrderByIdAsc(userId: Long): List<Project>
    fun findByIdAndUserId(id: Long, userId: Long): Project?
    fun existsByUserIdAndNameIgnoreCase(userId: Long, name: String): Boolean
    fun existsByUserIdAndNameIgnoreCaseAndIdNot(userId: Long, name: String, id: Long): Boolean
}
