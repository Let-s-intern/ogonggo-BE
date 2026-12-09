package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.adminapi.saleslead.implement.SalesLeadStageManager
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.salesboardtable.implement.SalesBoardTableReader
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadPersonIndex
import com.ogonggo.core.saleslead.domain.SalesLeadPersonKey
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
    private val advertisementContractReader: AdvertisementContractReader,
    private val salesBoardTableReader: SalesBoardTableReader,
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
        val products = advertisementContractReader.readProductsByContractIds(
            result.items.mapNotNull { it.activeDeals.firstOrNull()?.contractId },
        )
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
                    productsByContract = products,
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
        val products = advertisementContractReader.readProductsByContractIds(overview.contracts.map { it.contractId })
        return AdminSalesLeadResult(
            summary = AdminSalesLeadSummary.from(
                overview = overview,
                optionNames = optionNames,
                contacts = salesLeadContactReader.readAll(listOf(salesLeadId)).getValue(salesLeadId),
                managerNames = salesTimelineNoteResultReader.readAdminNames(listOfNotNull(salesLead.managerUserId)),
                memberStatus = memberMatch.status,
                lastContactedDate = notes.maxOfOrNull { it.date },
                nextScheduledNote = nextScheduled?.let(AdminSalesScheduledNoteResult::from),
                productsByContract = products,
            ),
            memo = salesLead.memo,
            customFields = salesLead.customFieldValues(),
            timelineNotes = notes,
            advertisementContracts = overview.contracts.map { AdminSalesLeadContractResult.from(it, products) },
            activeDeals = overview.activeDeals.map { AdminSalesLeadContractResult.from(it, products) },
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

    /**
     * 세일즈 보드 목록 표의 사용자 속성 값을 합치고 합친 뒤의 값 전부를 준다(2026-12-08, LC-3712).
     * 보낸 키만 합치고 `null`은 그 키를 지운다. 값은 표 문서의 속성 정의에 맞아야 하고, 표 문서에 없는 속성이거나
     * 타입이 맞지 않으면 아무것도 바꾸지 않고 400 `BAD_REQUEST`(`[values.c_priority]`)다. 없거나 지운 행이면 404다.
     */
    @Transactional
    fun mergeCustomFields(salesLeadId: Long, values: Map<String, Any?>): AdminSalesLeadCustomFieldsResult {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        salesLeadManager.mergeCustomFields(salesLead, values, salesBoardTableReader.read()) { field, reason ->
            throw InvalidRequestFieldException(field, reason)
        }
        return AdminSalesLeadCustomFieldsResult(salesLeadId, salesLead.customFieldValues())
    }

    @Transactional
    fun deleteSalesLead(salesLeadId: Long) {
        salesLeadManager.delete(salesLeadReader.readForDelete(salesLeadId), LocalDateTime.now(clock))
    }

    /**
     * 여러 행을 한 트랜잭션에서 한 건 삭제([deleteSalesLead])와 같은 방식으로 지운다(2026-12-07, LC-3707).
     * 없거나 이미 지운 식별자는 건너뛰고 수를 돌려준다. 같은 식별자가 여러 번 와도 한 번만 센다.
     */
    @Transactional
    fun deleteSalesLeads(salesLeadIds: List<Long>): AdminSalesLeadBulkDeleteResult {
        val ids = salesLeadIds.distinct()
        val now = LocalDateTime.now(clock)
        val deleted = salesLeadReader.readAllForDelete(ids)
            .filter { it.deletedAt == null }
            .onEach { salesLeadManager.delete(it, now) }
        return AdminSalesLeadBulkDeleteResult(deletedCount = deleted.size, skippedCount = ids.size - deleted.size)
    }

    /**
     * CSV를 읽어 리드·고객사를 한꺼번에 넣는다. 한 행이라도 잘못되면 아무것도 넣지 않고 모든 문제를 `[file]` 400으로 알린다.
     * 단계·첫 연락 수단·카테고리·추가 연락수단 열은 그 종류의 지우지 않은 옵션 이름으로 찾는다. 한 행에 추가 연락수단은 한 줄이다.
     * 행의 컨택 기록은 기록 메모로, 다음 액션은 예정 메모로 넣는다. 작성자는 올린 관리자다.
     *
     * 같은 사람([SalesLeadPersonKey])끼리는 이렇게 한다(2026-12-07, LC-3707).
     * - 파일 안에서 같은 사람인 행: 앞 행만 쓰고 뒤 행은 건너뛴다. 이미 다른 행이 맞춘 기존 행에 다시 맞는 행도 건너뛴다.
     * - 이미 있는 행과 같은 사람: [policy]대로 건너뛰거나([AdminSalesLeadCsvDuplicatePolicy.SKIP]), 덮어쓰거나, 새로 만든다.
     */
    @Transactional
    fun importCsv(
        adminUserId: Long,
        bytes: ByteArray,
        policy: AdminSalesLeadCsvDuplicatePolicy = AdminSalesLeadCsvDuplicatePolicy.SKIP,
    ): AdminSalesLeadCsvImportResult {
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

        val existing = salesLeadReader.readPersonIndex()
        val inFile = SalesLeadPersonIndex<SalesLeadImportDto>()
        val matchedExistingIds = mutableSetOf<Long>()
        val toAppend = mutableListOf<SalesLeadImportDto>()
        val toOverwrite = mutableListOf<Pair<Long, SalesLeadImportDto>>()
        val skippedRowNumbers = mutableListOf<Int>()
        parsed.rows.forEach { row ->
            val key = SalesLeadPersonKey.of(row.fields.email, row.fields.companyName, row.fields.name)
            if (inFile.find(key) != null) {
                skippedRowNumbers += row.rowNumber
                return@forEach
            }
            inFile.put(key, row)
            val match = existing.find(key).takeIf { policy != AdminSalesLeadCsvDuplicatePolicy.CREATE }
            when {
                match == null -> toAppend += row
                !matchedExistingIds.add(match.requiredId()) || policy == AdminSalesLeadCsvDuplicatePolicy.SKIP ->
                    skippedRowNumbers += row.rowNumber
                else -> toOverwrite += match.requiredId() to row
            }
        }

        appendImported(adminUserId, toAppend)
        toOverwrite.forEach { (salesLeadId, row) -> overwriteImported(adminUserId, salesLeadId, row) }
        return AdminSalesLeadCsvImportResult(
            createdCount = toAppend.size,
            overwrittenCount = toOverwrite.size,
            skippedCount = skippedRowNumbers.size,
            skippedRowNumbers = skippedRowNumbers,
        )
    }

    private fun appendImported(adminUserId: Long, rows: List<SalesLeadImportDto>) {
        val salesLeads = salesLeadAppender.appendAll(rows)
        salesLeadContactManager.appendAll(
            salesLeads.zip(rows).associate { (salesLead, row) -> salesLead.requiredId() to listOfNotNull(row.contact) },
        )
        salesTimelineNoteAppender.appendAll(
            salesLeads.zip(rows).flatMap { (salesLead, row) -> row.notes(salesLead.requiredId(), adminUserId) },
        )
    }

    /**
     * 파일에서 값이 있는 칸만 바꾸고 빈 칸은 기존 값을 둔다. 담당 관리자는 파일에 열이 없어 그대로다.
     * 구분·단계가 바뀌면 상태변경 메모 대신 오늘 날짜의 기록 메모 하나(`CSV 가져오기로 바꿈`)를 남긴다.
     * 추가 연락수단은 같은 값(대소문자 무시)의 줄이 없을 때만 끝에 붙인다. 컨택 기록·다음 액션은 날짜·구분·내용이 같은 메모가 있으면 넣지 않는다.
     */
    private fun overwriteImported(adminUserId: Long, salesLeadId: Long, row: SalesLeadImportDto) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        val file = row.fields
        salesLeadManager.replace(
            salesLead,
            SalesLeadFieldsDto(
                companyName = file.companyName,
                name = file.name ?: salesLead.name,
                title = file.title ?: salesLead.title,
                email = file.email ?: salesLead.email,
                phone = file.phone ?: salesLead.phone,
                sourceOptionId = file.sourceOptionId ?: salesLead.sourceOptionId,
                categoryOptionId = file.categoryOptionId ?: salesLead.categoryOptionId,
                websiteUrl = file.websiteUrl ?: salesLead.websiteUrl,
                businessNumber = file.businessNumber ?: salesLead.businessNumber,
                managerUserId = salesLead.managerUserId,
                memo = file.memo ?: salesLead.memo,
            ),
        )
        val kindChanged = row.kind != null && row.kind != salesLead.kind
        if (kindChanged) salesLeadManager.changeKind(salesLead, checkNotNull(row.kind))
        val stageChanged = row.stageOptionId != null && row.stageOptionId != salesLead.stageOptionId
        if (stageChanged) salesLeadManager.changeStage(salesLead, checkNotNull(row.stageOptionId))

        row.contact?.let { contact ->
            val current = salesLeadContactReader.readAll(listOf(salesLeadId)).getValue(salesLeadId)
            if (current.none { it.value.equals(contact.value, ignoreCase = true) } && current.size < SalesLeadContact.MAX_PER_SALES_LEAD) {
                val lines = current.map { SalesLeadContactDto(it.channelOptionId, it.value) } + contact
                salesLeadContactManager.replaceAll(salesLeadId, lines, LocalDateTime.now(clock))
            }
        }

        val existingNotes = salesTimelineNoteReader.readAll(salesLeadId).map { Triple(it.noteType, it.noteDate, it.content) }.toSet()
        val notes = row.notes(salesLeadId, adminUserId).filterNot { Triple(it.noteType, it.noteDate, it.content) in existingNotes } +
            listOfNotNull(
                if (kindChanged || stageChanged) {
                    SalesTimelineNoteAppendDto(
                        targetId = salesLeadId,
                        noteType = SalesTimelineNoteType.RECORD,
                        noteDate = LocalDate.now(clock),
                        channelOptionIds = emptySet(),
                        content = CHANGED_BY_CSV_IMPORT,
                        authorUserId = adminUserId,
                    )
                } else {
                    null
                },
            )
        salesTimelineNoteAppender.appendAll(notes)
    }

    private fun SalesLeadImportDto.notes(salesLeadId: Long, adminUserId: Long): List<SalesTimelineNoteAppendDto> = listOfNotNull(
        record?.toNote(salesLeadId, SalesTimelineNoteType.RECORD, adminUserId),
        scheduled?.toNote(salesLeadId, SalesTimelineNoteType.SCHEDULED, adminUserId),
    )

    private fun readOptionNames(): AdminSalesOptionNames = AdminSalesOptionNames(salesOptionReader.readAll())

    private fun validateOptions(fields: SalesLeadFieldsDto) {
        fields.sourceOptionId?.let { salesOptionReader.readForSelection(SalesOptionKind.SOURCE, it) }
        fields.categoryOptionId?.let { salesOptionReader.readForSelection(SalesOptionKind.CATEGORY, it) }
    }

    private fun validateContacts(contacts: List<SalesLeadContactDto>) {
        contacts.map { it.channelOptionId }.distinct()
            .forEach { salesOptionReader.readForSelection(SalesOptionKind.CONTACT_CHANNEL, it) }
    }

    private fun SalesLeadImportNoteDto.toNote(salesLeadId: Long, type: SalesTimelineNoteType, adminUserId: Long) =
        SalesTimelineNoteAppendDto(
            targetId = salesLeadId,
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
        const val CHANGED_BY_CSV_IMPORT = "CSV 가져오기로 바꿈"
    }
}
