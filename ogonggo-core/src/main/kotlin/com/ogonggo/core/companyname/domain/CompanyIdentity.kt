package com.ogonggo.core.companyname.domain

/**
 * 회사·담당자가 같은지 견줄 때 쓰는 값 정리 규칙이다. 영업 리드와 고객사가 오공고 기업 회원·광고 계약과 견줄 때 함께 쓴다.
 *
 * - 회사명: 법인 표기(`(주)`·`주식회사` 등)와 공백을 빼고 소문자로 본다.
 * - 이메일: 앞뒤 공백을 지우고 소문자로 본다. 이메일 모양이 아니면 없는 값이다.
 * - 회사 이메일 도메인: 누구나 쓰는 무료 메일 도메인은 회사를 가리키지 않아 없는 값이다.
 * - 사람 이름: 공백을 빼고 소문자로 본다.
 */
object CompanyIdentity {

    fun normalizeCompanyName(value: String): String =
        CORPORATE_MARKS.replace(value, "").filterNot(Char::isWhitespace).lowercase()

    fun normalizeEmail(value: String): String? =
        value.trim().lowercase().takeIf { EMAIL.matches(it) }

    /** [email]은 [normalizeEmail]을 거친 값이다. */
    fun companyDomainOf(email: String): String? =
        email.substringAfterLast('@').takeIf { it !in FREE_MAIL_DOMAINS }

    fun compactName(value: String): String = value.filterNot(Char::isWhitespace).lowercase()

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val CORPORATE_MARKS = Regex("\\(주\\)|㈜|주식회사|\\(유\\)|유한회사|\\(사\\)|사단법인|재단법인")

    /** 회사가 아닌 누구나 가입하는 메일 도메인. 같아도 같은 회사라는 근거가 되지 않는다. */
    private val FREE_MAIL_DOMAINS = setOf(
        "gmail.com", "naver.com", "daum.net", "hanmail.net", "kakao.com", "nate.com", "hotmail.com",
        "outlook.com", "live.com", "msn.com", "icloud.com", "me.com", "yahoo.com", "yahoo.co.kr", "korea.com",
    )
}
