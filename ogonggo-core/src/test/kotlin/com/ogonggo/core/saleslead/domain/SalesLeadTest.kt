package com.ogonggo.core.saleslead.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SalesLeadTest {

    @Test
    fun `이메일과 전화는 없어도 되고 있으면 받은 그대로 둔다`() {
        // when
        val empty = salesLead()
        val filled = salesLead(email = "hanul@class101.net", phone = "010.1111.2222")

        // then
        assertEquals(null, empty.email)
        assertEquals(null, empty.phone)
        assertEquals("hanul@class101.net", filled.email)
        assertEquals("010.1111.2222", filled.phone)
    }

    @Test
    fun `이메일 형식이 아니거나 길이를 넘으면 만들 수 없다`() {
        listOf("hanul", "hanul@class101", "한 울@class101.net", "", " ", "a".repeat(251) + "@b.co").forEach { email ->
            assertThrows(IllegalArgumentException::class.java, { salesLead(email = email) }, "이메일 '$email'")
        }
    }

    @Test
    fun `전화번호가 비었거나 20자를 넘으면 만들 수 없다`() {
        listOf("", " ", "0".repeat(21)).forEach { phone ->
            assertThrows(IllegalArgumentException::class.java, { salesLead(phone = phone) }, "전화 '$phone'")
        }
        assertEquals("0".repeat(20), salesLead(phone = "0".repeat(20)).phone)
    }

    @Test
    fun `통째로 바꿀 때도 같은 검증을 하고 보내지 않은 이메일과 전화는 지운다`() {
        // given
        val lead = salesLead(email = "hanul@class101.net", phone = "010-1111-2222")

        // when
        val invalid = assertThrows(IllegalArgumentException::class.java) { lead.replaceWith(email = "not-email") }
        lead.replaceWith(email = null, phone = null)

        // then
        assertEquals("이메일 형식이 올바르지 않습니다.", invalid.message)
        assertEquals(null, lead.email)
        assertEquals(null, lead.phone)
    }

    private fun salesLead(email: String? = null, phone: String? = null) = SalesLead(
        companyName = "클래스101",
        name = "김하늘",
        title = null,
        contactChannel = null,
        contact = null,
        email = email,
        phone = phone,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        stage = SalesLeadStage.DISCOVERED,
        nextActionDate = null,
        nextAction = null,
        memo = null,
    )

    private fun SalesLead.replaceWith(email: String?, phone: String? = null) = replace(
        companyName = "클래스101",
        name = "김하늘",
        title = null,
        contactChannel = null,
        contact = null,
        email = email,
        phone = phone,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        stage = SalesLeadStage.DISCOVERED,
        nextActionDate = null,
        nextAction = null,
        memo = null,
    )
}
