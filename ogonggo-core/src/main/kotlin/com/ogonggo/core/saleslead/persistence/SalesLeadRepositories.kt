package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.jpa.pageOf
import com.ogonggo.core.jpa.paged
import com.ogonggo.core.saleslead.domain.QSalesLead.salesLead
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.core.types.dsl.Expressions
import com.querydsl.core.types.dsl.StringExpression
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

    /** 칼럼 조건(구분·단계·검색어·담당자)에 맞는 삭제되지 않은 행을 등록 역순으로 준다. [salesLeadIds]가 있으면 그 행 안에서만 찾는다. */
    fun findManagementPage(
        condition: SalesLeadManagementSearchCondition,
        pageable: Pageable,
        salesLeadIds: Collection<Long>? = null,
    ): Page<SalesLead> {
        val predicates = predicatesOf(condition, salesLeadIds)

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

    /** 칼럼 조건에 맞는 삭제되지 않은 행 전부를 등록 역순으로 준다. 메모리에서 거르는 조건(가입 여부 등)을 셀 때 쓴다. */
    fun findAll(condition: SalesLeadManagementSearchCondition): List<SalesLead> =
        queryFactory.selectFrom(salesLead)
            .where(*predicatesOf(condition))
            .orderBy(salesLead.id.desc())
            .fetch()

    /** 칼럼 조건에 맞는 삭제되지 않은 행을 단계 옵션별로 센다. 행이 없는 단계는 빠진다. */
    fun countByStage(condition: SalesLeadManagementSearchCondition): Map<Long, Long> =
        queryFactory.select(salesLead.stageOptionId, salesLead.count())
            .from(salesLead)
            .where(*predicatesOf(condition))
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

    /** 넘긴 이메일(소문자) 중 삭제되지 않은 행이 이메일 칸에 이미 가진 것을 소문자로 준다. */
    fun findExistingEmails(lowercaseEmails: Collection<String>): Set<String> {
        if (lowercaseEmails.isEmpty()) return emptySet()
        return lowercaseEmails.chunked(CONTACT_CHUNK_SIZE).flatMap { chunk ->
            queryFactory.select(salesLead.email.lower())
                .from(salesLead)
                .where(salesLead.deletedAt.isNull, salesLead.email.lower().`in`(chunk))
                .fetch()
                .filterNotNull()
        }.toSet()
    }

    /** 메모리에서 거르는 조건(회원 연결 상태·가입 여부·진행 중 딜)은 보지 않는다. */
    private fun predicatesOf(
        condition: SalesLeadManagementSearchCondition,
        salesLeadIds: Collection<Long>? = null,
    ): Array<BooleanExpression?> = arrayOf(
        salesLead.deletedAt.isNull,
        salesLeadIds?.let(salesLead.id::`in`),
        condition.kind?.let(salesLead.kind::eq),
        condition.stageOptionId?.let(salesLead.stageOptionId::eq),
        condition.managerUserId?.let(salesLead.managerUserId::eq),
        condition.keyword?.trim()?.takeIf { it.isNotEmpty() }?.let(::keywordOf),
    )

    /** 회사명·이름·이메일·연락처는 대소문자 없이 부분 일치. 숫자·하이픈·공백·`+`만인 검색어는 전화번호도 숫자만 견준다. */
    private fun keywordOf(keyword: String): BooleanExpression {
        val text = salesLead.companyName.containsIgnoreCase(keyword)
            .or(salesLead.name.containsIgnoreCase(keyword))
            .or(salesLead.email.containsIgnoreCase(keyword))
            .or(salesLead.contact.containsIgnoreCase(keyword))
        val digits = keyword.filter(Char::isDigit)
        if (!PHONE_KEYWORD.matches(keyword) || digits.isEmpty()) return text
        return text.or(phoneDigits().contains(digits))
    }

    /** 전화번호에서 표기용 글자(`-`, 공백, `+`, 괄호, `.`)를 뺀 값. 전화번호는 받은 표기 그대로 저장한다. */
    private fun phoneDigits(): StringExpression =
        PHONE_SEPARATORS.fold<String, StringExpression>(salesLead.phone) { expression, separator ->
            Expressions.stringTemplate("replace({0}, {1}, '')", expression, Expressions.constant(separator))
        }

    private companion object {
        const val CONTACT_CHUNK_SIZE = 500
        val PHONE_KEYWORD = Regex("^[0-9\\-\\s+]+$")
        val PHONE_SEPARATORS = listOf("-", " ", "+", "(", ")", ".")
    }
}
