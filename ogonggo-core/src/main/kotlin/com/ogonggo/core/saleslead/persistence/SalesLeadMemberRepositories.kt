package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.jpa.pageOf
import com.ogonggo.core.jpa.paged
import com.ogonggo.core.saleslead.domain.QSalesLead.salesLead
import com.ogonggo.core.saleslead.domain.QSalesLeadMemberLink.salesLeadMemberLink
import com.ogonggo.core.saleslead.domain.SalesLeadMatchKey
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLink
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLinkStatus
import com.ogonggo.core.saleslead.implement.dto.SalesLeadCompanyMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.user.domain.QCompanyProfile.companyProfile
import com.ogonggo.core.user.domain.QUser.user
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.domain.UserStatus
import com.querydsl.core.Tuple
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.JPAExpressions
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

internal interface SalesLeadMemberLinkJpaRepository : JpaRepository<SalesLeadMemberLink, Long> {
    fun findAllBySalesLeadId(salesLeadId: Long): List<SalesLeadMemberLink>

    fun findAllBySalesLeadIdIn(salesLeadIds: Collection<Long>): List<SalesLeadMemberLink>

    fun findBySalesLeadIdAndUserId(salesLeadId: Long, userId: Long): SalesLeadMemberLink?
}

@Repository
internal class SalesLeadMemberQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /**
     * 삭제되지 않은 모든 행(리드·고객사)의 회원과 견줄 값. 배너 숫자가 모든 행의 후보를 세야 해서 칸만 골라 읽는다.
     * 이메일은 이메일 칸을 읽는다. 연락처 칸은 보지 않는다.
     */
    fun findAllMatchKeys(): List<SalesLeadMatchKey> =
        queryFactory.select(salesLead.id, salesLead.companyName, salesLead.name, salesLead.email, salesLead.businessNumber)
            .from(salesLead)
            .where(salesLead.deletedAt.isNull)
            .fetch()
            .map { row ->
                SalesLeadMatchKey(
                    salesLeadId = checkNotNull(row.get(salesLead.id)),
                    companyName = checkNotNull(row.get(salesLead.companyName)),
                    name = row.get(salesLead.name),
                    email = row.get(salesLead.email),
                    businessNumber = row.get(salesLead.businessNumber),
                )
            }

    /** 모든 기업 회원. 탈퇴한 회원도 연결을 보여 주려고 함께 읽는다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
    fun findAllCompanyMembers(): List<SalesLeadMemberDto> =
        queryFactory.select(user, companyProfile)
            .from(user)
            .leftJoin(companyProfile).on(companyProfile.userId.eq(user.id))
            .where(user.role.eq(UserRole.COMPANY))
            .fetch()
            .map { row ->
                val account = checkNotNull(row.get(user))
                val profile = row.get(companyProfile)
                SalesLeadMemberDto(
                    userId = checkNotNull(account.id),
                    email = account.email,
                    status = account.status,
                    organizationName = profile?.organizationName,
                    managerName = profile?.managerName,
                    notificationEmail = profile?.notificationEmail,
                    businessNumber = profile?.businessNumber,
                )
            }

    /**
     * 지우지 않은 리드·고객사 행과 연결(`LINKED`)되지 않은 탈퇴하지 않은 기업 회원을 가입 역순으로 준다.
     * [keyword]는 기업명·담당자 이름·로그인 이메일·수신 이메일에서 대소문자 없이 부분 일치로 찾는다.
     */
    fun findUnlinkedCompanyMembers(keyword: String?, pageable: Pageable): Page<SalesLeadCompanyMemberDto> {
        val predicates = arrayOf(
            user.role.eq(UserRole.COMPANY),
            user.status.ne(UserStatus.WITHDRAWN),
            JPAExpressions.selectOne().from(salesLeadMemberLink)
                .join(salesLead).on(salesLead.id.eq(salesLeadMemberLink.salesLeadId))
                .where(
                    salesLeadMemberLink.userId.eq(user.id),
                    salesLeadMemberLink.status.eq(SalesLeadMemberLinkStatus.LINKED),
                    salesLead.deletedAt.isNull,
                )
                .notExists(),
            keyword?.trim()?.takeIf { it.isNotEmpty() }?.let(::memberKeywordOf),
        )
        val content = queryFactory.select(user, companyProfile)
            .from(user)
            .leftJoin(companyProfile).on(companyProfile.userId.eq(user.id))
            .where(*predicates)
            .orderBy(user.joinedAt.desc(), user.id.desc())
            .paged(pageable)
            .fetch()
            .map(::companyMemberOf)
        val countQuery = queryFactory.select(user.count())
            .from(user)
            .leftJoin(companyProfile).on(companyProfile.userId.eq(user.id))
            .where(*predicates)
        return pageOf(content, pageable, countQuery)
    }

    /** 넘긴 식별자 중 탈퇴하지 않은 기업 회원. 없거나 기업 회원이 아니거나 탈퇴한 회원은 빠진다. */
    fun findCompanyMembers(userIds: Collection<Long>): List<SalesLeadCompanyMemberDto> =
        queryFactory.select(user, companyProfile)
            .from(user)
            .leftJoin(companyProfile).on(companyProfile.userId.eq(user.id))
            .where(user.id.`in`(userIds), user.role.eq(UserRole.COMPANY), user.status.ne(UserStatus.WITHDRAWN))
            .fetch()
            .map(::companyMemberOf)

    /** 넘긴 회원 중 지우지 않은 리드·고객사 행과 연결(`LINKED`)된 회원. */
    fun findLinkedUserIds(userIds: Collection<Long>): Set<Long> =
        queryFactory.select(salesLeadMemberLink.userId)
            .from(salesLeadMemberLink)
            .join(salesLead).on(salesLead.id.eq(salesLeadMemberLink.salesLeadId))
            .where(
                salesLeadMemberLink.userId.`in`(userIds),
                salesLeadMemberLink.status.eq(SalesLeadMemberLinkStatus.LINKED),
                salesLead.deletedAt.isNull,
            )
            .fetch()
            .toSet()

    private fun memberKeywordOf(keyword: String): BooleanExpression =
        companyProfile.organizationName.containsIgnoreCase(keyword)
            .or(companyProfile.managerName.containsIgnoreCase(keyword))
            .or(user.email.containsIgnoreCase(keyword))
            .or(companyProfile.notificationEmail.containsIgnoreCase(keyword))

    private fun companyMemberOf(row: Tuple): SalesLeadCompanyMemberDto {
        val account = checkNotNull(row.get(user))
        val profile = row.get(companyProfile)
        return SalesLeadCompanyMemberDto(
            userId = checkNotNull(account.id),
            email = account.email,
            organizationName = profile?.organizationName,
            managerName = profile?.managerName,
            managerTitle = profile?.managerTitle,
            managerPhone = profile?.managerPhone,
            notificationEmail = profile?.notificationEmail,
            homepageUrl = profile?.homepageUrl,
            businessNumber = profile?.businessNumber,
            joinedAt = account.joinedAt,
        )
    }
}
