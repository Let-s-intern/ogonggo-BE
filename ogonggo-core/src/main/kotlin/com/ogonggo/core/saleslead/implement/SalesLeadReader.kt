package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContractMatcher
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatcher
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadPersonIndex
import com.ogonggo.core.saleslead.domain.SalesLeadPersonKey
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractOwnerDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFilterCountDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadOverviewDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContractQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import com.ogonggo.core.user.domain.UserStatus
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

/**
 * 리드·고객사를 읽는다. 오공고 가입·진행 중 딜·누적 거래액은 저장하지 않고 읽을 때마다 기업 회원·광고 계약과 견준다.
 *
 * 가입 여부·진행 중 딜·회원 연결 상태는 이렇게 견준 값이고 회사명은 법인 표기를 빼고 견줘야 해서 SQL로 거르지 않는다. 그 조건이 있으면 칼럼 조건에 맞는
 * 행 전부를 읽어 메모리에서 거른다. 행이 수백 건, 기업 회원이 수십 명(2026-12 기준)이라 충분하다. 천 건을 넘기면 정규화한 회사명 칼럼을
 * 두는 쪽으로 바꾼다.
 */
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

    /**
     * 여러 건 삭제용. 넘긴 행을 식별자 순으로 잠가 찾는다. 이미 삭제한 행도 찾고, 처음부터 없던 식별자는 빠진다.
     * 여러 요청이 같은 행을 잠글 때 교착되지 않게 식별자 순으로 잠근다.
     */
    fun readAllForDelete(salesLeadIds: Collection<Long>): List<SalesLead> =
        salesLeadIds.distinct().sorted().mapNotNull(salesLeadRepository::findIncludingDeletedByIdForUpdate)

    /** 삭제되지 않은 행(리드·고객사) 전부를 등록 역순으로 준다. 세일즈 보드가 쪽을 나누지 않고 쓴다. */
    fun readAllActive(): List<SalesLead> = salesLeadRepository.findAllByDeletedAtIsNullOrderByIdDesc()

    /** 삭제되지 않은 행 전부를 등록 역순으로 센 값과 함께 준다. */
    fun readAllActiveOverviews(): List<SalesLeadOverviewDto> = readOverviews(readAllActive())

    /**
     * 목록 한 쪽을 등록 역순으로 준다. 칼럼 조건(구분·단계·검색어·담당자)은 SQL로 거르고 쪽을 나눈다.
     * 메모리에서 거르는 조건(회원 연결 상태·가입 여부·진행 중 딜)이 있으면 칼럼 조건에 맞는 행 전부로 맞는 id를 먼저 구해 SQL에 넘긴다.
     */
    fun readManagementPage(condition: SalesLeadManagementSearchCondition, page: Int, size: Int): SalesLeadPageDto {
        validatePageRequest(page, size)
        val pageable = PageRequest.of(page, size)
        val result = if (!condition.hasComputedCondition) {
            salesLeadQueryRepository.findManagementPage(condition, pageable)
        } else {
            val salesLeadIds = readSearched(condition).map { checkNotNull(it.id) }
            if (salesLeadIds.isEmpty()) {
                PageImpl(emptyList(), pageable, 0)
            } else {
                salesLeadQueryRepository.findManagementPage(condition, pageable, salesLeadIds)
            }
        }
        val members = salesLeadMemberReader.readAllCompanyMembers()
        return SalesLeadPageDto(
            items = overviewsOf(result.content, members),
            memberStatuses = salesLeadMemberReader.readStatuses(result.content, members),
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /** 필터 칩 숫자. 칩 자체의 조건(회원 연결 상태·가입 여부·진행 중 딜)은 빼고 구분·단계·검색어·담당자 조건만 건다. */
    fun countFilters(condition: SalesLeadManagementSearchCondition): SalesLeadFilterCountDto {
        val salesLeads = salesLeadQueryRepository.findAll(condition.withoutComputedConditions())
        val members = salesLeadMemberReader.readAllCompanyMembers()
        val overviews = overviewsOf(salesLeads, members)
        val statuses = salesLeadMemberReader.readStatuses(salesLeads, members).values
        val joined = overviews.count { it.joined }
        return SalesLeadFilterCountDto(
            total = overviews.size,
            joined = joined,
            notJoined = overviews.size - joined,
            activeDeal = overviews.count { it.activeDeals.isNotEmpty() },
            candidate = statuses.count { it == SalesLeadMemberStatus.CANDIDATE },
            companyCandidate = statuses.count { it == SalesLeadMemberStatus.COMPANY_CANDIDATE },
        )
    }

    /**
     * 단계 옵션 식별자마다 조건에 맞는 삭제되지 않은 행 수. 단계 조건만 빼고 나머지 조건(메모리에서 거르는 조건 포함)을 모두 건다.
     * 행이 없는 단계 옵션은 맵에 없다. 옵션 목록 순서와 빈 단계 채우기는 부르는 쪽이 한다.
     */
    fun countByStage(condition: SalesLeadManagementSearchCondition): Map<Long, Long> {
        val withoutStage = condition.copy(stageOptionId = null)
        if (!withoutStage.hasComputedCondition) return salesLeadQueryRepository.countByStage(withoutStage)
        return readSearched(withoutStage).groupingBy { it.stageOptionId }.eachCount().mapValues { it.value.toLong() }
    }

    /**
     * 넘긴 행마다 센 값을 넘긴 순서대로 준다. 기업 회원 전체·연결·광고 계약을 한 번씩 읽어 견준다.
     * 계약은 행의 이메일 칸([SalesLead.email])과 연결 회원으로 찾는다.
     */
    fun readOverviews(salesLeads: List<SalesLead>): List<SalesLeadOverviewDto> {
        if (salesLeads.isEmpty()) return emptyList()
        return overviewsOf(salesLeads, salesLeadMemberReader.readAllCompanyMembers())
    }

    /** 이 행과 회사가 같은([SalesLeadMemberMatcher.isSameCompany]) 다른 삭제되지 않은 행. 구분과 상관없이 등록 역순으로 준다. */
    fun readSameCompany(salesLead: SalesLead): List<SalesLead> =
        readAllActive().filter { it.id != salesLead.id && SalesLeadMemberMatcher.isSameCompany(salesLead.companyName, it.companyName) }

    /** 삭제되지 않은 행 전부를 같은 사람 규칙([SalesLeadPersonKey])으로 찾는 색인. 여럿 맞으면 가장 먼저 등록된 행을 찾는다. */
    fun readPersonIndex(): SalesLeadPersonIndex<SalesLead> =
        SalesLeadPersonIndex.of(readAllActive().sortedBy { checkNotNull(it.id) }, SalesLeadPersonKey::of)

    /**
     * 담당자 한 명의 광고 계약을 등록 역순으로 준다. 계약 담당자 이메일이 같거나 계약을 신청한 회원이 연결 회원인 계약이다.
     * [email]은 행의 이메일 칸([SalesLead.email]) 값을 넘긴다. 연락처 칸은 보지 않는다.
     * 구분(리드·고객사)과 상관없이 같은 규칙으로 본다. 이메일도 연결도 없으면 비어 있다.
     */
    fun readPersonContracts(email: String?, linkedUserId: Long?): List<SalesLeadContractDto> {
        val normalizedEmail = email?.let(CompanyIdentity::normalizeEmail)
        return salesLeadContractQueryRepository.findContracts(listOfNotNull(normalizedEmail), listOfNotNull(linkedUserId))
            .filter { SalesLeadContractMatcher.isOwnContract(normalizedEmail, linkedUserId, it.email, it.userId) }
    }

    /**
     * 여러 사람의 광고 계약을 한 번에 읽어 넘긴 순서대로 준다. 사람마다 [readPersonContracts]와 같은 규칙이다.
     * 이메일은 행의 이메일 칸 값을 넘긴다.
     */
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

    /** 칼럼 조건에 맞는 행 전부를 읽고 메모리에서 거르는 조건을 걸어 등록 역순으로 준다. */
    private fun readSearched(condition: SalesLeadManagementSearchCondition): List<SalesLead> {
        val salesLeads = salesLeadQueryRepository.findAll(condition)
        if (salesLeads.isEmpty()) return emptyList()
        val members = salesLeadMemberReader.readAllCompanyMembers()
        var matched = salesLeads
        if (condition.joined != null || condition.hasActiveDeal != null) {
            matched = overviewsOf(matched, members)
                .filter { condition.joined == null || it.joined == condition.joined }
                .filter { condition.hasActiveDeal == null || it.activeDeals.isNotEmpty() == condition.hasActiveDeal }
                .map { it.salesLead }
        }
        if (condition.memberStatus != null) {
            val statuses = salesLeadMemberReader.readStatuses(matched, members)
            matched = matched.filter { statuses[it.id] == condition.memberStatus }
        }
        return matched
    }

    private fun overviewsOf(salesLeads: List<SalesLead>, members: List<SalesLeadMemberDto>): List<SalesLeadOverviewDto> {
        if (salesLeads.isEmpty()) return emptyList()
        val membersById = members.associateBy { it.userId }
        val joinedCompanies = members
            .filter { it.status != UserStatus.WITHDRAWN }
            .mapNotNull { it.organizationName?.let(CompanyIdentity::normalizeCompanyName) }
            .filter { it.isNotEmpty() }
            .toSet()
        val linkedUserIds = salesLeadMemberReader.readLinkedUserIds(salesLeads.map { checkNotNull(it.id) })
        val contracts = salesLeadContractQueryRepository.findContracts(
            lowercaseEmails = salesLeads.mapNotNull { it.email?.let(CompanyIdentity::normalizeEmail) }.distinct(),
            userIds = linkedUserIds.values.distinct(),
        )

        return salesLeads.map { salesLead ->
            val linkedMember = linkedUserIds[salesLead.id]?.let(membersById::get)
            val own = contracts.filter {
                SalesLeadContractMatcher.isOwnContract(salesLead.email, linkedMember?.userId, it.email, it.userId)
            }
            SalesLeadOverviewDto(
                salesLead = salesLead,
                joined = (linkedMember != null && linkedMember.status != UserStatus.WITHDRAWN) ||
                    CompanyIdentity.normalizeCompanyName(salesLead.companyName) in joinedCompanies,
                linkedMember = linkedMember,
                contracts = own,
                activeDeals = own.filter { it.status in SalesLeadContractMatcher.ACTIVE_DEAL_STATUSES },
                totalPaymentAmount = own.filter { it.status == AdvertisementContractStatus.APPROVED }
                    .sumOf { (it.paymentAmount ?: 0).toLong() },
            )
        }
    }
}
