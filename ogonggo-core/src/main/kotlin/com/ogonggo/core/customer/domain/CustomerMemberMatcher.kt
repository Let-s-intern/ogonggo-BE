package com.ogonggo.core.customer.domain

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.companyname.domain.CompanyIdentity

/** 고객사 담당자와 견줄 기업 회원의 값이다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
data class CustomerMemberMatchTarget(
    val email: String?,
    val notificationEmail: String?,
    val organizationName: String?,
    val managerName: String?,
)

/**
 * 고객사 담당자와 오공고 기업 회원·광고 계약이 같은 회사·사람인지 본다. 값 정리는 [CompanyIdentity]를 따른다.
 *
 * - 오공고 가입: 회사명이 같은 기업 회원이 있다(회사 기준, 2026-12-01 요청).
 * - 이 사람의 계약: 계약 담당자 이메일이 같거나 계약을 신청한 회원이 이 담당자에게 연결한 회원이다(사람 기준, 2026-12-01 결정).
 *   비즈니스 공고 계약은 이메일 없이 회원만 있어서 둘째 조건이 필요하다.
 * - 회원 후보: 이메일, 이름·회사, 같은 회사 이메일 도메인 중 하나가 맞는다. 자동으로 잇지 않는다.
 */
object CustomerMemberMatcher {

    /** 진행 중 딜로 보는 계약 상태. 반려는 끝난 계약이다. */
    val ACTIVE_DEAL_STATUSES: Set<AdvertisementContractStatus> =
        setOf(AdvertisementContractStatus.REQUESTED, AdvertisementContractStatus.NEGOTIATING)

    fun isSameCompany(companyName: String, otherCompanyName: String?): Boolean {
        if (otherCompanyName == null) return false
        val normalized = CompanyIdentity.normalizeCompanyName(companyName)
        return normalized.isNotEmpty() && normalized == CompanyIdentity.normalizeCompanyName(otherCompanyName)
    }

    fun isOwnContract(customerEmail: String?, linkedUserId: Long?, contractEmail: String?, contractUserId: Long?): Boolean {
        val email = customerEmail?.let(CompanyIdentity::normalizeEmail)
        val sameEmail = email != null && email == contractEmail?.let(CompanyIdentity::normalizeEmail)
        val sameMember = linkedUserId != null && linkedUserId == contractUserId
        return sameEmail || sameMember
    }

    fun reasons(customer: Customer, member: CustomerMemberMatchTarget): Set<CustomerMemberMatchReason> {
        val reasons = linkedSetOf<CustomerMemberMatchReason>()
        val customerEmail = customer.email?.let(CompanyIdentity::normalizeEmail)
        val memberEmails = listOfNotNull(member.email, member.notificationEmail).mapNotNull(CompanyIdentity::normalizeEmail)

        if (customerEmail != null && customerEmail in memberEmails) {
            reasons += CustomerMemberMatchReason.EMAIL
        }
        val customerName = customer.name?.let(CompanyIdentity::compactName)
        val memberName = member.managerName?.let(CompanyIdentity::compactName)
        if (!customerName.isNullOrEmpty() && customerName == memberName && isSameCompany(customer.companyName, member.organizationName)) {
            reasons += CustomerMemberMatchReason.NAME_AND_COMPANY
        }
        val customerDomain = customerEmail?.let(CompanyIdentity::companyDomainOf)
        if (customerDomain != null && memberEmails.any { CompanyIdentity.companyDomainOf(it) == customerDomain }) {
            reasons += CustomerMemberMatchReason.EMAIL_DOMAIN
        }
        return reasons
    }
}
