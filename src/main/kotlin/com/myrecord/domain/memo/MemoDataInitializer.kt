package com.myrecord.domain.memo

import com.myrecord.domain.user.UserRepository
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

@Component
@Order(2)
@Profile("!prod")
class MemoDataInitializer(
    private val memoRepository: MemoRepository,
    private val userRepository: UserRepository
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        val user = userRepository.findByUsername("user") ?: return
        if (memoRepository.countByUserId(user.id) > 0) return

    }
}
