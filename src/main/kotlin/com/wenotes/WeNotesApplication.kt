package com.wenotes

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing
import java.util.TimeZone

@SpringBootApplication
@EnableJpaAuditing
class WeNotesApplication

fun main(args: Array<String>) {
    // 서버(컨테이너) 기본 시간대가 UTC라 LocalDateTime.now()로 저장되는 작성일/수정일이 한국 시간보다 9시간 늦게 기록되던 문제 수정
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
    runApplication<WeNotesApplication>(*args)
}
