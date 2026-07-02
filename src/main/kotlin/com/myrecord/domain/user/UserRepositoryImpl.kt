package com.myrecord.domain.user

import com.myrecord.domain.user.QUser.user
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager

class UserRepositoryImpl(
    private val queryFactory: JPAQueryFactory,
    private val em: EntityManager
) : UserRepositoryCustom {

    override fun findByUsernameQueryDsl(username: String): User? {
        return queryFactory
            .selectFrom(user)
            .where(user.username.eq(username))
            .fetchOne()
    }

    override fun findByUsernameWithJpql(username: String): User? {
        return em.createQuery(
            "SELECT u FROM User u WHERE u.username = :username",
            User::class.java
        ).setParameter("username", username)
            .resultList
            .firstOrNull()
    }
}
