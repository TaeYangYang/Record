package com.myrecord.domain.project

import com.myrecord.common.BaseEntity
import com.myrecord.domain.user.User
import jakarta.persistence.*

@Entity
@Table(
    name = "projects",
    uniqueConstraints = [UniqueConstraint(name = "uk_projects_user_name", columnNames = ["user_id", "name"])]
)
class Project(
    @Column(nullable = false, length = 50)
    var name: String,

    @Column(length = 20)
    var color: String? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User
) : BaseEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0

    fun update(name: String, color: String?) {
        this.name = name
        this.color = color
    }
}
