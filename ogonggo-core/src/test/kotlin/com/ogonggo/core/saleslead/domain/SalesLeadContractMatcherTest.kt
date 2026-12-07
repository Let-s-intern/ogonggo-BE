package com.ogonggo.core.saleslead.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SalesLeadContractMatcherTest {

    @Test
    fun `계약 담당자 이메일이 대소문자 없이 같거나 신청 회원이 연결 회원이면 이 사람의 계약이다`() {
        assertTrue(SalesLeadContractMatcher.isOwnContract("hanul@class101.net", null, " HANUL@Class101.net", null))
        assertTrue(SalesLeadContractMatcher.isOwnContract(null, 7, null, 7))
        assertFalse(SalesLeadContractMatcher.isOwnContract("hanul@class101.net", 7, "sj.park@class101.net", 8))
        assertFalse(SalesLeadContractMatcher.isOwnContract(null, null, null, null))
    }
}
