package com.wenotes.domain.user

import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long>, UserRepositoryCustom {
    fun findByUsername(username: String): User?
    fun existsByUsername(username: String): Boolean
}
