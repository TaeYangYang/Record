package com.wenotes.domain.user

import com.wenotes.domain.user.dto.UserSummaryResponse
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class UserAdminService(
    private val userRepository: UserRepository
) {
    fun getUsers(): List<UserSummaryResponse> =
        userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).map { UserSummaryResponse.from(it) }

    /** 본인 권한은 바꿀 수 없게 막아, 관리자가 스스로 권한을 내려 관리자가 0명이 되는 상황을 방지한다. */
    @Transactional
    fun changeRole(actor: User, targetId: Long, role: UserRole): UserSummaryResponse {
        if (actor.id == targetId) {
            throw IllegalArgumentException("본인 권한은 변경할 수 없음")
        }
        val target = userRepository.findById(targetId)
            .orElseThrow { NoSuchElementException("사용자를 찾을 수 없음") }
        target.changeRole(role)
        return UserSummaryResponse.from(userRepository.save(target))
    }
}
