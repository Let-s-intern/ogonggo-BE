package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.implement.dto.SalesDealFieldsDto
import com.ogonggo.core.salesdeal.persistence.SalesDealJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesDealManager internal constructor(
    private val salesDealRepository: SalesDealJpaRepository,
) {

    /** 고정 칸과 결제를 통째로 바꾼다. */
    fun replace(salesDeal: SalesDeal, dto: SalesDealFieldsDto) {
        salesDeal.replace(
            salesLeadId = dto.salesLeadId,
            name = dto.name,
            stageId = dto.stageId,
            periodStartDate = dto.periodStartDate,
            periodEndDate = dto.periodEndDate,
            managerUserId = dto.managerUserId,
            memo = dto.memo,
            legacyId = dto.legacyId,
            paymentAmount = dto.paymentAmount,
            paid = dto.paid,
            paidDate = dto.paidDate,
        )
        salesDealRepository.save(salesDeal)
    }

    /** 사용자 속성 값을 합친다. 값이 맞는지는 딜 표 문서로 먼저 검사한다. */
    fun mergeCustomFields(salesDeal: SalesDeal, values: Map<String, Any?>) {
        salesDeal.mergeCustomFields(values)
        salesDealRepository.save(salesDeal)
    }

    /** 딜을 지운다. 딜을 가리키는 타임라인 메모는 남는다(메모에 딜 이름이 있다). */
    fun delete(salesDeal: SalesDeal, now: LocalDateTime) {
        salesDeal.delete(now)
        salesDealRepository.save(salesDeal)
    }
}
