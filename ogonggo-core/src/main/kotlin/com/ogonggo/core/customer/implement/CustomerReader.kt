package com.ogonggo.core.customer.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerCompanySortType
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerMemberMatcher
import com.ogonggo.core.customer.error.CustomerErrorCode
import com.ogonggo.core.customer.implement.dto.CustomerCompanyOverviewDto
import com.ogonggo.core.customer.implement.dto.CustomerCompanyPageDto
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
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

    /** 삭제되지 않은 고객사 전부. 등록 역순이다. CSV 가져오기가 중복을 가릴 때 쓴다. */
    fun readAll(): List<Customer> = customerRepository.findAllByDeletedAtIsNullOrderByIdDesc()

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

    /** 필터 칩 숫자. 가입·딜 조건은 무시하고 검색어·담당자 조건만 건다. */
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

    /**
     * 회사 단위 목록. 검색어·담당자 조건에 맞는 담당자가 한 명이라도 있는 회사를 돌려준다.
     * 가입·딜 조건은 담당자가 아니라 회사로 건다. 그래야 회사 줄에 보이는 가입 여부·딜 수와 필터 결과가 어긋나지 않는다.
     */
    fun readCompanyPage(
        condition: CustomerManagementSearchCondition,
        sort: CustomerCompanySortType,
        page: Int,
        size: Int,
    ): CustomerCompanyPageDto {
        validatePageRequest(page, size)
        val companies = companiesOf(condition)
            .filter { condition.joined == null || it.joined == condition.joined }
            .filter { condition.hasActiveDeal == null || (it.activeDealCount > 0) == condition.hasActiveDeal }
            .sortedWith(sort.comparator())
        return CustomerCompanyPageDto(
            items = companies.drop(page * size).take(size),
            page = page,
            size = size,
            totalElements = companies.size.toLong(),
            totalPages = (companies.size + size - 1) / size,
        )
    }

    /** 회사 단위 필터 칩 숫자. 가입·딜 조건은 무시하고 검색어·담당자 조건만 건다. 센 단위가 회사다. */
    fun countCompanyFilters(condition: CustomerManagementSearchCondition): CustomerFilterCountDto {
        val companies = companiesOf(condition)
        val joined = companies.count { it.joined }
        return CustomerFilterCountDto(
            total = companies.size,
            joined = joined,
            notJoined = companies.size - joined,
            activeDeal = companies.count { it.activeDealCount > 0 },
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

    private fun readSearched(condition: CustomerManagementSearchCondition): List<Customer> =
        searched(customerRepository.findAllByDeletedAtIsNullOrderByIdDesc(), condition)

    private fun searched(customers: List<Customer>, condition: CustomerManagementSearchCondition): List<Customer> {
        val keyword = condition.keyword?.trim()?.takeIf { it.isNotEmpty() }
        return customers
            .filter { condition.managerUserId == null || it.managerUserId == condition.managerUserId }
            .filter { keyword == null || it.matches(keyword) }
    }

    /** 검색어·담당자 조건에 맞는 담당자가 있는 회사 전부. 정렬은 하지 않는다. */
    private fun companiesOf(condition: CustomerManagementSearchCondition): List<CustomerCompanyOverviewDto> {
        val all = customerRepository.findAllByDeletedAtIsNullOrderByIdDesc()
        val matchedIds = searched(all, condition).mapNotNull { it.id }.toSet()
        if (matchedIds.isEmpty()) return emptyList()
        val matchedKeys = all.filter { it.id in matchedIds }.map { it.companyKey() }.toSet()
        return peopleOf(all.filter { it.companyKey() in matchedKeys })
            .groupBy { it.customer.companyKey() }
            .map { (key, people) ->
                // 같은 계약이 이메일과 연결 회원으로 여러 담당자에게 잡히므로 계약 식별자로 한 번만 센다.
                val contracts = people.flatMap { it.own }.distinctBy { it.contractId }
                CustomerCompanyOverviewDto(
                    companyKey = key,
                    companyName = people.map { it.customer }.representativeCompanyName(),
                    contactCount = people.size,
                    joined = people.any { it.joined },
                    activeDealCount = contracts.count { it.status in CustomerMemberMatcher.ACTIVE_DEAL_STATUSES },
                    totalPaymentAmount = contracts.totalPaymentAmount(),
                    contacts = people.map { it.customer }.filter { it.id in matchedIds },
                )
            }
    }

    private fun overviewsOf(
        customers: List<Customer>,
        members: List<CustomerMemberDto> = customerQueryRepository.findAllCompanyMembers(),
    ): List<CustomerOverviewDto> = peopleOf(customers, members).map { person ->
        CustomerOverviewDto(
            customer = person.customer,
            joined = person.joined,
            linkedMember = person.linkedMember,
            activeDeals = person.own.filter { it.status in CustomerMemberMatcher.ACTIVE_DEAL_STATUSES },
            totalPaymentAmount = person.own.totalPaymentAmount(),
        )
    }

    /** 담당자 한 명과 그 사람의 계약. 계약은 등록 역순이다. */
    private class Person(
        val customer: Customer,
        val joined: Boolean,
        val linkedMember: CustomerMemberDto?,
        val own: List<CustomerContractDto>,
    )

    private fun peopleOf(
        customers: List<Customer>,
        members: List<CustomerMemberDto> = customerQueryRepository.findAllCompanyMembers(),
    ): List<Person> {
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
            Person(
                customer = customer,
                joined = (linkedMember != null && linkedMember.status != UserStatus.WITHDRAWN) ||
                    CompanyIdentity.normalizeCompanyName(customer.companyName) in joinedCompanies,
                linkedMember = linkedMember,
                own = own,
            )
        }
    }

    private fun Customer.companyKey(): String =
        CompanyIdentity.normalizeCompanyName(companyName).ifEmpty { "#$id" }

    /** 가장 많이 적힌 표기, 같으면 가장 먼저 등록된(식별자가 작은) 표기. */
    private fun List<Customer>.representativeCompanyName(): String =
        groupBy { it.companyName.trim() }
            .maxWith(
                compareBy<Map.Entry<String, List<Customer>>> { it.value.size }
                    .thenByDescending { entry -> entry.value.minOf { it.id ?: Long.MAX_VALUE } },
            )
            .key

    private fun CustomerCompanySortType.comparator(): Comparator<CustomerCompanyOverviewDto> {
        val byName = compareBy<CustomerCompanyOverviewDto> { it.companyKey }
        return when (this) {
            CustomerCompanySortType.COMPANY_NAME -> byName
            CustomerCompanySortType.TOTAL_PAYMENT_DESC -> compareByDescending<CustomerCompanyOverviewDto> { it.totalPaymentAmount }.then(byName)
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
