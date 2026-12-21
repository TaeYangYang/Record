package com.wenotes.domain.user

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.Optional
import kotlin.test.assertEquals

class UserAdminServiceTest {

    private val userRepository: UserRepository = mockk()
    private val userAdminService = UserAdminService(userRepository)

    private val admin = User(username = "admin", password = "encoded", role = UserRole.ADMIN).apply { id = 1 }

    @Test
    fun `다른 사용자의 권한을 변경`() {
        val target = User(username = "user", password = "encoded").apply { id = 2 }
        every { userRepository.findById(2) } returns Optional.of(target)
        every { userRepository.save(target) } returns target

        val result = userAdminService.changeRole(admin, 2, UserRole.ADMIN)

        assertEquals("ADMIN", result.role)
        assertEquals(UserRole.ADMIN, target.role)
    }

    @Test
    fun `본인 권한은 변경할 수 없음`() {
        assertThrows<IllegalArgumentException> {
            userAdminService.changeRole(admin, 1, UserRole.USER)
        }
    }

    @Test
    fun `존재하지 않는 사용자 권한 변경 시 예외`() {
        every { userRepository.findById(99) } returns Optional.empty()

        assertThrows<NoSuchElementException> {
            userAdminService.changeRole(admin, 99, UserRole.ADMIN)
        }
    }
}
