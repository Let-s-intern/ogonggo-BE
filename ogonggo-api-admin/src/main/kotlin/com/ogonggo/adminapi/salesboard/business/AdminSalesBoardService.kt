package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.adminapi.customer.implement.CustomerStageManager
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadConversionManager
import com.ogonggo.adminapi.salesboard.implement.SalesBoardCardReader
import com.ogonggo.adminapi.salesboard.implement.dto.SalesBoardCardDto
import com.ogonggo.adminapi.salestimelinenote.business.requiredId
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 세일즈 보드(칸반·목록·캘린더, 2026-12-05, LC-3684). 카드 하나가 리드나 고객사 담당자 한 명이고 칸은 고객사 단계다.
 * 카드는 저장하지 않고 리드·고객사·타임라인 메모·광고 계약을 읽어 조회할 때 묶는다.
 */
@Service
class AdminSalesBoardService(
    private val salesBoardCardReader: SalesBoardCardReader,
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadConversionManager: SalesLeadConversionManager,
    private val customerStageManager: CustomerStageManager,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val clock: Clock,
) {

    /** 칸반·목록. 마지막 컨택일이 늦은 순(없으면 뒤), 같으면 등록 역순이다. */
    fun getBoard(condition: AdminSalesBoardSearchCondition): AdminSalesBoardResult {
        val today = LocalDate.now(clock)
        val cards = cardsOf(condition)
        val managerNames = salesTimelineNoteResultReader.readAdminNames(cards.mapNotNull { it.managerUserId })
        val results = cards.map { cardResultOf(it, managerNames, today) }
            .sortedWith(
                compareByDescending<AdminSalesBoardCardResult, LocalDate?>(nullsFirst()) { it.lastContactedDate }
                    .thenByDescending { it.registeredAt },
            )
        return AdminSalesBoardResult(
            total = results.size,
            columns = CustomerStage.entries.map { stage ->
                val inColumn = results.filter { it.stage == stage }
                AdminSalesBoardColumnResult(
                    stage = stage,
                    count = inColumn.size,
                    amount = inColumn.sumOf { (it.contract?.amount ?: 0).toLong() },
                )
            },
            cards = results,
        )
    }

    /** 카드 한 장. 칸을 옮긴 뒤 다시 읽을 때 쓴다. */
    fun getCard(targetType: SalesTimelineNoteTargetType, targetId: Long): AdminSalesBoardCardResult {
        val card = salesBoardCardReader.read(targetType, targetId)
        return cardResultOf(card, salesTimelineNoteResultReader.readAdminNames(listOfNotNull(card.managerUserId)), LocalDate.now(clock))
    }

    /**
     * 카드를 칸으로 옮기고 옮긴 뒤의 카드를 가리키는 값을 돌려준다.
     * 고객사는 단계를 바꾸고 상태변경 메모를 남긴다. 같은 칸이면 아무것도 하지 않는다.
     * 리드는 컨택 시작 칸이면 그대로 두고, 다른 칸이면 고객사로 보낸 뒤 그 단계로 바꾼다(사용자 결정). 이때 돌려주는 값은 새 고객사다.
     */
    @Transactional
    fun moveCard(
        targetType: SalesTimelineNoteTargetType,
        targetId: Long,
        adminUserId: Long,
        stage: CustomerStage,
        content: String?,
    ): AdminSalesBoardCardKey = when (targetType) {
        SalesTimelineNoteTargetType.CUSTOMER -> {
            customerStageManager.change(targetId, adminUserId, stage, content)
            AdminSalesBoardCardKey(SalesTimelineNoteTargetType.CUSTOMER, targetId)
        }
        SalesTimelineNoteTargetType.SALES_LEAD -> if (stage == CustomerStage.INITIAL) {
            salesLeadReader.read(targetId)
            AdminSalesBoardCardKey(SalesTimelineNoteTargetType.SALES_LEAD, targetId)
        } else {
            val customerId = salesLeadConversionManager.convert(targetId)
            customerStageManager.change(customerId, adminUserId, stage, content)
            AdminSalesBoardCardKey(SalesTimelineNoteTargetType.CUSTOMER, customerId)
        }
    }

    /** [from]부터 [to]까지(당일 포함)의 예정·상태변경 메모와 광고 기간. 칸반과 같은 필터를 건다. 기간은 62일까지다. */
    fun getCalendar(from: LocalDate, to: LocalDate, condition: AdminSalesBoardSearchCondition): AdminSalesBoardCalendarResult {
        if (to.isBefore(from)) throw InvalidRequestFieldException("to", "from보다 앞일 수 없습니다.")
        if (ChronoUnit.DAYS.between(from, to) >= MAX_CALENDAR_DAYS) {
            throw InvalidRequestFieldException("to", "기간은 ${MAX_CALENDAR_DAYS}일까지 조회할 수 있습니다.")
        }
        val today = LocalDate.now(clock)
        val cards = cardsOf(condition)
        val notes = cards.flatMap { card ->
            card.notes
                .filter { it.noteType in CALENDAR_NOTE_TYPES && !it.noteDate.isBefore(from) && !it.noteDate.isAfter(to) }
                .map { note ->
                    AdminSalesBoardCalendarNoteResult(
                        id = note.requiredId(),
                        type = note.noteType,
                        date = note.noteDate,
                        content = note.content,
                        fromStage = note.fromStage,
                        toStage = note.toStage,
                        overdue = note.noteType == SalesTimelineNoteType.SCHEDULED && note.noteDate.isBefore(today),
                        card = refOf(card),
                    )
                }
        }.sortedWith(compareBy<AdminSalesBoardCalendarNoteResult> { it.date }.thenBy { it.id })
        val periods = cards.flatMap { card ->
            card.contracts.filter { it.status != AdvertisementContractStatus.REJECTED }.flatMap { contract ->
                card.productsByContract[contract.contractId].orEmpty().mapNotNull { product ->
                    val start = product.startDate ?: return@mapNotNull null
                    val end = product.endDate ?: return@mapNotNull null
                    if (end.isBefore(from) || start.isAfter(to)) return@mapNotNull null
                    AdminSalesBoardAdvertisementPeriodResult(
                        contractId = contract.contractId,
                        contractProductId = product.contractProductId,
                        productName = product.productName,
                        recruitmentTitle = contract.recruitmentTitle,
                        contractStatus = contract.status,
                        startDate = start,
                        endDate = end,
                        card = refOf(card),
                    )
                }
            }
        }.sortedWith(compareBy<AdminSalesBoardAdvertisementPeriodResult> { it.startDate }.thenBy { it.contractProductId })
        return AdminSalesBoardCalendarResult(notes = notes, advertisementPeriods = periods)
    }

    private fun cardsOf(condition: AdminSalesBoardSearchCondition): List<SalesBoardCardDto> {
        val keyword = condition.keyword?.trim()?.takeIf { it.isNotEmpty() }
        return salesBoardCardReader.readAll()
            .filter { condition.stage == null || it.stage == condition.stage }
            .filter { condition.targetType == null || it.targetType == condition.targetType }
            .filter { condition.source == null || it.source == condition.source }
            .filter { condition.managerUserId == null || it.managerUserId == condition.managerUserId }
            .filter { card ->
                keyword == null || listOfNotNull(card.companyName, card.name).any { it.contains(keyword, ignoreCase = true) }
            }
            .filter { card ->
                val quarter = condition.quarter ?: return@filter true
                quarter.contains(card.registeredAt.toLocalDate()) || card.notes.any { quarter.contains(it.noteDate) }
            }
    }

    private fun cardResultOf(card: SalesBoardCardDto, managerNames: Map<Long, String?>, today: LocalDate): AdminSalesBoardCardResult {
        val scheduled = card.notes.filter { it.noteType == SalesTimelineNoteType.SCHEDULED }
        val upcoming = scheduled.filter { !it.noteDate.isBefore(today) }.minWithOrNull(compareBy({ it.noteDate }, { it.id }))
        val scheduledNote = upcoming ?: scheduled.firstOrNull()
        val stageEnteredDate = card.notes
            .firstOrNull { it.noteType == SalesTimelineNoteType.STAGE_CHANGE && card.leadStage == null && it.toStage == card.stage.name }
            ?.noteDate
            ?: card.registeredAt.toLocalDate()
        return AdminSalesBoardCardResult(
            targetType = card.targetType,
            id = card.targetId,
            companyName = card.companyName,
            name = card.name,
            title = card.title,
            stage = card.stage,
            leadStage = card.leadStage,
            source = card.source,
            category = card.category,
            manager = card.managerUserId?.let { AdminSalesBoardManagerResult(it, managerNames[it]) },
            memberLinked = card.memberLinked,
            latestNote = card.notes.firstOrNull()?.let { AdminSalesBoardNoteResult(it.requiredId(), it.noteType, it.noteDate, it.content) },
            recordCount = card.notes.count { it.noteType == SalesTimelineNoteType.RECORD },
            lastContactedDate = card.notes.firstOrNull()?.noteDate,
            scheduledNote = scheduledNote?.let {
                AdminSalesBoardScheduledNoteResult(it.requiredId(), it.noteDate, it.content, overdue = it.noteDate.isBefore(today))
            },
            stageEnteredDate = stageEnteredDate,
            contract = contractResultOf(card, today),
            registeredAt = card.registeredAt,
        )
    }

    private fun contractResultOf(card: SalesBoardCardDto, today: LocalDate): AdminSalesBoardContractResult? {
        val contract = card.contracts.firstOrNull { it.status != AdvertisementContractStatus.REJECTED } ?: return null
        val products = card.productsByContract[contract.contractId].orEmpty()
        return AdminSalesBoardContractResult(
            contractId = contract.contractId,
            recruitmentTitle = contract.recruitmentTitle,
            status = contract.status,
            source = contract.source,
            amount = contract.paymentAmount ?: contract.budgetAmount,
            amountConfirmed = contract.paymentAmount != null,
            startDate = products.mapNotNull { it.startDate }.minOrNull(),
            endDate = products.mapNotNull { it.endDate }.maxOrNull(),
            productCount = products.size,
            endedProductCount = products.count { it.endDate?.isBefore(today) == true },
        )
    }

    private fun refOf(card: SalesBoardCardDto) = AdminSalesBoardCardRefResult(
        targetType = card.targetType,
        id = card.targetId,
        companyName = card.companyName,
        name = card.name,
        stage = card.stage,
    )

    private companion object {
        const val MAX_CALENDAR_DAYS = 62L
        val CALENDAR_NOTE_TYPES = setOf(SalesTimelineNoteType.SCHEDULED, SalesTimelineNoteType.STAGE_CHANGE)
    }
}
