package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContractMatcher
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractOwnerDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContractQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

@Component
class SalesLeadReader internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadQueryRepository: SalesLeadQueryRepository,
    private val salesLeadContractQueryRepository: SalesLeadContractQueryRepository,
    private val salesLeadMemberReader: SalesLeadMemberReader,
) {

    /** 삭제한 리드면 없는 리드와 같다. */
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

    /** 삭제되지 않은 리드 전부를 등록 역순으로 준다. 세일즈 보드가 쪽을 나누지 않고 쓴다. */
    fun readAllActive(): List<SalesLead> = salesLeadRepository.findAllByDeletedAtIsNullOrderByIdDesc()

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

    /** 단계 옵션 식별자마다 삭제되지 않은 리드 수. 리드가 없는 단계는 맵에 없다. */
    fun countByStage(): Map<Long, Long> = salesLeadQueryRepository.countByStage()

    /** 넘긴 연락처 중 삭제되지 않은 리드가 이미 가진 것. 대소문자를 가리지 않고 소문자로 돌려준다. */
    fun readExistingContacts(contacts: Collection<String>): Set<String> =
        salesLeadQueryRepository.findExistingContacts(contacts.map { it.lowercase() }.distinct())

    /**
     * 담당자 한 명의 광고 계약을 등록 역순으로 준다. 계약 담당자 이메일이 같거나 계약을 신청한 회원이 연결 회원인 계약이다.
     * 구분(리드·고객사)과 상관없이 같은 규칙으로 본다. 이메일도 연결도 없으면 비어 있다.
     */
    fun readPersonContracts(email: String?, linkedUserId: Long?): List<SalesLeadContractDto> {
        val normalizedEmail = email?.let(CompanyIdentity::normalizeEmail)
        return salesLeadContractQueryRepository.findContracts(listOfNotNull(normalizedEmail), listOfNotNull(linkedUserId))
            .filter { SalesLeadContractMatcher.isOwnContract(normalizedEmail, linkedUserId, it.email, it.userId) }
    }

    /** 여러 사람의 광고 계약을 한 번에 읽어 넘긴 순서대로 준다. 사람마다 [readPersonContracts]와 같은 규칙이다. */
    fun readPeopleContracts(owners: List<SalesLeadContractOwnerDto>): List<List<SalesLeadContractDto>> {
        val normalized = owners.map { SalesLeadContractOwnerDto(it.email?.let(CompanyIdentity::normalizeEmail), it.linkedUserId) }
        val contracts = salesLeadContractQueryRepository.findContracts(
            lowercaseEmails = normalized.mapNotNull { it.email }.distinct(),
            userIds = normalized.mapNotNull { it.linkedUserId }.distinct(),
        )
        return normalized.map { owner ->
            contracts.filter { SalesLeadContractMatcher.isOwnContract(owner.email, owner.linkedUserId, it.email, it.userId) }
        }
    }
}
