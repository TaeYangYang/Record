package com.myrecord.domain.user

interface UserRepositoryCustom {
    fun findByUsernameQueryDsl(username: String): User?
    fun findByUsernameWithJpql(username: String): User?
}
