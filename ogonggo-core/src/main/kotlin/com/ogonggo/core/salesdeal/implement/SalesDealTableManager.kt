package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesdeal.domain.SalesDealTable
import com.ogonggo.core.salesdeal.persistence.SalesDealTableJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesDealTableManager internal constructor(
    private val salesDealTableRepository: SalesDealTableJpaRepository,
) {

    /**
     * 딜 표 문서를 통째로 바꾸고 저장한 문서를 준다. 행이 없으면 고정 식별자로 만든다.
     * 규칙을 어기면 [invalid]에 칸 이름과 이유를 넘긴다(리드 표 문서와 같은 [SalesBoardTable.validate]).
     */
    fun replace(
        properties: List<SalesBoardTableProperty>,
        viewSettings: Map<String, Any?>,
        invalid: (field: String, reason: String) -> Nothing,
    ): SalesDealTable {
        SalesBoardTable.validate(properties, viewSettings, invalid)
        val table = salesDealTableRepository.findByIdOrNull(SalesDealTable.SINGLETON_ID)
            ?: return salesDealTableRepository.save(SalesDealTable(properties, viewSettings))
        table.replace(properties, viewSettings)
        return salesDealTableRepository.save(table)
    }
}
