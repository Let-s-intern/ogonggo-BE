package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.implement.dto.SalesDealAppendDto
import com.ogonggo.core.salesdeal.persistence.SalesDealJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesDealAppender internal constructor(
    private val salesDealRepository: SalesDealJpaRepository,
) {

    fun append(dto: SalesDealAppendDto): SalesDeal = salesDealRepository.save(dto.toSalesDeal())

    /** CSV처럼 한꺼번에 넣는다. 넘긴 순서대로 돌려준다. 호출한 트랜잭션 안에서 넣는다. */
    fun appendAll(dtos: List<SalesDealAppendDto>): List<SalesDeal> =
        if (dtos.isEmpty()) emptyList() else salesDealRepository.saveAll(dtos.map { it.toSalesDeal() })
}

private fun SalesDealAppendDto.toSalesDeal(): SalesDeal = SalesDeal(
    salesLeadId = fields.salesLeadId,
    name = fields.name,
    stageId = fields.stageId,
    periodStartDate = fields.periodStartDate,
    periodEndDate = fields.periodEndDate,
    managerUserId = fields.managerUserId,
    memo = fields.memo,
    legacyId = fields.legacyId,
    paymentAmount = fields.paymentAmount,
    paid = fields.paid,
    paidDate = fields.paidDate,
    customFields = customFields,
)
