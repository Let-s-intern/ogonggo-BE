package com.ogonggo.core.salesboardtable.implement

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.persistence.SalesBoardTableJpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesBoardTableReader internal constructor(
    private val salesBoardTableRepository: SalesBoardTableJpaRepository,
) {

    /** 팀 공용 표 문서. 저장한 적이 없으면 속성도 뷰 설정도 빈 문서다. */
    fun read(): SalesBoardTable =
        salesBoardTableRepository.findByIdOrNull(SalesBoardTable.SINGLETON_ID) ?: SalesBoardTable.empty()
}
