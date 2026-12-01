package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.implement.SalesLeadAppender
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import java.time.Clock
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminSalesLeadService(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
    private val salesLeadCsvParser: SalesLeadCsvParser,
    private val clock: Clock,
) {

    fun getSalesLeads(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): AdminSalesLeadPageResult =
        AdminSalesLeadPageResult.from(salesLeadReader.readManagementPage(condition, page, size))

    fun getStageCounts(): AdminSalesLeadStageCountResult {
        val counts = salesLeadReader.countByStage()
        return AdminSalesLeadStageCountResult(total = counts.values.sum(), counts = counts)
    }

    fun getSalesLead(salesLeadId: Long): AdminSalesLeadResult =
        AdminSalesLeadResult.from(salesLeadReader.read(salesLeadId), salesLeadReader.readActivities(salesLeadId))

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
     * 연락처가 같은 리드가 이미 있거나 파일 앞 행과 연락처가 같으면 그 행은 건너뛴다(대소문자 무시). 연락처가 없는 행은 그대로 넣는다.
     */
    @Transactional
    fun importCsv(bytes: ByteArray): AdminSalesLeadCsvImportResult {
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
        salesLeadAppender.appendAll(toAppend)
        return AdminSalesLeadCsvImportResult(createdCount = toAppend.size, skippedCount = parsed.rows.size - toAppend.size)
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
