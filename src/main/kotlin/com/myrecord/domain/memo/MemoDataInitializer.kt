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

        memoRepository.saveAll(
            listOf(
                Memo(
                    title = "RECORD 프로젝트 세팅",
                    content = "Spring Boot + Vue 초기 구조 구성 완료",
                    status = MemoStatus.DONE,
                    user = user
                ),
                Memo(
                    title = "메모 진행상태 관리 기능 개발",
                    content = "TODO / 진행 중 / 완료 상태로 메모를 관리한다.",
                    status = MemoStatus.IN_PROGRESS,
                    user = user
                ),
                Memo(
                    title = "배포 파이프라인 정리",
                    content = "Dockerfile, compose, nginx 설정 점검하기",
                    status = MemoStatus.TODO,
                    user = user
                )
            )
        )
    }
}
