package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.jpa.pageOf
import com.ogonggo.core.jpa.paged
import com.ogonggo.core.saleslead.domain.QSalesLead.salesLead
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

internal interface SalesLeadJpaRepository : JpaRepository<SalesLead, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): SalesLead?

    fun findAllByDeletedAtIsNullOrderByIdDesc(): List<SalesLead>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select salesLead from SalesLead salesLead " +
            "where salesLead.id = :salesLeadId and salesLead.deletedAt is null",
    )
    fun findByIdForUpdate(@Param("salesLeadId") salesLeadId: Long): SalesLead?

    /** 삭제는 멱등해야 하므로 이미 삭제된 리드도 찾는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesLead from SalesLead salesLead where salesLead.id = :salesLeadId")
    fun findIncludingDeletedByIdForUpdate(@Param("salesLeadId") salesLeadId: Long): SalesLead?
}

@Repository
internal class SalesLeadQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /** 삭제되지 않은 리드를 등록 역순으로 준다. [salesLeadIds]가 있으면 그 리드 안에서만 찾는다. */
    fun findManagementPage(
        condition: SalesLeadManagementSearchCondition,
        pageable: Pageable,
        salesLeadIds: Collection<Long>? = null,
    ): Page<SalesLead> {
        val predicates = arrayOf(
            salesLead.deletedAt.isNull,
            salesLeadIds?.let(salesLead.id::`in`),
            condition.stageOptionId?.let(salesLead.stageOptionId::eq),
            condition.keyword?.trim()?.takeIf { it.isNotEmpty() }?.let { keyword ->
                salesLead.companyName.containsIgnoreCase(keyword)
                    .or(salesLead.name.containsIgnoreCase(keyword))
                    .or(salesLead.contact.containsIgnoreCase(keyword))
            },
        )

        val content = queryFactory.selectFrom(salesLead)
            .where(*predicates)
            .orderBy(salesLead.id.desc())
            .paged(pageable)
            .fetch()

        val countQuery = queryFactory.select(salesLead.count())
            .from(salesLead)
            .where(*predicates)

        return pageOf(content, pageable, countQuery)
    }

    /** 단계 옵션별 삭제되지 않은 리드 수. 리드가 없는 단계는 빠진다. */
    fun countByStage(): Map<Long, Long> =
        queryFactory.select(salesLead.stageOptionId, salesLead.count())
            .from(salesLead)
            .where(salesLead.deletedAt.isNull)
            .groupBy(salesLead.stageOptionId)
            .fetch()
            .associate { row -> checkNotNull(row.get(salesLead.stageOptionId)) to (row.get(salesLead.count()) ?: 0L) }

    /** 넘긴 연락처(소문자) 중 삭제되지 않은 리드가 이미 가진 것을 소문자로 준다. */
    fun findExistingContacts(lowercaseContacts: Collection<String>): Set<String> {
        if (lowercaseContacts.isEmpty()) return emptySet()
        return lowercaseContacts.chunked(CONTACT_CHUNK_SIZE).flatMap { chunk ->
            queryFactory.select(salesLead.contact.lower())
                .from(salesLead)
                .where(salesLead.deletedAt.isNull, salesLead.contact.lower().`in`(chunk))
                .fetch()
                .filterNotNull()
        }.toSet()
    }

    private companion object {
        const val CONTACT_CHUNK_SIZE = 500
    }
}
