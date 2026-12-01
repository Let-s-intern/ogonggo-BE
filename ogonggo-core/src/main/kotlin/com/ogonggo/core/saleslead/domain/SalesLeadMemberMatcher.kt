package com.ogonggo.core.saleslead.domain

/** 리드에서 회원과 견줄 값이다. */
data class SalesLeadMatchKey(
    val salesLeadId: Long,
    val companyName: String,
    val name: String?,
    val contact: String?,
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
 * - 이메일: 리드 연락처와 회원의 로그인·수신 이메일이 같다(대소문자 무시).
 * - 이름·회사: 담당자 이름과 회사명이 같다. 회사명은 법인 표기(`(주)`·`주식회사` 등)와 공백을 빼고 본다.
 * - 이메일 도메인: 같은 회사 도메인이다. 누구나 쓰는 무료 메일 도메인은 회사를 가리키지 않아 보지 않는다.
 * - 사업자등록번호: 숫자만 견준다. 회원 쪽은 숫자만 저장한다.
 */
object SalesLeadMemberMatcher {

    fun reasons(lead: SalesLeadMatchKey, member: SalesLeadMemberMatchTarget): Set<SalesLeadMemberMatchReason> {
        val reasons = linkedSetOf<SalesLeadMemberMatchReason>()
        val leadEmail = lead.contact?.let(::emailOf)
        val memberEmails = listOfNotNull(member.email, member.notificationEmail).mapNotNull(::emailOf)

        if (leadEmail != null && leadEmail in memberEmails) {
            reasons += SalesLeadMemberMatchReason.EMAIL
        }
        val leadName = lead.name?.let(::compact)
        val memberName = member.managerName?.let(::compact)
        val memberCompany = member.organizationName?.let(::normalizeCompanyName)
        if (!leadName.isNullOrEmpty() && leadName == memberName &&
            !memberCompany.isNullOrEmpty() && normalizeCompanyName(lead.companyName) == memberCompany
        ) {
            reasons += SalesLeadMemberMatchReason.NAME_AND_COMPANY
        }
        val leadDomain = leadEmail?.let(::companyDomainOf)
        if (leadDomain != null && memberEmails.any { companyDomainOf(it) == leadDomain }) {
            reasons += SalesLeadMemberMatchReason.EMAIL_DOMAIN
        }
        val leadBusinessNumber = lead.businessNumber?.filter(Char::isDigit)
        if (!leadBusinessNumber.isNullOrEmpty() && leadBusinessNumber == member.businessNumber?.filter(Char::isDigit)) {
            reasons += SalesLeadMemberMatchReason.BUSINESS_NUMBER
        }
        return reasons
    }

    internal fun normalizeCompanyName(value: String): String =
        CORPORATE_MARKS.replace(value, "").filterNot(Char::isWhitespace).lowercase()

    private fun emailOf(value: String): String? =
        value.trim().lowercase().takeIf { EMAIL.matches(it) }

    private fun companyDomainOf(email: String): String? =
        email.substringAfterLast('@').takeIf { it !in FREE_MAIL_DOMAINS }

    private fun compact(value: String): String = value.filterNot(Char::isWhitespace).lowercase()

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val CORPORATE_MARKS = Regex("\\(주\\)|㈜|주식회사|\\(유\\)|유한회사|\\(사\\)|사단법인|재단법인")

    /** 회사가 아닌 누구나 가입하는 메일 도메인. 같아도 같은 회사라는 근거가 되지 않는다. */
    private val FREE_MAIL_DOMAINS = setOf(
        "gmail.com", "naver.com", "daum.net", "hanmail.net", "kakao.com", "nate.com", "hotmail.com",
        "outlook.com", "live.com", "msn.com", "icloud.com", "me.com", "yahoo.com", "yahoo.co.kr", "korea.com",
    )
}
