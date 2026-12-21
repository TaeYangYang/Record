package com.wenotes.domain.user

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.core.annotation.Order
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
@Order(1)
@Profile("!prod")
class DataInitializer(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        if (!userRepository.existsByUsername("admin")) {
            userRepository.save(User(
                username = "admin",
                password = passwordEncoder.encode("admin123")!!,
                email = "admin@wenotes.com",
                role = UserRole.ADMIN
            ))
        }
        if (!userRepository.existsByUsername("user")) {
            userRepository.save(User(
                username = "user",
                password = passwordEncoder.encode("user123")!!,
                email = "user@wenotes.com"
            ))
        }
    }
}
