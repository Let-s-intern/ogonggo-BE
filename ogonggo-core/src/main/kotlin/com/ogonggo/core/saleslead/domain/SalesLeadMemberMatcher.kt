package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.companyname.domain.CompanyIdentity

/** 리드에서 회원과 견줄 값이다. */
data class SalesLeadMatchKey(
    val salesLeadId: Long,
    val companyName: String,
    val name: String?,
    val contact: String?,
    val email: String?,
    val businessNumber: String?,
)

/** 리드와 견줄 기업 회원의 값이다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
data class SalesLeadMemberMatchTarget(
    val userId: Long,
    val email: String?,
    val notificationEmail: String?,
    val organizationName: String?,
    val managerName: String?,
    val businessNumber: String?,
)

/**
 * 리드와 기업 회원이 어떤 근거로 닮았는지 본다. 자동으로 연결하지 않으므로 근거는 후보를 보여 주는 데만 쓴다.
 *
 * - 이메일: 리드의 이메일 칸이나 연락처(이메일 채널이면 거기에 이메일이 들어 있다)와 회원의 로그인·수신 이메일이 같다(대소문자 무시).
 * - 이름·회사: 담당자 이름과 회사명이 같다. 회사명은 법인 표기(`(주)`·`주식회사` 등)와 공백을 빼고 본다([CompanyIdentity]).
 * - 이메일 도메인: 같은 회사 도메인이다. 누구나 쓰는 무료 메일 도메인은 회사를 가리키지 않아 보지 않는다.
 * - 사업자등록번호: 숫자만 견준다. 회원 쪽은 숫자만 저장한다.
 */
object SalesLeadMemberMatcher {

    fun reasons(lead: SalesLeadMatchKey, member: SalesLeadMemberMatchTarget): Set<SalesLeadMemberMatchReason> {
        val reasons = linkedSetOf<SalesLeadMemberMatchReason>()
        val leadEmails = listOfNotNull(lead.email, lead.contact).mapNotNull(CompanyIdentity::normalizeEmail).distinct()
        val memberEmails = listOfNotNull(member.email, member.notificationEmail).mapNotNull(CompanyIdentity::normalizeEmail)

        if (leadEmails.any { it in memberEmails }) {
            reasons += SalesLeadMemberMatchReason.EMAIL
        }
        val leadName = lead.name?.let(CompanyIdentity::compactName)
        val memberName = member.managerName?.let(CompanyIdentity::compactName)
        val memberCompany = member.organizationName?.let(CompanyIdentity::normalizeCompanyName)
        if (!leadName.isNullOrEmpty() && leadName == memberName &&
            !memberCompany.isNullOrEmpty() && CompanyIdentity.normalizeCompanyName(lead.companyName) == memberCompany
        ) {
            reasons += SalesLeadMemberMatchReason.NAME_AND_COMPANY
        }
        val leadDomains = leadEmails.mapNotNull(CompanyIdentity::companyDomainOf)
        if (memberEmails.any { CompanyIdentity.companyDomainOf(it) in leadDomains }) {
            reasons += SalesLeadMemberMatchReason.EMAIL_DOMAIN
        }
        val leadBusinessNumber = lead.businessNumber?.filter(Char::isDigit)
        if (!leadBusinessNumber.isNullOrEmpty() && leadBusinessNumber == member.businessNumber?.filter(Char::isDigit)) {
            reasons += SalesLeadMemberMatchReason.BUSINESS_NUMBER
        }
        return reasons
    }
}
