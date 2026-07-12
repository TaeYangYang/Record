package com.myrecord.security

class InvalidRefreshTokenException(message: String = "유효하지 않은 리프레시 토큰") : RuntimeException(message)

class RefreshTokenReuseException(message: String = "리프레시 토큰 재사용이 감지되어 모든 세션을 종료함") : RuntimeException(message)
