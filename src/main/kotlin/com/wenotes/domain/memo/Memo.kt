package com.wenotes.domain.memo

import com.wenotes.common.BaseEntity
import com.wenotes.domain.project.Project
import com.wenotes.domain.user.User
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
    val user: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    var project: Project? = null,

    // 사용자가 직접 정한 표시 순서(작을수록 앞). 한 번도 순서를 바꾸지 않은 메모는 null이며 수정일 역순으로 뒤에 놓인다.
    @Column
    var sortOrder: Long? = null,

    // 포스트잇 보기에서의 크기. 기존 메모는 null이며 보통(MEDIUM)으로 취급한다.
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    var size: MemoSize? = null
) : BaseEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0

    fun update(
        title: String,
        content: String?,
        status: MemoStatus,
        startDate: LocalDate?,
        endDate: LocalDate?,
        project: Project?
    ) {
        this.title = title
        this.content = content
        this.status = status
        this.startDate = startDate
        this.endDate = endDate
        this.project = project
    }

    fun changeStatus(status: MemoStatus) {
        this.status = status
    }
}

enum class MemoSize { SMALL, MEDIUM, LARGE }

enum class MemoStatus(val label: String) {
    TODO("할 일"),
    IN_PROGRESS("진행 중"),
    DONE("완료")
}
