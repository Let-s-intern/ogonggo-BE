package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.jpa.pageOf
import com.ogonggo.core.jpa.paged
import com.ogonggo.core.saleslead.domain.QSalesLead.salesLead
import com.ogonggo.core.saleslead.domain.QSalesLeadActivity.salesLeadActivity
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadActivity
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import java.time.LocalDate
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

internal interface SalesLeadJpaRepository : JpaRepository<SalesLead, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): SalesLead?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesLead from SalesLead salesLead where salesLead.id = :salesLeadId and salesLead.deletedAt is null")
    fun findByIdForUpdate(@Param("salesLeadId") salesLeadId: Long): SalesLead?

    /** 삭제는 멱등해야 하므로 이미 삭제된 리드도 찾는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesLead from SalesLead salesLead where salesLead.id = :salesLeadId")
    fun findIncludingDeletedByIdForUpdate(@Param("salesLeadId") salesLeadId: Long): SalesLead?
}

internal interface SalesLeadActivityJpaRepository : JpaRepository<SalesLeadActivity, Long> {
    fun findAllBySalesLeadIdAndDeletedAtIsNullOrderByContactedDateDescIdDesc(salesLeadId: Long): List<SalesLeadActivity>

    /** 삭제는 멱등해야 하므로 이미 삭제된 기록도 찾는다. */
    fun findByIdAndSalesLeadId(id: Long, salesLeadId: Long): SalesLeadActivity?

    fun findByIdAndSalesLeadIdAndDeletedAtIsNull(id: Long, salesLeadId: Long): SalesLeadActivity?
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
            condition.stage?.let(salesLead.stage::eq),
            condition.keyword?.trim()?.takeIf { it.isNotEmpty() }?.let { keyword ->
                salesLead.companyName.containsIgnoreCase(keyword)
                    .or(salesLead.name.containsIgnoreCase(keyword))
                    .or(salesLead.contact.containsIgnoreCase(keyword))
                    .or(salesLead.email.containsIgnoreCase(keyword))
                    .or(salesLead.phone.containsIgnoreCase(keyword))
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

    /** 리드마다 삭제되지 않은 컨택 기록의 가장 늦은 날. 기록이 없는 리드는 빠진다. */
    fun findLastContactedDates(salesLeadIds: Collection<Long>): Map<Long, LocalDate> {
        if (salesLeadIds.isEmpty()) return emptyMap()
        val lastDate = salesLeadActivity.contactedDate.max()
        return queryFactory.select(salesLeadActivity.salesLeadId, lastDate)
            .from(salesLeadActivity)
            .where(salesLeadActivity.salesLeadId.`in`(salesLeadIds), salesLeadActivity.deletedAt.isNull)
            .groupBy(salesLeadActivity.salesLeadId)
            .fetch()
            .associate { row -> checkNotNull(row.get(salesLeadActivity.salesLeadId)) to checkNotNull(row.get(lastDate)) }
    }

    /** 단계별 삭제되지 않은 리드 수. 리드가 없는 단계는 빠진다. */
    fun countByStage(): Map<SalesLeadStage, Long> =
        queryFactory.select(salesLead.stage, salesLead.count())
            .from(salesLead)
            .where(salesLead.deletedAt.isNull)
            .groupBy(salesLead.stage)
            .fetch()
            .associate { row -> checkNotNull(row.get(salesLead.stage)) to (row.get(salesLead.count()) ?: 0L) }

    /** 넘긴 값(소문자) 중 삭제되지 않은 리드가 연락처나 이메일로 이미 가진 것을 소문자로 준다. */
    fun findExistingContacts(lowercaseContacts: Collection<String>): Set<String> {
        if (lowercaseContacts.isEmpty()) return emptySet()
        return lowercaseContacts.chunked(CONTACT_CHUNK_SIZE).flatMap { chunk ->
            val wanted = chunk.toSet()
            queryFactory.select(salesLead.contact.lower(), salesLead.email.lower())
                .from(salesLead)
                .where(
                    salesLead.deletedAt.isNull,
                    salesLead.contact.lower().`in`(chunk).or(salesLead.email.lower().`in`(chunk)),
                )
                .fetch()
                .flatMap { row -> listOf(row.get(0, String::class.java), row.get(1, String::class.java)) }
                .filterNotNull()
                .filter { it in wanted }
        }.toSet()
    }

    /** 삭제되지 않은 리드의 전화번호 모두. 표기가 제각각이라 견주는 쪽이 숫자만 남겨 본다. */
    fun findAllPhones(): List<String> =
        queryFactory.select(salesLead.phone)
            .from(salesLead)
            .where(salesLead.deletedAt.isNull, salesLead.phone.isNotNull)
            .fetch()
            .filterNotNull()

    private companion object {
        const val CONTACT_CHUNK_SIZE = 500
    }
}
