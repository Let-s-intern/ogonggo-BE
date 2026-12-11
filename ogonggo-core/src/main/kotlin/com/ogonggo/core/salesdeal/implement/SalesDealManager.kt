package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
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

    /**
     * 딜에 광고 계약을 연결한다. 그 계약이 지우지 않은 다른 딜에 붙어 있으면 409다. 지운 딜에 붙었던 계약은 다시 붙일 수 있다.
     * 같은 계약을 두 딜에 동시에 붙이는 요청이 둘 다 통과하지 않도록, 부르는 쪽이 계약 행을 먼저 잠근다.
     * 검사는 잠근 뒤의 커밋된 연결을 보는 current read라 호출한 서비스의 트랜잭션 안에서 부른다.
     */
    fun linkAdvertisementContract(salesDeal: SalesDeal, advertisementContractId: Long) {
        val linkedToOther = salesDealRepository.findAllLinkedToForUpdate(advertisementContractId)
            .any { it.id != salesDeal.id }
        if (linkedToOther) {
            throw ConflictException(SalesDealErrorCode.ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL)
        }
        salesDeal.linkAdvertisementContract(advertisementContractId)
        salesDealRepository.save(salesDeal)
    }

    /** 딜의 광고 계약 연결을 푼다. 연결이 없어도 성공한다. */
    fun unlinkAdvertisementContract(salesDeal: SalesDeal) {
        salesDeal.unlinkAdvertisementContract()
        salesDealRepository.save(salesDeal)
    }

    /** 딜을 지운다. 딜을 가리키는 타임라인 메모는 남는다(메모에 딜 이름이 있다). */
    fun delete(salesDeal: SalesDeal, now: LocalDateTime) {
        salesDeal.delete(now)
        salesDealRepository.save(salesDeal)
    }
}
