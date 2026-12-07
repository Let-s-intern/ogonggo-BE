package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.adminapi.saleslead.implement.SalesLeadStageManager
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.implement.SalesLeadAppender
import com.ogonggo.core.saleslead.implement.SalesLeadContactManager
import com.ogonggo.core.saleslead.implement.SalesLeadContactReader
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberLinkManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportNoteDto
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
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

/** 리드와 고객사(sales_lead 한 테이블, 구분 [SalesLeadKind])의 관리자 콘솔 유스케이스다(2026-12-07, LC-3705). */
@Service
class AdminSalesLeadService(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
    private val salesLeadContactReader: SalesLeadContactReader,
    private val salesLeadContactManager: SalesLeadContactManager,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val salesLeadMemberLinkManager: SalesLeadMemberLinkManager,
    private val salesLeadStageManager: SalesLeadStageManager,
    private val salesLeadCsvParser: SalesLeadCsvParser,
    private val salesOptionReader: SalesOptionReader,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val userReader: UserReader,
    private val clock: Clock,
) {

    fun getSalesLeads(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): AdminSalesLeadPageResult {
        val result = salesLeadReader.readManagementPage(condition, page, size)
        val ids = result.items.map { it.salesLead.requiredId() }
        val lastDates = salesTimelineNoteReader.readLastNoteDates(ids)
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(ids, LocalDate.now(clock))
        val optionNames = readOptionNames()
        val contacts = salesLeadContactReader.readAll(ids)
        val managerNames = salesTimelineNoteResultReader.readAdminNames(result.items.mapNotNull { it.salesLead.managerUserId })
        return AdminSalesLeadPageResult(
            items = result.items.map {
                val salesLeadId = it.salesLead.requiredId()
                AdminSalesLeadSummary.from(
                    overview = it,
                    optionNames = optionNames,
                    contacts = contacts.getValue(salesLeadId),
                    managerNames = managerNames,
                    memberStatus = result.memberStatuses.getValue(salesLeadId),
                    lastContactedDate = lastDates[salesLeadId],
                    nextScheduledNote = nextScheduled[salesLeadId]?.let(AdminSalesScheduledNoteResult::from),
                )
            },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /** 필터 칩 숫자. 구분·단계·검색어·담당자 조건만 걸고 칩 자체의 조건은 빼고 센다. */
    fun getFilterCounts(condition: SalesLeadManagementSearchCondition): AdminSalesLeadFilterCountResult {
        val counts = salesLeadReader.countFilters(condition)
        return AdminSalesLeadFilterCountResult(
            total = counts.total,
            joined = counts.joined,
            notJoined = counts.notJoined,
            activeDeal = counts.activeDeal,
            candidate = counts.candidate,
            companyCandidate = counts.companyCandidate,
        )
    }

    /** 단계 탭 숫자. 목록과 같은 조건에서 단계만 빼고 세며, 지우지 않은 단계 옵션 전부를 옵션 순서대로 0으로 채워 준다. */
    fun getStageCounts(condition: SalesLeadManagementSearchCondition): AdminSalesLeadStageCountResult {
        val counts = salesLeadReader.countByStage(condition)
        return AdminSalesLeadStageCountResult(
            total = counts.values.sum(),
            counts = salesOptionReader.readAll(SalesOptionKind.STAGE).map { option ->
                val stageOptionId = checkNotNull(option.id)
                AdminSalesLeadStageCount(stageOptionId = stageOptionId, name = option.name, count = counts[stageOptionId] ?: 0L)
            },
        )
    }

    /** 세일즈 상세 모달. 구분과 상관없이 타임라인·광고 계약·진행 중 딜·같은 회사 담당자·회원 연결을 함께 싣는다. */
    fun getSalesLead(salesLeadId: Long): AdminSalesLeadResult {
        val salesLead = salesLeadReader.read(salesLeadId)
        val overview = salesLeadReader.readOverviews(listOf(salesLead)).single()
        val memberMatch = salesLeadMemberReader.readMatch(salesLead)
        val optionNames = readOptionNames()
        val notes = salesTimelineNoteResultReader.readAll(salesLeadId, optionNames)
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(listOf(salesLeadId), LocalDate.now(clock))[salesLeadId]
        return AdminSalesLeadResult(
            summary = AdminSalesLeadSummary.from(
                overview = overview,
                optionNames = optionNames,
                contacts = salesLeadContactReader.readAll(listOf(salesLeadId)).getValue(salesLeadId),
                managerNames = salesTimelineNoteResultReader.readAdminNames(listOfNotNull(salesLead.managerUserId)),
                memberStatus = memberMatch.status,
                lastContactedDate = notes.maxOfOrNull { it.date },
                nextScheduledNote = nextScheduled?.let(AdminSalesScheduledNoteResult::from),
            ),
            memo = salesLead.memo,
            timelineNotes = notes,
            advertisementContracts = overview.contracts.map(AdminSalesLeadContractResult::from),
            activeDeals = overview.activeDeals.map(AdminSalesLeadContractResult::from),
            sameCompanyPeople = salesLeadReader.readSameCompany(salesLead).map(AdminSalesLeadColleagueResult::from),
            linkedMember = memberMatch.linkedMember?.let(AdminSalesLeadMemberResult::from),
            memberCandidates = memberMatch.candidates.map(AdminSalesLeadMemberCandidateResult::from),
            companyCandidates = memberMatch.companyCandidates.map(AdminSalesLeadMemberCandidateResult::from),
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

    /** 후보 카드의 "아님". 이 행의 후보와 필터 칩 숫자에서 회원을 뺀다. */
    @Transactional
    fun dismissMemberCandidate(salesLeadId: Long, userId: Long) {
        salesLeadReader.readForUpdate(salesLeadId)
        validateCompanyMember(userId)
        salesLeadMemberLinkManager.dismiss(salesLeadId, userId)
    }

    /**
     * 단계를 주지 않으면 고정 첫 단계(시작 전)다. 단계·첫 연락 수단·카테고리·추가 연락수단은 그 종류의 지우지 않은 옵션이어야 하고,
     * 아니면 400 `SALES_OPTION_UNAVAILABLE`이다. 추가할 때의 단계는 상태변경 메모를 남기지 않는다.
     */
    @Transactional
    fun createSalesLead(
        fields: SalesLeadFieldsDto,
        kind: SalesLeadKind,
        stageOptionId: Long?,
        additionalContacts: List<SalesLeadContactDto> = emptyList(),
    ): Long {
        validateManager(fields.managerUserId)
        validateOptions(fields)
        validateContacts(additionalContacts)
        stageOptionId?.let { salesOptionReader.readForSelection(SalesOptionKind.STAGE, it) }
        val salesLeadId = salesLeadAppender.append(fields, kind, stageOptionId).requiredId()
        salesLeadContactManager.replaceAll(salesLeadId, additionalContacts, LocalDateTime.now(clock))
        return salesLeadId
    }

    /**
     * 구분과 단계는 바꾸지 않는다. 구분은 [changeKind]로, 단계는 [changeStage]로 바꿔 메모를 남긴다.
     * 첫 연락 수단·카테고리·추가 연락수단은 그 종류의 지우지 않은 옵션이어야 하고, 아니면 400 `SALES_OPTION_UNAVAILABLE`이다.
     * 추가 연락수단은 [additionalContacts]가 있으면 통째로 바꾸고 null이면 그대로 둔다. 추가 연락수단을 모르는 예전 화면이 지우지 않게 하려는 것이다.
     */
    @Transactional
    fun replaceSalesLead(salesLeadId: Long, fields: SalesLeadFieldsDto, additionalContacts: List<SalesLeadContactDto>?) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        validateManager(fields.managerUserId)
        validateOptions(fields)
        additionalContacts?.let(::validateContacts)
        salesLeadManager.replace(salesLead, fields)
        additionalContacts?.let { salesLeadContactManager.replaceAll(salesLeadId, it, LocalDateTime.now(clock)) }
    }

    /** 단계 옵션으로 바꾸고 오늘 날짜의 상태변경 메모를 남긴다. 같은 단계면 아무것도 하지 않는다. */
    @Transactional
    fun changeStage(salesLeadId: Long, adminUserId: Long, stageOptionId: Long, content: String?) {
        salesLeadStageManager.change(salesLeadId, adminUserId, stageOptionId, content)
    }

    /**
     * 구분(리드·고객사)을 바꾼다. 같은 행이라 단계·메모·회원 연결은 그대로다. 같은 구분이면 아무것도 하지 않는다.
     * 바뀌면 오늘 날짜의 기록 메모 한 줄을 남긴다(`고객사로 바꿈`, `리드로 되돌림`). 새 메모 종류는 두지 않았다.
     */
    @Transactional
    fun changeKind(salesLeadId: Long, adminUserId: Long, kind: SalesLeadKind) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        if (salesLead.kind == kind) return
        salesLeadManager.changeKind(salesLead, kind)
        salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = salesLeadId,
                noteType = SalesTimelineNoteType.RECORD,
                noteDate = LocalDate.now(clock),
                channelOptionIds = emptySet(),
                content = when (kind) {
                    SalesLeadKind.CUSTOMER -> KIND_CHANGED_TO_CUSTOMER
                    SalesLeadKind.LEAD -> KIND_CHANGED_TO_LEAD
                },
                authorUserId = adminUserId,
            ),
        )
    }

    @Transactional
    fun deleteSalesLead(salesLeadId: Long) {
        salesLeadManager.delete(salesLeadReader.readForDelete(salesLeadId), LocalDateTime.now(clock))
    }

    /**
     * CSV를 읽어 리드·고객사를 한꺼번에 넣는다. 한 행이라도 잘못되면 아무것도 넣지 않고 모든 문제를 `[file]` 400으로 알린다.
     * 추가 연락처 값이나 이메일이 같은 행(구분 무관, 대소문자 무시)이 이미 있거나 파일 앞 행과 같으면 그 행은 건너뛴다. 둘 다 없는 행은 그대로 넣는다.
     * 행의 컨택 기록은 기록 메모로, 다음 액션은 예정 메모로 넣는다. 작성자는 올린 관리자다.
     * 단계·첫 연락 수단·카테고리·추가 연락수단 열은 그 종류의 지우지 않은 옵션 이름으로 찾는다. 한 행에 추가 연락수단은 한 줄이다.
     */
    @Transactional
    fun importCsv(adminUserId: Long, bytes: ByteArray): AdminSalesLeadCsvImportResult {
        val optionIdsByKind = salesOptionReader.readAll().groupBy { it.kind }
            .mapValues { (_, options) -> options.associate { it.name to checkNotNull(it.id) } }
        val parsed = salesLeadCsvParser.parse(
            bytes,
            stageOptionIds = optionIdsByKind[SalesOptionKind.STAGE].orEmpty(),
            sourceOptionIds = optionIdsByKind[SalesOptionKind.SOURCE].orEmpty(),
            contactChannelOptionIds = optionIdsByKind[SalesOptionKind.CONTACT_CHANNEL].orEmpty(),
            categoryOptionIds = optionIdsByKind[SalesOptionKind.CATEGORY].orEmpty(),
        )
        if (parsed.errors.isNotEmpty()) {
            throw InvalidRequestFieldException("file", parsed.errors.summarize())
        }

        val seenContacts = salesLeadContactReader.readExistingValues(parsed.rows.mapNotNull { it.contact?.value }).toMutableSet()
        val seenEmails = salesLeadReader.readExistingEmails(parsed.rows.mapNotNull { it.fields.email }).toMutableSet()
        val toAppend = parsed.rows.filter { row ->
            val contact = row.contact?.value?.lowercase()
            val email = row.fields.email?.lowercase()
            val duplicated = (contact != null && contact in seenContacts) || (email != null && email in seenEmails)
            if (!duplicated) {
                contact?.let(seenContacts::add)
                email?.let(seenEmails::add)
            }
            !duplicated
        }
        val salesLeads = salesLeadAppender.appendAll(toAppend)
        salesLeadContactManager.appendAll(
            salesLeads.zip(toAppend).associate { (salesLead, row) -> salesLead.requiredId() to listOfNotNull(row.contact) },
        )
        val notes = salesLeads.zip(toAppend).flatMap { (salesLead, row) ->
            listOfNotNull(
                row.record?.toNote(salesLead, SalesTimelineNoteType.RECORD, adminUserId),
                row.scheduled?.toNote(salesLead, SalesTimelineNoteType.SCHEDULED, adminUserId),
            )
        }
        salesTimelineNoteAppender.appendAll(notes)
        return AdminSalesLeadCsvImportResult(createdCount = toAppend.size, skippedCount = parsed.rows.size - toAppend.size)
    }

    private fun readOptionNames(): AdminSalesOptionNames = AdminSalesOptionNames(salesOptionReader.readAll())

    private fun validateOptions(fields: SalesLeadFieldsDto) {
        fields.sourceOptionId?.let { salesOptionReader.readForSelection(SalesOptionKind.SOURCE, it) }
        fields.categoryOptionId?.let { salesOptionReader.readForSelection(SalesOptionKind.CATEGORY, it) }
    }

    private fun validateContacts(contacts: List<SalesLeadContactDto>) {
        contacts.map { it.channelOptionId }.distinct()
            .forEach { salesOptionReader.readForSelection(SalesOptionKind.CONTACT_CHANNEL, it) }
    }

    private fun SalesLeadImportNoteDto.toNote(salesLead: SalesLead, type: SalesTimelineNoteType, adminUserId: Long) =
        SalesTimelineNoteAppendDto(
            targetId = salesLead.requiredId(),
            noteType = type,
            noteDate = date,
            channelOptionIds = emptySet(),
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
        const val KIND_CHANGED_TO_CUSTOMER = "고객사로 바꿈"
        const val KIND_CHANGED_TO_LEAD = "리드로 되돌림"
    }
}
