package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.persistence.SalesDealOptionJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesDealOptionReader internal constructor(
    private val salesDealOptionRepository: SalesDealOptionJpaRepository,
) {

    /** 딜 단계 문서. 저장한 적이 없으면 시작 값(옛 대시보드의 딜 단계 8개)이다. */
    fun read(): SalesDealOption =
        salesDealOptionRepository.findByIdOrNull(SalesDealOption.SINGLETON_ID) ?: SalesDealOption.initial()
}
