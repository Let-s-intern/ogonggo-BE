package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.advertisementcontract.domain.QAdvertisementContract.advertisementContract
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractDto
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

@Repository
internal class SalesLeadContractQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /**
     * 담당자 이메일(대소문자 무시)이 [lowercaseEmails] 중 하나이거나 신청 회원이 [userIds] 중 하나인 광고 계약.
     * 계약은 지우지 않으므로 모든 상태를 등록 역순으로 준다.
     */
    fun findContracts(lowercaseEmails: Collection<String>, userIds: Collection<Long>): List<SalesLeadContractDto> {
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
                SalesLeadContractDto(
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
