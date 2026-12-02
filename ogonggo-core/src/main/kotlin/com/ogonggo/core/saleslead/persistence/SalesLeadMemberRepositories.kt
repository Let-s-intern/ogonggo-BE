package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.saleslead.domain.QSalesLead.salesLead
import com.ogonggo.core.saleslead.domain.SalesLeadMatchKey
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLink
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.user.domain.QCompanyProfile.companyProfile
import com.ogonggo.core.user.domain.QUser.user
import com.ogonggo.core.user.domain.UserRole
import com.querydsl.jpa.impl.JPAQueryFactory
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

    /** 삭제되지 않은 모든 리드의 회원과 견줄 값. 배너 숫자와 목록 필터가 모든 리드의 후보를 세야 해서 칸만 골라 읽는다. */
    fun findAllMatchKeys(): List<SalesLeadMatchKey> =
        queryFactory.select(salesLead.id, salesLead.companyName, salesLead.name, salesLead.contact, salesLead.email, salesLead.businessNumber)
            .from(salesLead)
            .where(salesLead.deletedAt.isNull)
            .fetch()
            .map { row ->
                SalesLeadMatchKey(
                    salesLeadId = checkNotNull(row.get(salesLead.id)),
                    companyName = checkNotNull(row.get(salesLead.companyName)),
                    name = row.get(salesLead.name),
                    contact = row.get(salesLead.contact),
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
}
