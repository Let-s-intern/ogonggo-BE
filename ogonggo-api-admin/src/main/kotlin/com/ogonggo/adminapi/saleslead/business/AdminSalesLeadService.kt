package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCustomerFields
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.customer.implement.CustomerAppender
import com.ogonggo.core.customer.implement.CustomerManager
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.SalesLeadAppender
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberLinkManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportNoteDto
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteManager
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserReader
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminSalesLeadService(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val salesLeadMemberLinkManager: SalesLeadMemberLinkManager,
    private val salesLeadCsvParser: SalesLeadCsvParser,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteManager: SalesTimelineNoteManager,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val customerReader: CustomerReader,
    private val customerAppender: CustomerAppender,
    private val customerManager: CustomerManager,
    private val userReader: UserReader,
    private val clock: Clock,
) {

    fun getSalesLeads(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): AdminSalesLeadPageResult {
        val result = salesLeadReader.readManagementPage(condition, page, size)
        val ids = result.salesLeads.map { it.requiredId() }
        val lastDates = salesTimelineNoteReader.readLastNoteDates(SalesTimelineNoteTargetType.SALES_LEAD, ids)
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(SalesTimelineNoteTargetType.SALES_LEAD, ids, LocalDate.now(clock))
        val managerNames = salesTimelineNoteResultReader.readAdminNames(result.salesLeads.mapNotNull { it.managerUserId })
        return AdminSalesLeadPageResult(
            items = result.salesLeads.map {
                AdminSalesLeadSummary.from(
                    salesLead = it,
                    managerNames = managerNames,
                    lastContactedDate = lastDates[it.requiredId()],
                    nextScheduledNote = nextScheduled[it.requiredId()]?.let(AdminSalesScheduledNoteResult::from),
                    memberStatus = result.memberStatuses.getValue(it.requiredId()),
                )
            },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    fun getStageCounts(): AdminSalesLeadStageCountResult {
        val counts = salesLeadReader.countByStage()
        return AdminSalesLeadStageCountResult(total = counts.values.sum(), counts = counts)
    }

    /** 세일즈 상세 모달. 타임라인·광고 계약·회원 연결을 함께 싣는다. 고객사로 보낸 리드는 404다. */
    fun getSalesLead(salesLeadId: Long): AdminSalesLeadResult {
        val salesLead = salesLeadReader.read(salesLeadId)
        val memberMatch = salesLeadMemberReader.readMatch(salesLead)
        val notes = salesTimelineNoteResultReader.readAll(SalesTimelineNoteTargetType.SALES_LEAD, salesLeadId)
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(
            SalesTimelineNoteTargetType.SALES_LEAD,
            listOf(salesLeadId),
            LocalDate.now(clock),
        )[salesLeadId]
        val email = SalesLeadCustomerFields.emailOf(salesLead)
        val contracts = customerReader.readPersonContracts(email, memberMatch.linkedMember?.userId)
        return AdminSalesLeadResult(
            summary = AdminSalesLeadSummary.from(
                salesLead = salesLead,
                managerNames = salesTimelineNoteResultReader.readAdminNames(listOfNotNull(salesLead.managerUserId)),
                lastContactedDate = notes.maxOfOrNull { it.date },
                nextScheduledNote = nextScheduled?.let(AdminSalesScheduledNoteResult::from),
                memberStatus = memberMatch.status,
            ),
            email = email,
            phone = SalesLeadCustomerFields.phoneOf(salesLead),
            memo = salesLead.memo,
            timelineNotes = notes,
            advertisementContracts = contracts.map(AdminSalesLeadContractResult::from),
            linkedMember = memberMatch.linkedMember?.let(AdminSalesLeadMemberResult::from),
            memberCandidates = memberMatch.candidates.map(AdminSalesLeadMemberCandidateResult::from),
            companyCandidates = memberMatch.companyCandidates.map(AdminSalesLeadMemberCandidateResult::from),
        )
    }

    fun getMemberCandidateCounts(): AdminSalesLeadMemberCandidateCountResult {
        val statuses = salesLeadMemberReader.readAllStatuses().values
        return AdminSalesLeadMemberCandidateCountResult(
            candidate = statuses.count { it == SalesLeadMemberStatus.CANDIDATE },
            companyCandidate = statuses.count { it == SalesLeadMemberStatus.COMPANY_CANDIDATE },
        )
    }

    /** 후보에서 고르거나 직접 검색한 기업 회원과 잇는다. 다른 회원과 이어져 있으면 바꾼다. */
    @Transactional
    fun linkMember(salesLeadId: Long, userId: Long) {
        salesLeadReader.readForUpdate(salesLeadId)
        validateCompanyMember(userId)
        salesLeadMemberLinkManager.link(salesLeadId, userId)
    }

    @Transactional
    fun unlinkMember(salesLeadId: Long) {
        salesLeadReader.readForUpdate(salesLeadId)
        salesLeadMemberLinkManager.unlink(salesLeadId)
    }

    /** 후보 카드의 "아님". 이 리드의 후보와 배너 숫자에서 회원을 뺀다. */
    @Transactional
    fun dismissMemberCandidate(salesLeadId: Long, userId: Long) {
        salesLeadReader.readForUpdate(salesLeadId)
        validateCompanyMember(userId)
        salesLeadMemberLinkManager.dismiss(salesLeadId, userId)
    }

    @Transactional
    fun createSalesLead(fields: SalesLeadFieldsDto, stage: SalesLeadStage): Long {
        validateManager(fields.managerUserId)
        return salesLeadAppender.append(fields, stage).requiredId()
    }

    /** 단계는 바꾸지 않는다. 단계는 [changeStage]로 바꿔 상태변경 메모를 남긴다. */
    @Transactional
    fun replaceSalesLead(salesLeadId: Long, fields: SalesLeadFieldsDto) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        validateManager(fields.managerUserId)
        salesLeadManager.replace(salesLead, fields)
    }

    /** 단계를 바꾸고 오늘 날짜의 상태변경 메모를 남긴다. 같은 단계면 아무것도 하지 않는다. */
    @Transactional
    fun changeStage(salesLeadId: Long, adminUserId: Long, stage: SalesLeadStage, content: String?) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        if (salesLead.stage == stage) return
        val previous = salesLeadManager.changeStage(salesLead, stage)
        salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetType = SalesTimelineNoteTargetType.SALES_LEAD,
                targetId = salesLeadId,
                noteType = SalesTimelineNoteType.STAGE_CHANGE,
                noteDate = LocalDate.now(clock),
                channels = emptySet(),
                content = content,
                authorUserId = adminUserId,
                fromStage = previous.name,
                toStage = stage.name,
            ),
        )
    }

    /**
     * 리드를 고객사로 보내고 새 고객사 식별자를 돌려준다(2026-12-05, LC-3704).
     * 고객사를 새로 만들고 타임라인 메모와 회원 연결을 옮긴다. 리드는 그 뒤로 리드 목록·조회에서 빠진다.
     * 같은 사람이 이미 고객사에 있어도 합치지 않는다.
     */
    @Transactional
    fun convertToCustomer(salesLeadId: Long): Long {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        val customerId = checkNotNull(customerAppender.append(SalesLeadCustomerFields.of(salesLead)).id)
        salesLeadManager.convert(salesLead, customerId)
        salesTimelineNoteManager.moveAll(
            SalesTimelineNoteTargetType.SALES_LEAD,
            salesLeadId,
            SalesTimelineNoteTargetType.CUSTOMER,
            customerId,
        )
        salesLeadMemberReader.readLinkedUserId(salesLeadId)?.let { customerManager.linkMember(customerId, it) }
        return customerId
    }

    @Transactional
    fun deleteSalesLead(salesLeadId: Long) {
        salesLeadManager.delete(salesLeadReader.readForDelete(salesLeadId), LocalDateTime.now(clock))
    }

    /**
     * CSV를 읽어 리드를 한꺼번에 넣는다. 한 행이라도 잘못되면 아무것도 넣지 않고 모든 문제를 `[file]` 400으로 알린다.
     * 연락처가 같은 리드가 이미 있거나 파일 앞 행과 연락처가 같으면 그 행은 건너뛴다(대소문자 무시). 연락처가 없는 행은 그대로 넣는다.
     * 행의 컨택 기록은 기록 메모로, 다음 액션은 예정 메모로 넣는다. 작성자는 올린 관리자다.
     */
    @Transactional
    fun importCsv(adminUserId: Long, bytes: ByteArray): AdminSalesLeadCsvImportResult {
        val parsed = salesLeadCsvParser.parse(bytes)
        if (parsed.errors.isNotEmpty()) {
            throw InvalidRequestFieldException("file", parsed.errors.summarize())
        }

        val existing = salesLeadReader.readExistingContacts(parsed.rows.mapNotNull { it.fields.contact })
        val seen = existing.toMutableSet()
        val toAppend = mutableListOf<SalesLeadImportDto>()
        parsed.rows.forEach { row ->
            val contact = row.fields.contact?.lowercase()
            if (contact == null || seen.add(contact)) {
                toAppend += row
            }
        }
        val salesLeads = salesLeadAppender.appendAll(toAppend.map { it.fields to it.stage })
        val notes = salesLeads.zip(toAppend).flatMap { (salesLead, row) ->
            listOfNotNull(
                row.record?.toNote(salesLead, SalesTimelineNoteType.RECORD, adminUserId),
                row.scheduled?.toNote(salesLead, SalesTimelineNoteType.SCHEDULED, adminUserId),
            )
        }
        salesTimelineNoteAppender.appendAll(notes)
        return AdminSalesLeadCsvImportResult(createdCount = toAppend.size, skippedCount = parsed.rows.size - toAppend.size)
    }

    private fun SalesLeadImportNoteDto.toNote(salesLead: SalesLead, type: SalesTimelineNoteType, adminUserId: Long) =
        SalesTimelineNoteAppendDto(
            targetType = SalesTimelineNoteTargetType.SALES_LEAD,
            targetId = salesLead.requiredId(),
            noteType = type,
            noteDate = date,
            channels = emptySet(),
            content = content,
            authorUserId = adminUserId,
        )

    /** 회원 상세 조회처럼 없거나 기업 회원이 아니면 404다. */
    private fun validateCompanyMember(userId: Long) {
        if (userReader.read(userId).role != UserRole.COMPANY) {
            throw EntityNotFoundException(UserErrorCode.USER_NOT_FOUND)
        }
    }

    /** 담당자는 관리자 회원이어야 한다. 아니면 요청 칸 오류로 알린다. */
    private fun validateManager(managerUserId: Long?) {
        if (managerUserId == null) return
        if (userReader.readRoles(listOf(managerUserId))[managerUserId] != UserRole.ADMIN) {
            throw InvalidRequestFieldException("managerUserId", "관리자 회원이 아닙니다.")
        }
    }

    private fun List<String>.summarize(): String {
        val shown = take(MAX_ERRORS_IN_MESSAGE).joinToString(", ")
        return if (size > MAX_ERRORS_IN_MESSAGE) "$shown 외 ${size - MAX_ERRORS_IN_MESSAGE}건" else shown
    }

    private companion object {
        /** 오류 응답 메시지가 끝없이 길어지지 않게 앞쪽만 담는다. */
        const val MAX_ERRORS_IN_MESSAGE = 50
    }
}
