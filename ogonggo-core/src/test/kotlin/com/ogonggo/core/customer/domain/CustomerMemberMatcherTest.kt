package com.ogonggo.core.customer.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CustomerMemberMatcherTest {

    @Test
    fun `회사명은 법인 표기·공백·대소문자를 빼고 같으면 같은 회사다`() {
        assertTrue(CustomerMemberMatcher.isSameCompany("클래스101", "(주) 클래스101"))
        assertTrue(CustomerMemberMatcher.isSameCompany("Leaf Marketing", "주식회사 leafmarketing"))
        assertFalse(CustomerMemberMatcher.isSameCompany("클래스101", "클래스102"))
        assertFalse(CustomerMemberMatcher.isSameCompany("(주)", "주식회사"))
        assertFalse(CustomerMemberMatcher.isSameCompany("클래스101", null))
    }

    @Test
    fun `계약 담당자 이메일이 대소문자 없이 같거나 신청 회원이 연결 회원이면 이 사람의 계약이다`() {
        assertTrue(CustomerMemberMatcher.isOwnContract("hanul@class101.net", null, " HANUL@Class101.net", null))
        assertTrue(CustomerMemberMatcher.isOwnContract(null, 7, null, 7))
        assertFalse(CustomerMemberMatcher.isOwnContract("hanul@class101.net", 7, "sj.park@class101.net", 8))
        assertFalse(CustomerMemberMatcher.isOwnContract(null, null, null, null))
    }

    @Test
    fun `회원 후보 근거는 이메일·이름과 회사·회사 이메일 도메인이다`() {
        // given
        val member = CustomerMemberMatchTarget(
            email = "hanul@class101.net",
            notificationEmail = null,
            organizationName = "주식회사 클래스101",
            managerName = "김 하늘",
        )

        // when
        val reasons = CustomerMemberMatcher.reasons(customer(name = "김하늘", email = "HANUL@class101.net"), member)
        val colleague = CustomerMemberMatcher.reasons(customer(name = "박서준", email = "sj.park@class101.net"), member)
        val freeMail = CustomerMemberMatcher.reasons(
            customer(name = "박서준", email = "sj@gmail.com"),
            member.copy(email = "hanul@gmail.com"),
        )

        // then
        assertEquals(
            setOf(CustomerMemberMatchReason.EMAIL, CustomerMemberMatchReason.NAME_AND_COMPANY, CustomerMemberMatchReason.EMAIL_DOMAIN),
            reasons,
        )
        assertEquals(setOf(CustomerMemberMatchReason.EMAIL_DOMAIN), colleague)
        assertEquals(emptySet<CustomerMemberMatchReason>(), freeMail)
    }

    private fun customer(name: String, email: String): Customer = Customer(
        companyName = "클래스101",
        name = name,
        title = null,
        email = email,
        phone = null,
        source = null,
        category = null,
        managerUserId = null,
        memo = null,
    )
}
