package com.wenotes.security

import com.wenotes.domain.user.User
import com.wenotes.domain.user.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Refresh Token Rotation(RTR): 매 refresh 호출마다 기존 토큰을 무효화(tombstone)하고 새 토큰을 발급한다.
 * 이미 회전된(tombstone) 토큰이 다시 제시되면 탈취로 간주해 해당 사용자의 나머지 활성 토큰도 모두 폐기한다.
 *
 * Redis 키 구조:
 *   refresh:token:{sha256(rawToken)} -> "{userId}:{revoked(0|1)}:{persistent(0|1)}"  (TTL = 남은 리프레시 토큰 수명)
 *     persistent: 로그인 상태 유지 여부. 회전해도 그대로 이어진다. (이전 형식 "{userId}:{revoked}"는 유지(1)로 해석)
 *   refresh:user:{userId}            -> 해당 사용자의 활성(미회전) 토큰 해시 Set
 */
@Service
class RefreshTokenService(
    private val redisTemplate: StringRedisTemplate,
    private val userRepository: UserRepository,
    @Value("\${security.jwt.refresh-token-expiration}") private val refreshTokenExpiration: Long
) {
    private val secureRandom = SecureRandom()

    fun issue(user: User, persistent: Boolean = true): String {
        val rawToken = generateRawToken()
        val hash = hash(rawToken)
        val ttl = Duration.ofMillis(refreshTokenExpiration)

        redisTemplate.opsForValue().set(tokenKey(hash), encode(user.id, revoked = false, persistent), ttl)
        redisTemplate.opsForSet().add(userSetKey(user.id), hash)
        redisTemplate.expire(userSetKey(user.id), ttl)

        return rawToken
    }

    fun rotate(rawToken: String): RotationResult {
        val hash = hash(rawToken)
        val key = tokenKey(hash)
        val stored = redisTemplate.opsForValue().get(key) ?: throw InvalidRefreshTokenException()
        val (userId, revoked, persistent) = decode(stored)

        if (revoked) {
            redisTemplate.delete(key)
            revokeAllForUser(userId)
            throw RefreshTokenReuseException()
        }

        val remainingTtl = redisTemplate.getExpire(key, TimeUnit.MILLISECONDS)
        if (remainingTtl == null || remainingTtl <= 0) {
            throw InvalidRefreshTokenException("만료된 리프레시 토큰")
        }

        val user = userRepository.findById(userId).orElseThrow { InvalidRefreshTokenException() }

        // 기존 TTL을 유지한 채 tombstone 처리 - 재사용 시 "만료돼서 없음"이 아니라 "이미 회전됨"으로 탐지되어야 함
        redisTemplate.opsForValue().set(key, encode(userId, revoked = true, persistent), Duration.ofMillis(remainingTtl))
        redisTemplate.opsForSet().remove(userSetKey(userId), hash)

        return RotationResult(user, issue(user, persistent), persistent)
    }

    /** 현재 리프레시 토큰의 로그인 상태 유지 여부(토큰이 없거나 알 수 없으면 유지로 본다) */
    fun isPersistent(rawToken: String): Boolean {
        val stored = redisTemplate.opsForValue().get(tokenKey(hash(rawToken))) ?: return true
        return decode(stored).persistent
    }

    fun revoke(rawToken: String) {
        val hash = hash(rawToken)
        val stored = redisTemplate.opsForValue().get(tokenKey(hash)) ?: return
        val userId = decode(stored).userId
        redisTemplate.delete(tokenKey(hash))
        redisTemplate.opsForSet().remove(userSetKey(userId), hash)
    }

    /** 해당 사용자의 활성 리프레시 토큰을 모두 폐기한다(비밀번호 변경 등으로 다른 기기의 로그인을 끊을 때 사용). */
    fun revokeAllForUser(userId: Long) {
        val activeHashes = redisTemplate.opsForSet().members(userSetKey(userId)) ?: emptySet()
        if (activeHashes.isNotEmpty()) {
            redisTemplate.delete(activeHashes.map { tokenKey(it) })
        }
        redisTemplate.delete(userSetKey(userId))
    }

    private fun tokenKey(hash: String) = "refresh:token:$hash"
    private fun userSetKey(userId: Long) = "refresh:user:$userId"

    private fun encode(userId: Long, revoked: Boolean, persistent: Boolean) =
        "$userId:${if (revoked) 1 else 0}:${if (persistent) 1 else 0}"

    private fun decode(value: String): StoredToken {
        val parts = value.split(":")
        return StoredToken(
            userId = parts[0].toLong(),
            revoked = parts.getOrNull(1) == "1",
            persistent = parts.getOrNull(2) != "0"
        )
    }

    private data class StoredToken(val userId: Long, val revoked: Boolean, val persistent: Boolean)

    private fun generateRawToken(): String {
        val bytes = ByteArray(64)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun hash(rawToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray(Charsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}

data class RotationResult(val user: User, val refreshToken: String, val persistent: Boolean)
