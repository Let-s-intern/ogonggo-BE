package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.implement.SalesLeadAppender
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberLinkManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserReader
import java.time.Clock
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
    private val userReader: UserReader,
    private val clock: Clock,
) {

    fun getSalesLeads(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): AdminSalesLeadPageResult =
        AdminSalesLeadPageResult.from(salesLeadReader.readManagementPage(condition, page, size))

    fun getStageCounts(): AdminSalesLeadStageCountResult {
        val counts = salesLeadReader.countByStage()
        return AdminSalesLeadStageCountResult(total = counts.values.sum(), counts = counts)
    }

    fun getSalesLead(salesLeadId: Long): AdminSalesLeadResult {
        val salesLead = salesLeadReader.read(salesLeadId)
        return AdminSalesLeadResult.from(
            salesLead = salesLead,
            activities = salesLeadReader.readActivities(salesLeadId),
            memberMatch = salesLeadMemberReader.readMatch(salesLead),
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
    fun createSalesLead(fields: SalesLeadFieldsDto): Long = salesLeadAppender.append(fields).requiredId()

    @Transactional
    fun replaceSalesLead(salesLeadId: Long, fields: SalesLeadFieldsDto) {
        salesLeadManager.replace(salesLeadReader.readForUpdate(salesLeadId), fields)
    }

    @Transactional
    fun deleteSalesLead(salesLeadId: Long) {
        salesLeadManager.delete(salesLeadReader.readForDelete(salesLeadId), LocalDateTime.now(clock))
    }

    @Transactional
    fun createActivity(salesLeadId: Long, activity: SalesLeadActivityAppendDto): AdminSalesLeadActivityResult {
        salesLeadReader.read(salesLeadId)
        return AdminSalesLeadActivityResult.from(salesLeadAppender.appendActivity(salesLeadId, activity))
    }

    @Transactional
    fun replaceActivity(salesLeadId: Long, activityId: Long, activity: SalesLeadActivityAppendDto): AdminSalesLeadActivityResult {
        salesLeadReader.read(salesLeadId)
        val target = salesLeadReader.readActivity(salesLeadId, activityId)
        salesLeadManager.replaceActivity(target, activity)
        return AdminSalesLeadActivityResult.from(target)
    }

    @Transactional
    fun deleteActivity(salesLeadId: Long, activityId: Long) {
        salesLeadReader.read(salesLeadId)
        salesLeadManager.deleteActivity(salesLeadReader.readActivityForDelete(salesLeadId, activityId), LocalDateTime.now(clock))
    }

    /**
     * CSV를 읽어 리드를 한꺼번에 넣는다. 한 행이라도 잘못되면 아무것도 넣지 않고 모든 문제를 `[file]` 400으로 알린다.
     * 연락처·이메일(대소문자 무시)이나 전화(숫자만 견줌)가 이미 있는 리드나 파일 앞 행과 같으면 그 행은 건너뛴다.
     * 연락처·이메일·전화가 모두 없는 행은 그대로 넣는다.
     */
    @Transactional
    fun importCsv(bytes: ByteArray): AdminSalesLeadCsvImportResult {
        val parsed = salesLeadCsvParser.parse(bytes)
        if (parsed.errors.isNotEmpty()) {
            throw InvalidRequestFieldException("file", parsed.errors.summarize())
        }

        val existing = salesLeadReader.readExistingContacts(parsed.rows.flatMap { it.fields.addressKeys() })
        val seen = (existing.map { ADDRESS_KEY + it } + salesLeadReader.readExistingPhoneDigits().map { PHONE_KEY + it })
            .toMutableSet()
        val toAppend = mutableListOf<SalesLeadImportDto>()
        parsed.rows.forEach { row ->
            val keys = row.fields.addressKeys().map { ADDRESS_KEY + it } + listOfNotNull(row.fields.phoneKey()).map { PHONE_KEY + it }
            if (keys.none { it in seen }) {
                toAppend += row
                seen += keys
            }
        }
        salesLeadAppender.appendAll(toAppend)
        return AdminSalesLeadCsvImportResult(createdCount = toAppend.size, skippedCount = parsed.rows.size - toAppend.size)
    }

    /** 회원 상세 조회처럼 없거나 기업 회원이 아니면 404다. */
    private fun validateCompanyMember(userId: Long) {
        if (userReader.read(userId).role != UserRole.COMPANY) {
            throw EntityNotFoundException(UserErrorCode.USER_NOT_FOUND)
        }
    }

    private fun List<String>.summarize(): String {
        val shown = take(MAX_ERRORS_IN_MESSAGE).joinToString(", ")
        return if (size > MAX_ERRORS_IN_MESSAGE) "$shown 외 ${size - MAX_ERRORS_IN_MESSAGE}건" else shown
    }

    /** 연락처와 이메일은 같은 종류의 값이라 한데 모아 소문자로 견준다. */
    private fun SalesLeadFieldsDto.addressKeys(): List<String> =
        listOfNotNull(contact, email).map { it.lowercase() }.distinct()

    private fun SalesLeadFieldsDto.phoneKey(): String? =
        phone?.filter(Char::isDigit)?.takeIf { it.isNotEmpty() }

    private companion object {
        const val ADDRESS_KEY = "address:"
        const val PHONE_KEY = "phone:"

        /** 오류 응답 메시지가 끝없이 길어지지 않게 앞쪽만 담는다. */
        const val MAX_ERRORS_IN_MESSAGE = 50
    }
}
