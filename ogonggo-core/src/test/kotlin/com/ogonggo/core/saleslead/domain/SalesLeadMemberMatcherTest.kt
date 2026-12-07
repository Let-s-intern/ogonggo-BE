package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason.BUSINESS_NUMBER
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason.EMAIL
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason.EMAIL_DOMAIN
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason.NAME_AND_COMPANY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SalesLeadMemberMatcherTest {

    private val member = SalesLeadMemberMatchTarget(
        userId = 1,
        email = "HANUL@class101.net",
        notificationEmail = "notice@class101.co.kr",
        organizationName = "주식회사 클래스101",
        managerName = "김하늘",
        businessNumber = "1234567890",
    )

    @Test
    fun `이메일은 대소문자 없이 로그인·수신 이메일과 견주고 같은 회사 도메인도 근거가 된다`() {
        // when
        val byLogin = SalesLeadMemberMatcher.reasons(lead(contact = " hanul@CLASS101.net "), member)
        val byNotification = SalesLeadMemberMatcher.reasons(lead(contact = "notice@class101.co.kr"), member)
        val byDomain = SalesLeadMemberMatcher.reasons(lead(contact = "doyoon@class101.net"), member)

        // then
        assertEquals(setOf(EMAIL, EMAIL_DOMAIN), byLogin)
        assertEquals(setOf(EMAIL, EMAIL_DOMAIN), byNotification)
        assertEquals(setOf(EMAIL_DOMAIN), byDomain)
    }

    @Test
    fun `무료 메일 도메인은 같아도 근거가 아니다`() {
        // given
        val gmailMember = member.copy(email = "hanul@gmail.com", notificationEmail = null)

        // when
        val reasons = SalesLeadMemberMatcher.reasons(lead(contact = "doyoon@gmail.com"), gmailMember)

        // then
        assertEquals(emptySet<SalesLeadMemberMatchReason>(), reasons)
    }

    @Test
    fun `이름과 회사가 모두 같아야 하고 회사명은 법인 표기와 공백을 빼고 본다`() {
        // when
        val same = SalesLeadMemberMatcher.reasons(lead(companyName = "(주) 클래스101", name = "김 하늘"), member)
        val nameOnly = SalesLeadMemberMatcher.reasons(lead(companyName = "Class101", name = "김하늘"), member)

        // then
        assertEquals(setOf(NAME_AND_COMPANY), same)
        assertEquals(emptySet<SalesLeadMemberMatchReason>(), nameOnly)
    }

    @Test
    fun `사업자등록번호는 숫자만 견준다`() {
        // when
        val reasons = SalesLeadMemberMatcher.reasons(lead(businessNumber = "123-45-67890"), member)

        // then
        assertEquals(setOf(BUSINESS_NUMBER), reasons)
    }

    @Test
    fun `회사명은 법인 표기·공백·대소문자를 빼고 같으면 같은 회사다`() {
        assertTrue(SalesLeadMemberMatcher.isSameCompany("클래스101", "(주) 클래스101"))
        assertTrue(SalesLeadMemberMatcher.isSameCompany("Leaf Marketing", "주식회사 leafmarketing"))
        assertFalse(SalesLeadMemberMatcher.isSameCompany("클래스101", "클래스102"))
        assertFalse(SalesLeadMemberMatcher.isSameCompany("(주)", "주식회사"))
        assertFalse(SalesLeadMemberMatcher.isSameCompany("클래스101", null))
    }

    private fun lead(
        companyName: String = "와디즈",
        name: String? = "이도윤",
        contact: String? = null,
        businessNumber: String? = null,
    ) = SalesLeadMatchKey(
        salesLeadId = 1,
        companyName = companyName,
        name = name,
        contact = contact,
        businessNumber = businessNumber,
    )
}
