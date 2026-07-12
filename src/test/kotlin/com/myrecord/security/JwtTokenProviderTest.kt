package com.myrecord.security

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JwtTokenProviderTest {

    private val provider = JwtTokenProvider(
        secret = "test-secret-key-must-be-at-least-256-bits-long-for-hs256-algorithm-xx",
        accessTokenExpiration = 3600000L
    )

    @Test
    fun `토큰 생성 후 사용자명 추출`() {
        val token = provider.generateToken("testuser")
        assertEquals("testuser", provider.getUsernameFromToken(token))
    }

    @Test
    fun `유효한 토큰 검증 성공`() {
        val token = provider.generateToken("testuser")
        assertTrue(provider.validateToken(token))
    }

    @Test
    fun `잘못된 토큰 검증 실패`() {
        assertFalse(provider.validateToken("invalid.token.string"))
    }

    @Test
    fun `빈 문자열 토큰 검증 실패`() {
        assertFalse(provider.validateToken(""))
    }
}
