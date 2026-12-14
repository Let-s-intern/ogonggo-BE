package com.ogonggo.adminapi.salesdeal.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.error.InvalidRequestFieldsException
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardTableResult
import com.ogonggo.adminapi.salesdeal.implement.SalesDealChangeNoteAppender
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.salesdeal.domain.SalesDealTable
import com.ogonggo.core.salesdeal.implement.SalesDealAppender
import com.ogonggo.core.salesdeal.implement.SalesDealManager
import com.ogonggo.core.salesdeal.implement.SalesDealOptionManager
import com.ogonggo.core.salesdeal.implement.SalesDealOptionReader
import com.ogonggo.core.salesdeal.implement.SalesDealReader
import com.ogonggo.core.salesdeal.implement.SalesDealTableManager
import com.ogonggo.core.salesdeal.implement.SalesDealTableReader
import com.ogonggo.core.salesdeal.implement.dto.SalesDealAppendDto
import com.ogonggo.core.salesdeal.implement.dto.SalesDealFieldsDto
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.implement.UserReader
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 세일즈 딜의 관리자 콘솔 유스케이스다(2026-12-09, LC-3721). 딜은 리드·고객사 행 하나에 여럿 붙고 결제 하나를 가진다.
 * 만들기·고치기·지우기는 그 딜의 리드 타임라인에 딜 변경 메모를 남긴다([SalesDealChangeNoteAppender]).
 * 지운 리드·고객사에 붙은 딜은 목록에서 빠지고, 고치면 404 `SALES_LEAD_NOT_FOUND`다.
 */
@Service
class AdminSalesDealService(
    private val salesDealReader: SalesDealReader,
    private val salesDealAppender: SalesDealAppender,
    private val salesDealManager: SalesDealManager,
    private val salesDealOptionReader: SalesDealOptionReader,
    private val salesDealOptionManager: SalesDealOptionManager,
    private val salesDealTableReader: SalesDealTableReader,
    private val salesDealTableManager: SalesDealTableManager,
    private val salesDealChangeNoteAppender: SalesDealChangeNoteAppender,
    private val salesLeadReader: SalesLeadReader,
    private val salesOptionReader: SalesOptionReader,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val userReader: UserReader,
    private val advertisementContractReader: AdvertisementContractReader,
    private val clock: Clock,
) {

    /** 지우지 않은 딜 전부를 등록 순으로 준다. 지운 리드·고객사에 붙은 딜은 뺀다. 거르기는 화면이 한다. */
    fun getDeals(): AdminSalesDealListResult {
        val salesLeads = salesLeadReader.readAllActive().associateBy { checkNotNull(it.id) }
        val deals = salesDealReader.readAll().filter { it.salesLeadId in salesLeads }
        return AdminSalesDealListResult(results(deals, salesLeads))
    }

    /** 만들기·고치기가 커밋된 뒤 다시 읽는다. 지운 딜이면 404 `SALES_DEAL_NOT_FOUND`, 지운 리드면 404 `SALES_LEAD_NOT_FOUND`다. */
    fun getDeal(salesDealId: Long): AdminSalesDealResult {
        val deal = salesDealReader.read(salesDealId)
        val salesLead = salesLeadReader.read(deal.salesLeadId)
        return results(listOf(deal), mapOf(deal.salesLeadId to salesLead)).single()
    }

    /**
     * 딜을 만들고 `딜 '<이름>' 만듦` 메모를 남긴다. 칸 검사(단계·담당자·기간·사용자 속성)를 먼저 하고 처음 어긴 칸을 400으로 알린다.
     * 그다음 리드가 없거나 지웠으면 404 `SALES_LEAD_NOT_FOUND`다.
     */
    @Transactional
    fun createDeal(adminUserId: Long, command: AdminSalesDealCreateCommand): Long {
        val rules = readRules(listOfNotNull(command.managerUserId))
        rules.problemsOf(command).firstOrNull()?.let { (field, reason) -> throw InvalidRequestFieldException(field, reason) }
        salesLeadReader.read(command.salesLeadId)
        val deal = salesDealAppender.append(rules.appendDtoOf(command))
        salesDealChangeNoteAppender.appendCreated(deal, adminUserId)
        return deal.requiredId()
    }

    /**
     * 보낸 칸만 바꾸고 결제는 칸끼리 합친다. 바뀐 칸이 있으면 딜 변경 메모를 남기고, 리드를 바꿨으면 옛 리드와 새 리드 둘 다에 남긴다.
     * 칸 검사 뒤에 바꾼 뒤의 리드(바꾸지 않으면 지금 리드)가 없거나 지웠으면 404 `SALES_LEAD_NOT_FOUND`다.
     */
    @Transactional
    fun updateDeal(adminUserId: Long, salesDealId: Long, command: AdminSalesDealUpdateCommand) {
        val deal = salesDealReader.readForUpdate(salesDealId)
        val before = deal.state()
        val fields = SalesDealFieldsDto(
            salesLeadId = command.salesLeadId ?: deal.salesLeadId,
            name = command.name ?: deal.name,
            stageId = command.stageId ?: deal.stageId,
            periodStartDate = command.periodStartDate.orCurrent(deal.periodStartDate),
            periodEndDate = command.periodEndDate.orCurrent(deal.periodEndDate),
            managerUserId = command.managerUserId.orCurrent(deal.managerUserId),
            memo = command.memo.orCurrent(deal.memo),
            legacyId = command.legacyId.orCurrent(deal.legacyId),
            paymentAmount = command.paymentAmount.orCurrent(deal.paymentAmount),
            paid = command.paid ?: deal.paid,
            paidDate = command.paidDate.orCurrent(deal.paidDate),
        )
        val rules = readRules(listOfNotNull(command.managerUserId?.value))
        rules.problemsOf(
            stageId = command.stageId,
            managerUserId = command.managerUserId?.value,
            periodStartDate = fields.periodStartDate,
            periodEndDate = fields.periodEndDate,
            missingLead = false,
            customFields = emptyMap(),
        ).firstOrNull()?.let { (field, reason) -> throw InvalidRequestFieldException(field, reason) }
        salesLeadReader.read(fields.salesLeadId)
        salesDealManager.replace(deal, fields)
        salesDealChangeNoteAppender.appendChanged(before, deal, adminUserId)
    }

    /**
     * 딜 표의 사용자 속성 값을 합치고 합친 뒤의 값 전부를 준다. 리드의 사용자 속성과 같은 규칙이다(`[values.c_priority]`).
     * 바뀐 값이 있으면 딜 변경 메모를 남긴다.
     */
    @Transactional
    fun mergeCustomFields(adminUserId: Long, salesDealId: Long, values: Map<String, Any?>): AdminSalesDealCustomFieldsResult {
        val deal = salesDealReader.readForUpdate(salesDealId)
        salesLeadReader.read(deal.salesLeadId)
        salesDealTableReader.read().validateCustomFieldValues(values) { field, reason ->
            throw InvalidRequestFieldException(field, reason)
        }
        val before = deal.state()
        salesDealManager.mergeCustomFields(deal, values)
        salesDealChangeNoteAppender.appendChanged(before, deal, adminUserId)
        return AdminSalesDealCustomFieldsResult(deal.requiredId(), deal.customFields)
    }

    /**
     * 딜에 광고 계약을 연결하고 `광고 계약: 없음 → #12 회사명 · 계약 이름` 메모를 남긴다(2026-12-11, LC-3730). 같은 계약이면 그대로 성공한다.
     * 같은 계약을 두 딜에 동시에 붙이지 못하게 계약 행을 잠근 뒤 연결한다. 없는 계약은 404 `ADVERTISEMENT_CONTRACT_NOT_FOUND`,
     * 지우지 않은 다른 딜에 붙은 계약은 409 `ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL`, 다른 계약이 붙은 딜은
     * 409 `SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED`다.
     */
    @Transactional
    fun linkAdvertisementContract(adminUserId: Long, salesDealId: Long, advertisementContractId: Long) {
        val deal = salesDealReader.readForUpdate(salesDealId)
        salesLeadReader.read(deal.salesLeadId)
        advertisementContractReader.readForUpdate(advertisementContractId)
        val before = deal.state()
        salesDealManager.linkAdvertisementContract(deal, advertisementContractId)
        salesDealChangeNoteAppender.appendChanged(before, deal, adminUserId)
    }

    /** 딜의 광고 계약 연결을 풀고 메모를 남긴다. 계약은 그대로 남는다. 연결이 없으면 메모 없이 성공한다. */
    @Transactional
    fun unlinkAdvertisementContract(adminUserId: Long, salesDealId: Long) {
        val deal = salesDealReader.readForUpdate(salesDealId)
        salesLeadReader.read(deal.salesLeadId)
        val before = deal.state()
        salesDealManager.unlinkAdvertisementContract(deal)
        salesDealChangeNoteAppender.appendChanged(before, deal, adminUserId)
    }

    /** 소프트 삭제하고 `딜 '<이름>' 지움` 메모를 남긴다. 이미 지운 딜은 아무것도 하지 않고 성공한다. 처음부터 없던 딜은 404다. */
    @Transactional
    fun deleteDeal(adminUserId: Long, salesDealId: Long) {
        val deal = salesDealReader.readForDelete(salesDealId)
        if (deal.deletedAt != null) return
        delete(deal, adminUserId, LocalDateTime.now(clock))
    }

    /** 여러 건을 한 건 삭제와 같이 지운다. 없거나 이미 지운 식별자는 건너뛰어 센다. 같은 식별자는 한 번만 센다. */
    @Transactional
    fun deleteDeals(adminUserId: Long, salesDealIds: List<Long>): AdminSalesDealBulkDeleteResult {
        val ids = salesDealIds.distinct()
        val now = LocalDateTime.now(clock)
        val deleted = salesDealReader.readAllForDelete(ids)
            .filter { it.deletedAt == null }
            .onEach { delete(it, adminUserId, now) }
        return AdminSalesDealBulkDeleteResult(deletedCount = deleted.size, skippedCount = ids.size - deleted.size)
    }

    /** 딜 단계 선택지. 저장한 적이 없으면 시작 값 8개(시작 전 ~ Fail)다. */
    fun getStages(): List<SalesDealStage> = salesDealOptionReader.read().stages

    /**
     * 단계 목록을 통째로 바꾼다. 규칙을 어기면 400 `BAD_REQUEST`(`[stages[0].name]`), 지우지 않은 딜이 쓰는 단계를 빼면
     * 400 `SALES_DEAL_STAGE_IN_USE`다. 이름을 바꿔도 딜은 단계 id를 가지므로 그대로다.
     */
    @Transactional
    fun replaceStages(stages: List<SalesDealStage>) {
        salesDealOptionManager.replace(stages) { field, reason -> throw InvalidRequestFieldException(field, reason) }
    }

    /** 딜 표의 팀 공용 표 문서. 저장한 적이 없으면 빈 문서다. 리드 표 문서와 모양이 같다. */
    fun getTable(): AdminSalesBoardTableResult = salesDealTableReader.read().let { AdminSalesBoardTableResult(it.properties, it.viewSettings) }

    /** 딜 표 문서를 통째로 바꾼다. 규칙은 리드 표 문서와 같다(`[properties[0].name]`). 딜에 남은 값은 지우지 않는다. */
    @Transactional
    fun replaceTable(properties: List<SalesBoardTableProperty>, view: Map<String, Any?>) {
        salesDealTableManager.replace(properties, view) { field, reason -> throw InvalidRequestFieldException(field, reason) }
    }

    /**
     * CSV 가져오기. 행마다 만들기와 같은 검사를 하고, 한 행이라도 틀리면 아무것도 만들지 않고 모든 문제를 행 순서대로
     * `[rows[3].stageId] ...` 한 줄씩 400으로 알린다. 없거나 지운 리드는 404가 아니라 그 행의 문제(`[rows[0].salesLeadId]`)다.
     * 옛 딜 id가 지우지 않은 딜에 이미 있거나 앞 행과 겹치는 행은 건너뛴다. 옛 데이터 이전이라 딜 변경 메모는 남기지 않는다.
     */
    @Transactional
    fun importDeals(rows: List<AdminSalesDealCreateCommand>): AdminSalesDealImportResult {
        val rules = readRules(rows.mapNotNull { it.managerUserId })
        val activeLeadIds = salesLeadReader.readAllActive().mapNotNull { it.id }.toSet()
        val problems = rows.flatMapIndexed { index, row ->
            rules.problemsOf(row, missingLead = row.salesLeadId !in activeLeadIds).map { (field, reason) -> "rows[$index].$field" to reason }
        }
        if (problems.isNotEmpty()) throw InvalidRequestFieldsException(problems)

        val legacyIds = salesDealReader.readExistingLegacyIds(rows.mapNotNull { it.legacyId }).toMutableSet()
        val skippedLegacyIds = mutableListOf<String>()
        val toAppend = rows.filter { row ->
            val legacyId = row.legacyId ?: return@filter true
            legacyIds.add(legacyId).also { added -> if (!added) skippedLegacyIds += legacyId }
        }
        salesDealAppender.appendAll(toAppend.map(rules::appendDtoOf))
        return AdminSalesDealImportResult(
            createdCount = toAppend.size,
            skippedCount = skippedLegacyIds.size,
            skippedLegacyIds = skippedLegacyIds,
        )
    }

    private fun delete(deal: SalesDeal, adminUserId: Long, now: LocalDateTime) {
        salesDealManager.delete(deal, now)
        salesDealChangeNoteAppender.appendDeleted(deal, adminUserId)
    }

    private fun results(deals: List<SalesDeal>, salesLeads: Map<Long, SalesLead>): List<AdminSalesDealResult> {
        val managerNames = salesTimelineNoteResultReader.readAdminNames(
            deals.mapNotNull { it.managerUserId } + deals.mapNotNull { salesLeads[it.salesLeadId]?.managerUserId },
        )
        val optionNames = AdminSalesOptionNames(salesOptionReader.readAll())
        val contracts = advertisementContractReader.readAllByIds(deals.mapNotNull { it.advertisementContractId })
        return deals.map { AdminSalesDealResult.from(it, salesLeads.getValue(it.salesLeadId), managerNames, optionNames, contracts) }
    }

    private fun readRules(managerUserIds: Collection<Long>): DealRules = DealRules(
        stages = salesDealOptionReader.read().stages,
        table = salesDealTableReader.read(),
        adminUserIds = userReader.readRoles(managerUserIds).filterValues { it == UserRole.ADMIN }.keys,
    )

    /** 딜 칸 검사에 드는 값. 한 요청에서 한 번 읽어 여러 행(CSV 가져오기)에 쓴다. */
    private class DealRules(
        val stages: List<SalesDealStage>,
        val table: SalesDealTable,
        val adminUserIds: Set<Long>,
    ) {
        /** [missingLead]는 가져오기에서 리드가 없거나 지웠는지다. 만들기는 칸 검사 뒤에 리드를 읽어 404로 알린다. */
        fun problemsOf(command: AdminSalesDealCreateCommand, missingLead: Boolean = false): List<Pair<String, String>> = problemsOf(
            stageId = command.stageId,
            managerUserId = command.managerUserId,
            periodStartDate = command.periodStartDate,
            periodEndDate = command.periodEndDate,
            missingLead = missingLead,
            customFields = command.customFields,
        )

        /** 어긴 칸과 이유를 단계·담당자·기간·리드·사용자 속성 순으로 모두 준다. 넘기지 않은(null) 단계·담당자는 보지 않는다. */
        fun problemsOf(
            stageId: String?,
            managerUserId: Long?,
            periodStartDate: LocalDate?,
            periodEndDate: LocalDate?,
            missingLead: Boolean,
            customFields: Map<String, Any?>,
        ): List<Pair<String, String>> = listOfNotNull(
            stageId?.takeIf { id -> stages.none { it.id == id } }?.let { "stageId" to "${it}는 고를 수 없는 값입니다." },
            managerUserId?.takeIf { it !in adminUserIds }?.let { "managerUserId" to "관리자 회원이 아닙니다." },
            if (SalesDeal.isPeriodOrdered(periodStartDate, periodEndDate)) null else "periodEndDate" to PERIOD_REVERSED,
            if (missingLead) "salesLeadId" to "없는 리드·고객사입니다." else null,
            customFieldProblemOf(customFields),
        )

        fun appendDtoOf(command: AdminSalesDealCreateCommand) = SalesDealAppendDto(
            fields = SalesDealFieldsDto(
                salesLeadId = command.salesLeadId,
                name = command.name,
                stageId = command.stageId ?: stages.first().id,
                periodStartDate = command.periodStartDate,
                periodEndDate = command.periodEndDate,
                managerUserId = command.managerUserId,
                memo = command.memo,
                legacyId = command.legacyId,
                paymentAmount = command.paymentAmount,
                paid = command.paid,
                paidDate = command.paidDate,
            ),
            customFields = command.customFields.mapNotNull { (key, value) -> value?.let { key to it } }.toMap(),
        )

        /** 표 문서 검사는 처음 어긴 값 하나를 `values.<키>`로 알린다. 만들기 본문의 칸 이름(`customFields.<키>`)으로 바꾼다. */
        private fun customFieldProblemOf(values: Map<String, Any?>): Pair<String, String>? = try {
            table.validateCustomFieldValues(values) { field, reason -> throw InvalidCustomField(field, reason) }
            null
        } catch (exception: InvalidCustomField) {
            "customFields.${exception.field.removePrefix("values.")}" to exception.reason
        }
    }

    private class InvalidCustomField(val field: String, val reason: String) : RuntimeException(reason)

    private companion object {
        const val PERIOD_REVERSED = "기간 종료일은 시작일보다 앞일 수 없습니다."
    }
}

private fun <T> Sent<T>?.orCurrent(current: T): T = if (this == null) current else value
