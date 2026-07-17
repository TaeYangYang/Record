package com.myrecord.domain.memo

import com.myrecord.common.BaseEntity
import com.myrecord.domain.user.User
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "memos")
class Memo(
    @Column(nullable = false, length = 200)
    var title: String,

    @Column(columnDefinition = "TEXT")
    var content: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: MemoStatus = MemoStatus.TODO,

    @Column
    var startDate: LocalDate? = null,

    @Column
    var endDate: LocalDate? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User
) : BaseEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0

    fun update(title: String, content: String?, status: MemoStatus, startDate: LocalDate?, endDate: LocalDate?) {
        this.title = title
        this.content = content
        this.status = status
        this.startDate = startDate
        this.endDate = endDate
    }

    fun changeStatus(status: MemoStatus) {
        this.status = status
    }
}

enum class MemoStatus(val label: String) {
    TODO("할 일"),
    IN_PROGRESS("진행 중"),
    DONE("완료")
}
