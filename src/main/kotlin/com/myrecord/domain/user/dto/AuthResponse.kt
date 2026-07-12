package com.myrecord.domain.user.dto

data class AuthResponse(
    val accessToken: String,
    val username: String,
    val role: String
)
