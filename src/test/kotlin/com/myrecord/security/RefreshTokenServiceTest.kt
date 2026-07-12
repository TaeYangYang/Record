package com.myrecord.security

import com.myrecord.domain.user.User
import com.myrecord.domain.user.UserRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.StringRedisTemplate
import redis.embedded.RedisServer
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RefreshTokenServiceTest {

    companion object {
        private const val REDIS_PORT = 16399
        private lateinit var redisServer: RedisServer
        private lateinit var connectionFactory: LettuceConnectionFactory

        @JvmStatic
        @BeforeAll
        fun startRedis() {
            redisServer = RedisServer(REDIS_PORT)
            redisServer.start()
            connectionFactory = LettuceConnectionFactory("localhost", REDIS_PORT)
            connectionFactory.afterPropertiesSet()
            connectionFactory.start()
        }

        @JvmStatic
        @AfterAll
        fun stopRedis() {
            connectionFactory.destroy()
            redisServer.stop()
        }
    }

    private val userRepository: UserRepository = mockk()
    private lateinit var redisTemplate: StringRedisTemplate
    private lateinit var service: RefreshTokenService

    @BeforeEach
    fun setUp() {
        redisTemplate = StringRedisTemplate(connectionFactory)
        redisTemplate.afterPropertiesSet()
        connectionFactory.connection.use { it.flushDb() }
        service = RefreshTokenService(redisTemplate, userRepository, refreshTokenExpiration = 1_209_600_000L)
    }

    private fun stubUser(id: Long): User {
        val user = User(username = "user$id", password = "encoded")
        user.id = id
        every { userRepository.findById(id) } returns Optional.of(user)
        return user
    }

    @Test
    fun `토큰 발급`() {
        val user = stubUser(1L)
        val raw = service.issue(user)
        assertTrue(raw.isNotBlank())
    }

    @Test
    fun `유효한 리프레시 토큰으로 로테이션 성공`() {
        val user = stubUser(1L)
        val rawToken = service.issue(user)

        val (returnedUser, newRawToken) = service.rotate(rawToken)

        assertEquals(user.id, returnedUser.id)
        assertNotEquals(rawToken, newRawToken)
    }

    @Test
    fun `이미 회전된 토큰 재사용 시 나머지 활성 토큰도 모두 폐기`() {
        val user = stubUser(1L)
        val rawA = service.issue(user)
        val (_, rawB) = service.rotate(rawA)

        assertThrows<RefreshTokenReuseException> {
            service.rotate(rawA)
        }

        assertThrows<InvalidRefreshTokenException> {
            service.rotate(rawB)
        }
    }

    @Test
    fun `존재하지 않는 토큰이면 예외`() {
        assertThrows<InvalidRefreshTokenException> {
            service.rotate("unknown-token")
        }
    }

    @Test
    fun `로그아웃 후 재사용 불가`() {
        val user = stubUser(1L)
        val raw = service.issue(user)

        service.revoke(raw)

        assertThrows<InvalidRefreshTokenException> {
            service.rotate(raw)
        }
    }
}
