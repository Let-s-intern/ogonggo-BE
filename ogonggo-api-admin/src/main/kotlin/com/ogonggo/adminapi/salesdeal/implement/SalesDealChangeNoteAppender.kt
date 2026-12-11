package com.ogonggo.adminapi.salesdeal.implement

import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.domain.SalesDealChangeLabels
import com.ogonggo.core.salesdeal.domain.SalesDealChangeNote
import com.ogonggo.core.salesdeal.domain.SalesDealState
import com.ogonggo.core.salesdeal.implement.SalesDealOptionReader
import com.ogonggo.core.salesdeal.implement.SalesDealTableReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import java.time.Clock
import java.time.LocalDate
import org.springframework.stereotype.Component

/**
 * 딜을 만들고 고치고 지울 때 그 딜의 리드 타임라인에 오늘 날짜의 딜 변경 메모(`DEAL_CHANGE`)를 남긴다(2026-12-09, LC-3721).
 * 내용 규칙은 [SalesDealChangeNote]다. 메모에는 그 딜과 남길 때의 딜 이름을 붙이고, 작성자는 요청한 관리자다.
 */
@Component
class SalesDealChangeNoteAppender(
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val salesDealOptionReader: SalesDealOptionReader,
    private val salesDealTableReader: SalesDealTableReader,
    private val salesLeadReader: SalesLeadReader,
    private val advertisementContractReader: AdvertisementContractReader,
    private val clock: Clock,
) {

    fun appendCreated(salesDeal: SalesDeal, adminUserId: Long) {
        append(listOf(salesDeal.salesLeadId), salesDeal, SalesDealChangeNote.created(salesDeal.name), adminUserId)
    }

    fun appendDeleted(salesDeal: SalesDeal, adminUserId: Long) {
        append(listOf(salesDeal.salesLeadId), salesDeal, SalesDealChangeNote.deleted(salesDeal.name), adminUserId)
    }

    /**
     * 바뀐 칸이 없으면 남기지 않는다. 리드를 바꿨으면 옛 리드와 새 리드 둘 다에 같은 메모를 남긴다.
     * 광고 계약을 연결·해제했으면 계약을 `#12 회사명 · 공고명`으로 적는다(2026-12-11, LC-3730).
     */
    fun appendChanged(before: SalesDealState, salesDeal: SalesDeal, adminUserId: Long) {
        val after = salesDeal.state()
        val leadChanged = before.salesLeadId != after.salesLeadId
        val contractChanged = before.advertisementContractId != after.advertisementContractId
        val labels = SalesDealChangeLabels(
            stageNames = salesDealOptionReader.read().stages.associate { it.id to it.name },
            managerNames = salesTimelineNoteResultReader.readAdminNames(listOfNotNull(before.managerUserId, after.managerUserId)),
            leadNames = if (leadChanged) leadNames(listOf(before.salesLeadId, after.salesLeadId)) else emptyMap(),
            properties = salesDealTableReader.read().properties,
            contractNames = if (contractChanged) {
                contractNames(listOfNotNull(before.advertisementContractId, after.advertisementContractId))
            } else {
                emptyMap()
            },
        )
        val content = SalesDealChangeNote.changed(before, after, labels) ?: return
        append(listOf(before.salesLeadId, after.salesLeadId).distinct(), salesDeal, content, adminUserId)
    }

    private fun leadNames(salesLeadIds: List<Long>): Map<Long, String> = salesLeadIds.associateWith { salesLeadId ->
        val salesLead = salesLeadReader.read(salesLeadId)
        SalesDealChangeNote.leadLabel(salesLead.companyName, salesLead.name)
    }

    private fun contractNames(contractIds: List<Long>): Map<Long, String> =
        advertisementContractReader.readAllByIds(contractIds).mapValues { (contractId, contract) ->
            "#$contractId ${contract.companyName} · ${contract.recruitmentTitle}"
        }

    private fun append(salesLeadIds: List<Long>, salesDeal: SalesDeal, content: String, adminUserId: Long) {
        val today = LocalDate.now(clock)
        salesTimelineNoteAppender.appendAll(
            salesLeadIds.map { salesLeadId ->
                SalesTimelineNoteAppendDto(
                    targetId = salesLeadId,
                    noteType = SalesTimelineNoteType.DEAL_CHANGE,
                    noteDate = today,
                    channelOptionIds = emptySet(),
                    content = content,
                    authorUserId = adminUserId,
                    salesDealId = checkNotNull(salesDeal.id) { "딜 식별자가 없습니다." },
                    salesDealName = salesDeal.name,
                )
            },
        )
    }
}
