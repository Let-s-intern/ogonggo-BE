package com.ogonggo.core.salesboardtable.implement

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.persistence.SalesBoardTableJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesBoardTableManager internal constructor(
    private val salesBoardTableRepository: SalesBoardTableJpaRepository,
) {

    /**
     * 표 문서를 통째로 바꾸고 저장한 문서를 준다. 행이 없으면 고정 식별자로 만든다.
     * 규칙을 어기면 [invalid]에 칸 이름과 이유를 넘긴다([SalesBoardTable.validate]).
     */
    fun replace(
        properties: List<SalesBoardTableProperty>,
        viewSettings: Map<String, Any?>,
        invalid: (field: String, reason: String) -> Nothing,
    ): SalesBoardTable {
        SalesBoardTable.validate(properties, viewSettings, invalid)
        val table = salesBoardTableRepository.findByIdOrNull(SalesBoardTable.SINGLETON_ID)
            ?: return salesBoardTableRepository.save(SalesBoardTable(properties, viewSettings))
        table.replace(properties, viewSettings)
        return salesBoardTableRepository.save(table)
    }
}
