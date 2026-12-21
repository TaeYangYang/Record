package com.wenotes.domain.memo

import com.wenotes.domain.memo.QMemo.memo
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.impl.JPAQueryFactory

class MemoRepositoryImpl(
    private val queryFactory: JPAQueryFactory
) : MemoRepositoryCustom {

    override fun search(
        userId: Long,
        status: MemoStatus?,
        keyword: String?,
        projectId: Long?,
        unassigned: Boolean?
    ): List<Memo> {
        return queryFactory
            .selectFrom(memo)
            .leftJoin(memo.project).fetchJoin()
            .where(
                memo.user.id.eq(userId),
                statusEq(status),
                keywordContains(keyword),
                projectFilter(projectId, unassigned)
            )
            .orderBy(memo.sortOrder.asc().nullsLast(), memo.updatedAt.desc(), memo.id.desc())
            .fetch()
    }

    private fun statusEq(status: MemoStatus?): BooleanExpression? =
        status?.let { memo.status.eq(it) }

    private fun keywordContains(keyword: String?): BooleanExpression? =
        keyword?.takeIf { it.isNotBlank() }?.let {
            memo.title.containsIgnoreCase(it).or(memo.content.containsIgnoreCase(it))
        }

    // unassigned=true 가 최우선(미분류만), 그 다음 projectId 지정 시 해당 프로젝트만, 둘 다 없으면 전체
    private fun projectFilter(projectId: Long?, unassigned: Boolean?): BooleanExpression? = when {
        unassigned == true -> memo.project.isNull
        projectId != null -> memo.project.id.eq(projectId)
        else -> null
    }
}
