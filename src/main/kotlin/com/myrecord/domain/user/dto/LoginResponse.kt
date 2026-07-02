package com.myrecord.domain.user.dto

data class LoginResponse(
    val token: String,
    val username: String,
    val role: String
)
