package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadActivity
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import com.ogonggo.core.saleslead.persistence.SalesLeadActivityJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

@Component
class SalesLeadReader internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadActivityRepository: SalesLeadActivityJpaRepository,
    private val salesLeadQueryRepository: SalesLeadQueryRepository,
    private val salesLeadMemberReader: SalesLeadMemberReader,
) {

    fun read(salesLeadId: Long): SalesLead =
        salesLeadRepository.findByIdAndDeletedAtIsNull(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    fun readForUpdate(salesLeadId: Long): SalesLead =
        salesLeadRepository.findByIdForUpdate(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 리드도 잠가 찾는다. */
    fun readForDelete(salesLeadId: Long): SalesLead =
        salesLeadRepository.findIncludingDeletedByIdForUpdate(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    fun readManagementPage(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): SalesLeadPageDto {
        validatePageRequest(page, size)
        val pageable = PageRequest.of(page, size)
        val result = if (condition.memberStatus == null) {
            salesLeadQueryRepository.findManagementPage(condition, pageable)
        } else {
            val salesLeadIds = salesLeadMemberReader.readAllStatuses().filterValues { it == condition.memberStatus }.keys
            if (salesLeadIds.isEmpty()) {
                PageImpl(emptyList(), pageable, 0)
            } else {
                salesLeadQueryRepository.findManagementPage(condition, pageable, salesLeadIds)
            }
        }
        return SalesLeadPageDto(
            salesLeads = result.content,
            lastContactedDates = salesLeadQueryRepository.findLastContactedDates(result.content.mapNotNull { it.id }),
            memberStatuses = salesLeadMemberReader.readStatuses(result.content),
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /** 모든 단계를 정의 순서대로 주고, 리드가 없는 단계는 0이다. */
    fun countByStage(): Map<SalesLeadStage, Long> {
        val counts = salesLeadQueryRepository.countByStage()
        return SalesLeadStage.entries.associateWith { counts[it] ?: 0L }
    }

    /** 삭제되지 않은 기록을 연락한 날이 늦은 순으로 준다. */
    fun readActivities(salesLeadId: Long): List<SalesLeadActivity> =
        salesLeadActivityRepository.findAllBySalesLeadIdAndDeletedAtIsNullOrderByContactedDateDescIdDesc(salesLeadId)

    /** 삭제한 기록이나 다른 리드의 기록이면 없는 기록과 같다. */
    fun readActivity(salesLeadId: Long, activityId: Long): SalesLeadActivity =
        salesLeadActivityRepository.findByIdAndSalesLeadIdAndDeletedAtIsNull(activityId, salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_ACTIVITY_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 기록도 찾는다. 다른 리드의 기록이면 없는 기록과 같다. */
    fun readActivityForDelete(salesLeadId: Long, activityId: Long): SalesLeadActivity =
        salesLeadActivityRepository.findByIdAndSalesLeadId(activityId, salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_ACTIVITY_NOT_FOUND)

    /** 넘긴 연락처·이메일 중 삭제되지 않은 리드가 연락처나 이메일로 이미 가진 것. 대소문자를 가리지 않고 소문자로 돌려준다. */
    fun readExistingContacts(contacts: Collection<String>): Set<String> =
        salesLeadQueryRepository.findExistingContacts(contacts.map { it.lowercase() }.distinct())

    /** 삭제되지 않은 리드가 가진 전화번호를 숫자만 남겨 돌려준다. `010.0000.0000`과 `010-0000-0000`은 같은 번호다. */
    fun readExistingPhoneDigits(): Set<String> =
        salesLeadQueryRepository.findAllPhones().map { phone -> phone.filter(Char::isDigit) }.filter { it.isNotEmpty() }.toSet()
}
