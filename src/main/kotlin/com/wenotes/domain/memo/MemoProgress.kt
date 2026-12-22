package com.wenotes.domain.memo

import com.wenotes.common.BaseEntity
import jakarta.persistence.*

@Entity
@Table(name = "memo_progresses")
class MemoProgress(
    @Column(nullable = false, columnDefinition = "TEXT")
    var content: String,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "memo_id", nullable = false)
    val memo: Memo
) : BaseEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0

    fun updateContent(content: String) {
        this.content = content
    }
}
