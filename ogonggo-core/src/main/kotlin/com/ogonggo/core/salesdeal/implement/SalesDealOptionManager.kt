package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.salesdeal.persistence.SalesDealOptionJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesDealOptionManager internal constructor(
    private val salesDealOptionRepository: SalesDealOptionJpaRepository,
    private val salesDealOptionReader: SalesDealOptionReader,
    private val salesDealReader: SalesDealReader,
) {

    /**
     * 단계 목록을 통째로 바꾸고 저장한 문서를 준다. 행이 없으면 고정 식별자로 만든다.
     * 규칙을 어기면 [invalid]에 칸 이름과 이유를 넘긴다([SalesDealOption.validate]). 지우지 않은 딜이 쓰는 단계를 빼면
     * 400 `SALES_DEAL_STAGE_IN_USE`다.
     */
    fun replace(stages: List<SalesDealStage>, invalid: (field: String, reason: String) -> Nothing): SalesDealOption {
        SalesDealOption.validate(stages, invalid)
        val keptIds = stages.map { it.id }.toSet()
        val removedIds = salesDealOptionReader.read().stages.map { it.id }.filterNot { it in keptIds }
        if (salesDealReader.countByStage(removedIds).values.any { it > 0L }) {
            throw InvalidValueException(SalesDealErrorCode.SALES_DEAL_STAGE_IN_USE)
        }
        val option = salesDealOptionRepository.findByIdOrNull(SalesDealOption.SINGLETON_ID)
            ?: return salesDealOptionRepository.save(SalesDealOption(stages))
        option.replace(stages)
        return salesDealOptionRepository.save(option)
    }
}
