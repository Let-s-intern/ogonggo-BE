package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.salesdeal.domain.SalesDealTable
import com.ogonggo.core.salesdeal.persistence.SalesDealTableJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesDealTableReader internal constructor(
    private val salesDealTableRepository: SalesDealTableJpaRepository,
) {

    /** 딜 표의 팀 공용 표 문서. 저장한 적이 없으면 속성도 뷰 설정도 빈 문서다. */
    fun read(): SalesDealTable =
        salesDealTableRepository.findByIdOrNull(SalesDealTable.SINGLETON_ID) ?: SalesDealTable.empty()
}
