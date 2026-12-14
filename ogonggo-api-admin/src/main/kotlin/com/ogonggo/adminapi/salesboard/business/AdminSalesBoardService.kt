package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadStageManager
import com.ogonggo.adminapi.salesboard.implement.SalesBoardCardReader
import com.ogonggo.adminapi.salesboard.implement.dto.SalesBoardCardDto
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salestimelinenote.business.requiredId
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.implement.SalesBoardTableManager
import com.ogonggo.core.salesboardtable.implement.SalesBoardTableReader
import com.ogonggo.core.saleslead.domain.SalesLeadContractMatcher
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 세일즈 보드(칸반·목록·캘린더, 2026-12-05, LC-3684). 카드 하나가 리드나 고객사 담당자 한 명이다.
 * 칸은 단계 옵션이고 리드·고객사 모두 자기 단계 칸에 놓인다(2026-12-07, LC-3705). 칸을 옮겨도 구분은 바뀌지 않는다.
 * 카드는 저장하지 않고 리드·고객사 행·타임라인 메모·광고 계약을 읽어 조회할 때 묶는다.
 */
@Service
class AdminSalesBoardService(
    private val salesBoardCardReader: SalesBoardCardReader,
    private val salesLeadStageManager: SalesLeadStageManager,
    private val salesOptionReader: SalesOptionReader,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val salesBoardTableReader: SalesBoardTableReader,
    private val salesBoardTableManager: SalesBoardTableManager,
    private val clock: Clock,
) {

    /** 칸반·목록. 마지막 컨택일이 늦은 순(없으면 뒤), 같으면 등록 역순이다. */
    fun getBoard(condition: AdminSalesBoardSearchCondition): AdminSalesBoardResult {
        val today = LocalDate.now(clock)
        val cards = cardsOf(condition)
        val options = salesOptionReader.readAll()
        val optionNames = AdminSalesOptionNames(options)
        val managerNames = salesTimelineNoteResultReader.readAdminNames(cards.mapNotNull { it.managerUserId })
        val results = cards.map { cardResultOf(it, optionNames, managerNames, today) }
            .sortedWith(
                compareByDescending<AdminSalesBoardCardResult, LocalDate?>(nullsFirst()) { it.lastContactedDate }
                    .thenByDescending { it.registeredAt },
            )
        return AdminSalesBoardResult(
            total = results.size,
            columns = options.filter { it.kind == SalesOptionKind.STAGE }.map { option ->
                val stageOptionId = checkNotNull(option.id)
                val inColumn = results.filter { it.stage.id == stageOptionId }
                AdminSalesBoardColumnResult(
                    stageOptionId = stageOptionId,
                    name = option.name,
                    fixedFirst = option.fixedFirst,
                    count = inColumn.size,
                    amount = inColumn.sumOf { (it.contract?.amount ?: 0).toLong() },
                )
            },
            cards = results,
        )
    }

    /** 목록 표의 팀 공용 표 문서(속성 정의와 뷰 설정). 저장한 적이 없으면 빈 문서다(2026-12-08, LC-3712). */
    fun getTable(): AdminSalesBoardTableResult = AdminSalesBoardTableResult.from(salesBoardTableReader.read())

    /**
     * 표 문서를 통째로 바꾼다. 마지막 저장이 이긴다. 속성을 지우거나 타입을 바꿔도 행에 남은 값은 지우지 않는다.
     * 규칙을 어기면 400 `BAD_REQUEST`이고 message가 `[properties[0].name]`처럼 칸을 알린다.
     */
    @Transactional
    fun replaceTable(properties: List<SalesBoardTableProperty>, view: Map<String, Any?>) {
        salesBoardTableManager.replace(properties, view) { field, reason -> throw InvalidRequestFieldException(field, reason) }
    }

    /** 카드 한 장. 칸을 옮긴 뒤 다시 읽을 때 쓴다. */
    fun getCard(salesLeadId: Long): AdminSalesBoardCardResult {
        val card = salesBoardCardReader.read(salesLeadId)
        return cardResultOf(
            card,
            readOptionNames(),
            salesTimelineNoteResultReader.readAdminNames(listOfNotNull(card.managerUserId)),
            LocalDate.now(clock),
        )
    }

    /**
     * 카드를 단계 옵션 칸으로 옮기고 상태변경 메모를 남긴다. 리드·고객사 모두 같고 구분은 바뀌지 않는다.
     * 같은 칸이면 아무것도 하지 않는다. 없거나 지웠거나 단계가 아닌 옵션이면 400 `SALES_OPTION_UNAVAILABLE`이다.
     */
    @Transactional
    fun moveCard(salesLeadId: Long, adminUserId: Long, stageOptionId: Long, content: String?) {
        salesLeadStageManager.change(salesLeadId, adminUserId, stageOptionId, content)
    }

    /**
     * [from]부터 [to]까지(당일 포함)의 예정·상태변경 메모와 광고 기간. 칸반과 같은 필터를 건다. 기간은 62일까지다.
     * 광고 기간은 대표 계약과 달리 두 경로(광고 신청·비즈니스 공고 등록)의 반려가 아닌 계약을 모두 본다.
     */
    fun getCalendar(from: LocalDate, to: LocalDate, condition: AdminSalesBoardSearchCondition): AdminSalesBoardCalendarResult {
        if (to.isBefore(from)) throw InvalidRequestFieldException("to", "from보다 앞일 수 없습니다.")
        if (ChronoUnit.DAYS.between(from, to) >= MAX_CALENDAR_DAYS) {
            throw InvalidRequestFieldException("to", "기간은 ${MAX_CALENDAR_DAYS}일까지 조회할 수 있습니다.")
        }
        val today = LocalDate.now(clock)
        val cards = cardsOf(condition)
        val optionNames = readOptionNames()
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
                        card = refOf(card, optionNames),
                        salesDealId = note.salesDealId,
                        salesDealName = note.salesDealName,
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
                        contractName = contract.contractName,
                        recruitmentTitle = contract.recruitmentTitle,
                        contractStatus = contract.status,
                        startDate = start,
                        endDate = end,
                        card = refOf(card, optionNames),
                    )
                }
            }
        }.sortedWith(compareBy<AdminSalesBoardAdvertisementPeriodResult> { it.startDate }.thenBy { it.contractProductId })
        return AdminSalesBoardCalendarResult(notes = notes, advertisementPeriods = periods)
    }

    private fun cardsOf(condition: AdminSalesBoardSearchCondition): List<SalesBoardCardDto> {
        val keyword = condition.keyword?.trim()?.takeIf { it.isNotEmpty() }
        return salesBoardCardReader.readAll()
            .filter { condition.stageOptionId == null || it.stageOptionId == condition.stageOptionId }
            .filter { condition.kind == null || it.kind == condition.kind }
            .filter { condition.sourceOptionId == null || it.sourceOptionId == condition.sourceOptionId }
            .filter { condition.categoryOptionId == null || it.categoryOptionId == condition.categoryOptionId }
            .filter { condition.managerUserId == null || it.managerUserId == condition.managerUserId }
            .filter { card ->
                keyword == null || listOfNotNull(card.companyName, card.name).any { it.contains(keyword, ignoreCase = true) }
            }
            .filter { card ->
                val quarter = condition.quarter ?: return@filter true
                quarter.contains(card.registeredAt.toLocalDate()) || card.notes.any { quarter.contains(it.noteDate) }
            }
    }

    private fun cardResultOf(
        card: SalesBoardCardDto,
        optionNames: AdminSalesOptionNames,
        managerNames: Map<Long, String?>,
        today: LocalDate,
    ): AdminSalesBoardCardResult {
        val stage = optionNames.ref(SalesOptionKind.STAGE, card.stageOptionId)
        val scheduled = card.notes.filter { it.noteType == SalesTimelineNoteType.SCHEDULED }
        val upcoming = scheduled.filter { !it.noteDate.isBefore(today) }.minWithOrNull(compareBy({ it.noteDate }, { it.id }))
        val scheduledNote = upcoming ?: scheduled.firstOrNull()
        val stageEnteredDate = card.notes
            .firstOrNull { it.noteType == SalesTimelineNoteType.STAGE_CHANGE && it.toStage == stage.name }
            ?.noteDate
            ?: card.registeredAt.toLocalDate()
        return AdminSalesBoardCardResult(
            kind = card.kind,
            id = card.salesLeadId,
            companyName = card.companyName,
            name = card.name,
            title = card.title,
            stage = stage,
            source = optionNames.refOrNull(SalesOptionKind.SOURCE, card.sourceOptionId),
            category = optionNames.refOrNull(SalesOptionKind.CATEGORY, card.categoryOptionId),
            manager = card.managerUserId?.let { AdminSalesBoardManagerResult(it, managerNames[it]) },
            memberLinked = card.memberLinked,
            latestNote = card.notes.firstOrNull()?.let {
                AdminSalesBoardNoteResult(it.requiredId(), it.noteType, it.noteDate, it.content, it.salesDealId, it.salesDealName)
            },
            recordCount = card.notes.count { it.noteType == SalesTimelineNoteType.RECORD },
            lastContactedDate = card.notes.firstOrNull()?.noteDate,
            scheduledNote = scheduledNote?.let {
                AdminSalesBoardScheduledNoteResult(
                    it.requiredId(),
                    it.noteDate,
                    it.content,
                    overdue = it.noteDate.isBefore(today),
                    salesDealId = it.salesDealId,
                    salesDealName = it.salesDealName,
                )
            },
            stageEnteredDate = stageEnteredDate,
            contract = contractResultOf(card, today),
            registeredAt = card.registeredAt,
            customFields = card.customFields,
        )
    }

    /** 대표 계약. 유료 계약(광고 신청·어드민 등록) 중 반려가 아닌 가장 최근 계약이고, 칸 금액도 이 계약으로 센다. */
    private fun contractResultOf(card: SalesBoardCardDto, today: LocalDate): AdminSalesBoardContractResult? {
        val contract = card.contracts.firstOrNull {
            it.source in SalesLeadContractMatcher.DEAL_SOURCES && it.status != AdvertisementContractStatus.REJECTED
        } ?: return null
        val products = card.productsByContract[contract.contractId].orEmpty()
        return AdminSalesBoardContractResult(
            contractId = contract.contractId,
            contractName = contract.contractName,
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

    private fun refOf(card: SalesBoardCardDto, optionNames: AdminSalesOptionNames) = AdminSalesBoardCardRefResult(
        id = card.salesLeadId,
        kind = card.kind,
        companyName = card.companyName,
        name = card.name,
        stage = optionNames.ref(SalesOptionKind.STAGE, card.stageOptionId),
    )

    private fun readOptionNames(): AdminSalesOptionNames = AdminSalesOptionNames(salesOptionReader.readAll())

    private companion object {
        const val MAX_CALENDAR_DAYS = 62L
        val CALENDAR_NOTE_TYPES = setOf(SalesTimelineNoteType.SCHEDULED, SalesTimelineNoteType.STAGE_CHANGE)
    }
}
