package com.wenotes.domain.user

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * app.admin-usernames 에 지정된 계정을 기동 시 관리자(ADMIN)로 승격한다(모든 프로필에서 동작).
 * 가입되지 않은 아이디는 건너뛴다. 회원가입 시점에 자동 부여하지 않는 이유는,
 * 아직 가입되지 않은 아이디를 다른 사람이 먼저 가입해 관리자 권한을 얻는 것을 막기 위해서다.
 */
@Component
@Order(10)
class AdminAccountInitializer(
    private val userRepository: UserRepository,
    @Value("\${app.admin-usernames:}") private val adminUsernames: String
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        adminUsernames.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { username ->
                val user = userRepository.findByUsername(username)
                if (user == null) {
                    log.info("관리자 지정 계정이 아직 가입되지 않음: {}", username)
                } else if (user.role != UserRole.ADMIN) {
                    user.changeRole(UserRole.ADMIN)
                    userRepository.save(user)
                    log.info("관리자 권한 부여: {}", username)
                }
            }
    }
}
