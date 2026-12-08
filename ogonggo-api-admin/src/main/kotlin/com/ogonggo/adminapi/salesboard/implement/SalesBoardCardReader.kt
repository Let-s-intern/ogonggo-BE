package com.ogonggo.adminapi.salesboard.implement

import com.ogonggo.adminapi.salesboard.implement.dto.SalesBoardCardDto
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadOverviewDto
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import org.springframework.stereotype.Component

/**
 * 세일즈 보드 카드를 읽는다. 삭제되지 않은 리드·고객사(sales_lead 한 테이블)를 한 번 읽어 메모·광고 계약과 함께 묶는다.
 * 행이 수백 건 이하(2026-12 기준)라 쪽을 나누지 않고 한 번에 읽으며, 거르기는 Business Service가 메모리에서 한다.
 */
@Component
class SalesBoardCardReader(
    private val salesLeadReader: SalesLeadReader,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val advertisementContractReader: AdvertisementContractReader,
) {

    fun readAll(): List<SalesBoardCardDto> = cardsOf(salesLeadReader.readAllActiveOverviews())

    /** 카드 한 장. 없거나 삭제한 행이면 404 `SALES_LEAD_NOT_FOUND`다. */
    fun read(salesLeadId: Long): SalesBoardCardDto =
        cardsOf(salesLeadReader.readOverviews(listOf(salesLeadReader.read(salesLeadId)))).single()

    private fun cardsOf(overviews: List<SalesLeadOverviewDto>): List<SalesBoardCardDto> {
        if (overviews.isEmpty()) return emptyList()
        val notes = salesTimelineNoteReader.readAllOf(overviews.map { checkNotNull(it.salesLead.id) }).groupBy { it.targetId }
        val contractIds = overviews.flatMap { it.contracts }
            .filter { it.status != AdvertisementContractStatus.REJECTED }
            .map { it.contractId }
            .distinct()
        val products = advertisementContractReader.readProductsByContractIds(contractIds)
        return overviews.map { overview ->
            val salesLead = overview.salesLead
            val salesLeadId = checkNotNull(salesLead.id)
            SalesBoardCardDto(
                salesLeadId = salesLeadId,
                kind = salesLead.kind,
                companyName = salesLead.companyName,
                name = salesLead.name,
                title = salesLead.title,
                stageOptionId = salesLead.stageOptionId,
                sourceOptionId = salesLead.sourceOptionId,
                categoryOptionId = salesLead.categoryOptionId,
                managerUserId = salesLead.managerUserId,
                memberLinked = overview.linkedMember != null,
                registeredAt = salesLead.createdAt,
                notes = notes[salesLeadId].orEmpty(),
                contracts = overview.contracts,
                productsByContract = products.filterKeys { contractId -> overview.contracts.any { it.contractId == contractId } },
                customFields = salesLead.customFieldValues(),
            )
        }
    }
}
