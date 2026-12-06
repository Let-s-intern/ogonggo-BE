package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

@Component
class SalesLeadReader internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadQueryRepository: SalesLeadQueryRepository,
    private val salesLeadMemberReader: SalesLeadMemberReader,
) {

    /** 삭제했거나 고객사로 보낸 리드면 없는 리드와 같다. */
    fun read(salesLeadId: Long): SalesLead =
        salesLeadRepository.findByIdAndDeletedAtIsNullAndCustomerIdIsNull(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    fun readForUpdate(salesLeadId: Long): SalesLead =
        salesLeadRepository.findByIdForUpdate(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 리드도 잠가 찾는다. */
    fun readForDelete(salesLeadId: Long): SalesLead =
        salesLeadRepository.findIncludingDeletedByIdForUpdate(salesLeadId)
            ?: throw EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND)

    /** 삭제되지 않고 고객사로 보내지 않은 리드 전부를 등록 역순으로 준다. 세일즈 보드가 쪽을 나누지 않고 쓴다. */
    fun readAllActive(): List<SalesLead> = salesLeadRepository.findAllByDeletedAtIsNullAndCustomerIdIsNullOrderByIdDesc()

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

    /** 넘긴 연락처 중 삭제되지 않은 리드가 이미 가진 것. 대소문자를 가리지 않고 소문자로 돌려준다. */
    fun readExistingContacts(contacts: Collection<String>): Set<String> =
        salesLeadQueryRepository.findExistingContacts(contacts.map { it.lowercase() }.distinct())
}
