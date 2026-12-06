package com.ogonggo.core.customer.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerMemberMatcher
import com.ogonggo.core.customer.error.CustomerErrorCode
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.customer.implement.dto.CustomerContractOwnerDto
import com.ogonggo.core.customer.implement.dto.CustomerDetailDto
import com.ogonggo.core.customer.implement.dto.CustomerFilterCountDto
import com.ogonggo.core.customer.implement.dto.CustomerMemberCandidateDto
import com.ogonggo.core.customer.implement.dto.CustomerMemberDto
import com.ogonggo.core.customer.implement.dto.CustomerOverviewDto
import com.ogonggo.core.customer.implement.dto.CustomerPageDto
import com.ogonggo.core.customer.persistence.CustomerJpaRepository
import com.ogonggo.core.customer.persistence.CustomerMemberLinkJpaRepository
import com.ogonggo.core.customer.persistence.CustomerQueryRepository
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.user.domain.UserStatus
import org.springframework.stereotype.Component

/**
 * 고객사를 읽는다. 오공고 가입·진행 중 딜·누적 거래액은 저장하지 않고 읽을 때마다 기업 회원·광고 계약과 견준다.
 *
 * 회사명은 법인 표기를 빼고 견줘야 해서 SQL로 거르지 않고, 삭제되지 않은 고객사를 전부 읽어 메모리에서 거르고 나눈다.
 * 고객사가 수십~수백 건, 기업 회원이 수십 명(2026-12 기준)이라 충분하다. 천 건을 넘기면 정규화한 회사명 칼럼을 두는 쪽으로 바꾼다.
 */
@Component
class CustomerReader internal constructor(
    private val customerRepository: CustomerJpaRepository,
    private val customerMemberLinkRepository: CustomerMemberLinkJpaRepository,
    private val customerQueryRepository: CustomerQueryRepository,
) {

    fun read(customerId: Long): Customer =
        customerRepository.findByIdAndDeletedAtIsNull(customerId)
            ?: throw EntityNotFoundException(CustomerErrorCode.CUSTOMER_NOT_FOUND)

    fun readForUpdate(customerId: Long): Customer =
        customerRepository.findByIdForUpdate(customerId)
            ?: throw EntityNotFoundException(CustomerErrorCode.CUSTOMER_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 고객사도 잠가 찾는다. */
    fun readForDelete(customerId: Long): Customer =
        customerRepository.findIncludingDeletedByIdForUpdate(customerId)
            ?: throw EntityNotFoundException(CustomerErrorCode.CUSTOMER_NOT_FOUND)

    /** 등록 역순. 가입·딜 조건은 센 값으로 거른다. */
    fun readManagementPage(condition: CustomerManagementSearchCondition, page: Int, size: Int): CustomerPageDto {
        validatePageRequest(page, size)
        val overviews = overviewsOf(readSearched(condition))
            .filter { condition.joined == null || it.joined == condition.joined }
            .filter { condition.hasActiveDeal == null || it.activeDeals.isNotEmpty() == condition.hasActiveDeal }
        val totalElements = overviews.size
        return CustomerPageDto(
            items = overviews.drop(page * size).take(size),
            page = page,
            size = size,
            totalElements = totalElements.toLong(),
            totalPages = (totalElements + size - 1) / size,
        )
    }

    /** 필터 칩 숫자. 가입·딜 조건은 무시하고 검색어·담당자·단계 조건만 건다. */
    fun countFilters(condition: CustomerManagementSearchCondition): CustomerFilterCountDto {
        val overviews = overviewsOf(readSearched(condition))
        val joined = overviews.count { it.joined }
        return CustomerFilterCountDto(
            total = overviews.size,
            joined = joined,
            notJoined = overviews.size - joined,
            activeDeal = overviews.count { it.activeDeals.isNotEmpty() },
        )
    }

    fun readDetail(customer: Customer): CustomerDetailDto {
        val customerId = checkNotNull(customer.id)
        val members = customerQueryRepository.findAllCompanyMembers()
        val overview = overviewsOf(listOf(customer), members).single()
        val candidates = if (overview.linkedMember != null) {
            emptyList()
        } else {
            members.filter { it.status != UserStatus.WITHDRAWN }.mapNotNull { member ->
                CustomerMemberMatcher.reasons(customer, member.toMatchTarget())
                    .takeIf { it.isNotEmpty() }
                    ?.let { CustomerMemberCandidateDto(member, it) }
            }
        }
        val sameCompany = customerRepository.findAllByDeletedAtIsNullOrderByIdDesc()
            .filter { it.id != customerId && CustomerMemberMatcher.isSameCompany(customer.companyName, it.companyName) }
        return CustomerDetailDto(overview, candidates, sameCompany)
    }

    /**
     * 담당자 한 명의 광고 계약을 등록 역순으로 준다. 계약 담당자 이메일이 같거나 계약을 신청한 회원이 연결 회원인 계약이다.
     * 고객사로 보내기 전의 리드도 같은 규칙으로 본다(2026-12-05). 이메일도 연결도 없으면 비어 있다.
     */
    fun readPersonContracts(email: String?, linkedUserId: Long?): List<CustomerContractDto> {
        val normalizedEmail = email?.let(CompanyIdentity::normalizeEmail)
        return customerQueryRepository.findContracts(listOfNotNull(normalizedEmail), listOfNotNull(linkedUserId))
            .filter { CustomerMemberMatcher.isOwnContract(normalizedEmail, linkedUserId, it.email, it.userId) }
    }

    /** 조건에 맞는 고객사 전부를 등록 역순으로 센 값과 함께 준다. 세일즈 보드가 쪽을 나누지 않고 쓴다. */
    fun readOverviews(condition: CustomerManagementSearchCondition): List<CustomerOverviewDto> =
        overviewsOf(readSearched(condition))

    /** 여러 사람의 광고 계약을 한 번에 읽어 넘긴 순서대로 준다. 사람마다 [readPersonContracts]와 같은 규칙이다. */
    fun readPeopleContracts(owners: List<CustomerContractOwnerDto>): List<List<CustomerContractDto>> {
        val normalized = owners.map { CustomerContractOwnerDto(it.email?.let(CompanyIdentity::normalizeEmail), it.linkedUserId) }
        val contracts = customerQueryRepository.findContracts(
            lowercaseEmails = normalized.mapNotNull { it.email }.distinct(),
            userIds = normalized.mapNotNull { it.linkedUserId }.distinct(),
        )
        return normalized.map { owner ->
            contracts.filter { CustomerMemberMatcher.isOwnContract(owner.email, owner.linkedUserId, it.email, it.userId) }
        }
    }

    private fun readSearched(condition: CustomerManagementSearchCondition): List<Customer> {
        val keyword = condition.keyword?.trim()?.takeIf { it.isNotEmpty() }
        return customerRepository.findAllByDeletedAtIsNullOrderByIdDesc()
            .filter { condition.managerUserId == null || it.managerUserId == condition.managerUserId }
            .filter { condition.stage == null || it.stage == condition.stage }
            .filter { keyword == null || it.matches(keyword) }
    }

    private fun overviewsOf(
        customers: List<Customer>,
        members: List<CustomerMemberDto> = customerQueryRepository.findAllCompanyMembers(),
    ): List<CustomerOverviewDto> {
        if (customers.isEmpty()) return emptyList()
        val membersById = members.associateBy { it.userId }
        val joinedCompanies = members
            .filter { it.status != UserStatus.WITHDRAWN }
            .mapNotNull { it.organizationName?.let(CompanyIdentity::normalizeCompanyName) }
            .filter { it.isNotEmpty() }
            .toSet()
        val linkedUserIds = customers.mapNotNull { it.id }.chunked(CHUNK_SIZE)
            .flatMap(customerMemberLinkRepository::findAllByCustomerIdIn)
            .associate { it.customerId to it.userId }
        val contracts = customerQueryRepository.findContracts(
            lowercaseEmails = customers.mapNotNull { it.email?.let(CompanyIdentity::normalizeEmail) }.distinct(),
            userIds = linkedUserIds.values.distinct(),
        )

        return customers.map { customer ->
            val linkedMember = linkedUserIds[customer.id]?.let(membersById::get)
            val own = contracts.filter {
                CustomerMemberMatcher.isOwnContract(customer.email, linkedMember?.userId, it.email, it.userId)
            }
            CustomerOverviewDto(
                customer = customer,
                joined = (linkedMember != null && linkedMember.status != UserStatus.WITHDRAWN) ||
                    CompanyIdentity.normalizeCompanyName(customer.companyName) in joinedCompanies,
                linkedMember = linkedMember,
                contracts = own,
                activeDeals = own.filter { it.status in CustomerMemberMatcher.ACTIVE_DEAL_STATUSES },
                totalPaymentAmount = own.totalPaymentAmount(),
            )
        }
    }

    private fun List<CustomerContractDto>.totalPaymentAmount(): Long =
        filter { it.status == AdvertisementContractStatus.APPROVED }
            .sumOf { (it.paymentAmount ?: 0).toLong() }

    /** 회사명·이름·이메일은 대소문자 없이 부분 일치. 숫자·하이픈·공백만인 검색어는 전화번호도 숫자만 견준다. */
    private fun Customer.matches(keyword: String): Boolean {
        val textMatched = listOfNotNull(companyName, name, email).any { it.contains(keyword, ignoreCase = true) }
        if (textMatched) return true
        if (!PHONE_KEYWORD.matches(keyword)) return false
        val digits = keyword.filter(Char::isDigit)
        return digits.isNotEmpty() && phone?.filter(Char::isDigit)?.contains(digits) == true
    }

    private companion object {
        const val CHUNK_SIZE = 500
        val PHONE_KEYWORD = Regex("^[0-9\\-\\s+]+$")
    }
}
