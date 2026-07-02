package com.myrecord

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

@SpringBootApplication
@EnableJpaAuditing
class RecordApplication

fun main(args: Array<String>) {
    runApplication<RecordApplication>(*args)
}
