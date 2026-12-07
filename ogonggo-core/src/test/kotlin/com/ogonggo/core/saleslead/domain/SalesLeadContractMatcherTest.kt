package com.ogonggo.core.saleslead.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SalesLeadContractMatcherTest {

    @Test
    fun `연결 회원이 신청한 계약만 이 사람의 계약이고 연결 회원이 없으면 어떤 계약도 아니다`() {
        assertTrue(SalesLeadContractMatcher.isOwnContract(7, 7))
        assertFalse(SalesLeadContractMatcher.isOwnContract(7, 8))
        assertFalse(SalesLeadContractMatcher.isOwnContract(7, null))
        assertFalse(SalesLeadContractMatcher.isOwnContract(null, null))
        assertFalse(SalesLeadContractMatcher.isOwnContract(null, 7))
    }
}
