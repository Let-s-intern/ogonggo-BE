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
     * 신청 회원이 [userIds] 중 하나인 광고 계약. 리드·고객사에 연결한 회원으로 찾는다(2026-12-07, LC-3708).
     * 계약은 지우지 않으므로 모든 상태를 등록 역순으로 준다.
     */
    fun findContracts(userIds: Collection<Long>): List<SalesLeadContractDto> {
        if (userIds.isEmpty()) return emptyList()
        return queryFactory.select(
            advertisementContract.id,
            advertisementContract.userId,
            advertisementContract.status,
            advertisementContract.source,
            advertisementContract.contractName,
            advertisementContract.recruitmentTitle,
            advertisementContract.budgetAmount,
            advertisementContract.paymentAmount,
            advertisementContract.createdAt,
        )
            .from(advertisementContract)
            .where(advertisementContract.userId.`in`(userIds))
            .orderBy(advertisementContract.id.desc())
            .fetch()
            .map { row ->
                SalesLeadContractDto(
                    contractId = checkNotNull(row.get(advertisementContract.id)),
                    userId = row.get(advertisementContract.userId),
                    status = checkNotNull(row.get(advertisementContract.status)),
                    source = checkNotNull(row.get(advertisementContract.source)),
                    contractName = checkNotNull(row.get(advertisementContract.contractName)),
                    recruitmentTitle = row.get(advertisementContract.recruitmentTitle),
                    budgetAmount = row.get(advertisementContract.budgetAmount),
                    paymentAmount = row.get(advertisementContract.paymentAmount),
                    registeredAt = checkNotNull(row.get(advertisementContract.createdAt)),
                )
            }
    }
}
