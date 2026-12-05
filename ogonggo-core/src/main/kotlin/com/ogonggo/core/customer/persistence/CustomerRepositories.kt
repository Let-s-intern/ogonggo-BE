package com.ogonggo.core.customer.persistence

import com.ogonggo.core.advertisementcontract.domain.QAdvertisementContract.advertisementContract
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerMemberLink
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.customer.implement.dto.CustomerMemberDto
import com.ogonggo.core.user.domain.QCompanyProfile.companyProfile
import com.ogonggo.core.user.domain.QUser.user
import com.ogonggo.core.user.domain.UserRole
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

internal interface CustomerJpaRepository : JpaRepository<Customer, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): Customer?

    /** 목록·숫자·같은 회사는 모두 메모리에서 거르므로 삭제되지 않은 고객사를 등록 역순으로 전부 읽는다. */
    fun findAllByDeletedAtIsNullOrderByIdDesc(): List<Customer>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select customer from Customer customer where customer.id = :customerId and customer.deletedAt is null")
    fun findByIdForUpdate(@Param("customerId") customerId: Long): Customer?

    /** 삭제는 멱등해야 하므로 이미 삭제된 고객사도 찾는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select customer from Customer customer where customer.id = :customerId")
    fun findIncludingDeletedByIdForUpdate(@Param("customerId") customerId: Long): Customer?
}

internal interface CustomerMemberLinkJpaRepository : JpaRepository<CustomerMemberLink, Long> {
    fun findByCustomerId(customerId: Long): CustomerMemberLink?

    fun findAllByCustomerIdIn(customerIds: Collection<Long>): List<CustomerMemberLink>
}

@Repository
internal class CustomerQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /** 모든 기업 회원. 탈퇴한 회원도 연결을 보여 주려고 함께 읽는다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
    fun findAllCompanyMembers(): List<CustomerMemberDto> =
        queryFactory.select(user, companyProfile)
            .from(user)
            .leftJoin(companyProfile).on(companyProfile.userId.eq(user.id))
            .where(user.role.eq(UserRole.COMPANY))
            .fetch()
            .map { row ->
                val account = checkNotNull(row.get(user))
                val profile = row.get(companyProfile)
                CustomerMemberDto(
                    userId = checkNotNull(account.id),
                    email = account.email,
                    status = account.status,
                    organizationName = profile?.organizationName,
                    managerName = profile?.managerName,
                    notificationEmail = profile?.notificationEmail,
                )
            }

    /**
     * 담당자 이메일(대소문자 무시)이 [lowercaseEmails] 중 하나이거나 신청 회원이 [userIds] 중 하나인 광고 계약.
     * 계약은 지우지 않으므로 모든 상태를 등록 역순으로 준다.
     */
    fun findContracts(lowercaseEmails: Collection<String>, userIds: Collection<Long>): List<CustomerContractDto> {
        if (lowercaseEmails.isEmpty() && userIds.isEmpty()) return emptyList()
        val byEmail = lowercaseEmails.takeIf { it.isNotEmpty() }?.let { advertisementContract.email.lower().`in`(it) }
        val byUser = userIds.takeIf { it.isNotEmpty() }?.let { advertisementContract.userId.`in`(it) }
        val condition = when {
            byEmail != null && byUser != null -> byEmail.or(byUser)
            else -> byEmail ?: byUser
        }
        return queryFactory.select(
            advertisementContract.id,
            advertisementContract.userId,
            advertisementContract.email,
            advertisementContract.status,
            advertisementContract.source,
            advertisementContract.recruitmentTitle,
            advertisementContract.budgetAmount,
            advertisementContract.paymentAmount,
            advertisementContract.createdAt,
        )
            .from(advertisementContract)
            .where(condition)
            .orderBy(advertisementContract.id.desc())
            .fetch()
            .map { row ->
                CustomerContractDto(
                    contractId = checkNotNull(row.get(advertisementContract.id)),
                    userId = row.get(advertisementContract.userId),
                    email = row.get(advertisementContract.email),
                    status = checkNotNull(row.get(advertisementContract.status)),
                    source = checkNotNull(row.get(advertisementContract.source)),
                    recruitmentTitle = checkNotNull(row.get(advertisementContract.recruitmentTitle)),
                    budgetAmount = row.get(advertisementContract.budgetAmount),
                    paymentAmount = row.get(advertisementContract.paymentAmount),
                    registeredAt = checkNotNull(row.get(advertisementContract.createdAt)),
                )
            }
    }
}
