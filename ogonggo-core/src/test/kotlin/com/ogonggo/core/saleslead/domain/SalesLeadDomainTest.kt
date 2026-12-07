package com.ogonggo.core.saleslead.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class SalesLeadDomainTest {

    @Test
    fun `이메일은 255자, 전화번호는 20자를 넘을 수 없다`() {
        // given
        val localPart = "a".repeat(SalesLead.MAX_EMAIL_LENGTH - "@class101.net".length)

        // when
        lead(email = "$localPart@class101.net", phone = "0".repeat(SalesLead.MAX_PHONE_LENGTH))

        // then
        assertThrows(IllegalArgumentException::class.java) { lead(email = "a$localPart@class101.net") }
        assertThrows(IllegalArgumentException::class.java) { lead(phone = "0".repeat(SalesLead.MAX_PHONE_LENGTH + 1)) }
        assertThrows(IllegalArgumentException::class.java) {
            lead().replace(
                companyName = "클래스101",
                name = null,
                title = null,
                contactChannelOptionId = null,
                contact = null,
                email = null,
                phone = "0".repeat(SalesLead.MAX_PHONE_LENGTH + 1),
                sourceOptionId = null,
                category = null,
                websiteUrl = null,
                businessNumber = null,
                managerUserId = null,
                memo = null,
            )
        }
    }

    @Test
    fun `구분은 리드에서 고객사로, 고객사에서 리드로 바꿀 수 있고 이전 구분을 돌려준다`() {
        // given
        val salesLead = lead()

        // when
        val toCustomer = salesLead.changeKind(SalesLeadKind.CUSTOMER)
        val toLead = salesLead.changeKind(SalesLeadKind.LEAD)

        // then
        assertEquals(SalesLeadKind.LEAD, toCustomer)
        assertEquals(SalesLeadKind.CUSTOMER, toLead)
        assertEquals(SalesLeadKind.LEAD, salesLead.kind)
    }

    @Test
    fun `구분을 바꿔도 단계는 그대로고, 단계를 바꾸면 이전 단계 옵션을 돌려준다`() {
        // given
        val salesLead = lead(stageOptionId = 3)

        // when
        salesLead.changeKind(SalesLeadKind.CUSTOMER)
        val previous = salesLead.changeStage(5)

        // then
        assertEquals(3L, previous)
        assertEquals(5L, salesLead.stageOptionId)
    }

    @Test
    fun `단계 옵션 식별자는 양수여야 한다`() {
        assertThrows(IllegalArgumentException::class.java) { lead(stageOptionId = 0) }
        assertThrows(IllegalArgumentException::class.java) { lead().changeStage(0) }
    }

    @Test
    fun `삭제한 리드는 구분도 단계도 바꿀 수 없다`() {
        // given
        val salesLead = lead()
        salesLead.delete(LocalDateTime.of(2026, 12, 7, 10, 0))

        // when & then
        assertThrows(IllegalStateException::class.java) { salesLead.changeKind(SalesLeadKind.CUSTOMER) }
        assertThrows(IllegalStateException::class.java) { salesLead.changeStage(2) }
        assertEquals(SalesLeadKind.LEAD, salesLead.kind)
        assertEquals(1L, salesLead.stageOptionId)
    }

    private fun lead(email: String? = null, phone: String? = null, stageOptionId: Long = 1) = SalesLead(
        companyName = "클래스101",
        name = "김하늘",
        title = null,
        contactChannelOptionId = null,
        contact = null,
        email = email,
        phone = phone,
        sourceOptionId = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        kind = SalesLeadKind.LEAD,
        stageOptionId = stageOptionId,
        managerUserId = null,
        memo = null,
    )
}
