package com.myrecord.domain.memo

import com.myrecord.domain.memo.QMemo.memo
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.impl.JPAQueryFactory

class MemoRepositoryImpl(
    private val queryFactory: JPAQueryFactory
) : MemoRepositoryCustom {

    override fun search(userId: Long, status: MemoStatus?, keyword: String?): List<Memo> {
        return queryFactory
            .selectFrom(memo)
            .where(
                memo.user.id.eq(userId),
                statusEq(status),
                keywordContains(keyword)
            )
            .orderBy(memo.updatedAt.desc())
            .fetch()
    }

    private fun statusEq(status: MemoStatus?): BooleanExpression? =
        status?.let { memo.status.eq(it) }

    private fun keywordContains(keyword: String?): BooleanExpression? =
        keyword?.takeIf { it.isNotBlank() }?.let {
            memo.title.containsIgnoreCase(it).or(memo.content.containsIgnoreCase(it))
        }
}
