package com.ogonggo.core.salesdeal.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SalesDealDomainTest {

    @Test
    fun `기간 종료일은 시작일보다 앞일 수 없고, 하나만 있거나 같은 날이면 된다`() {
        assertThrows(IllegalArgumentException::class.java) {
            deal(periodStartDate = LocalDate.of(2026, 12, 10), periodEndDate = LocalDate.of(2026, 12, 9))
        }
        deal(periodStartDate = LocalDate.of(2026, 12, 10), periodEndDate = LocalDate.of(2026, 12, 10))
        deal(periodStartDate = null, periodEndDate = LocalDate.of(2026, 12, 9))
    }

    @Test
    fun `결제 금액은 0 이상이고 이름과 단계는 비울 수 없다`() {
        assertThrows(IllegalArgumentException::class.java) { deal(paymentAmount = -1) }
        assertThrows(IllegalArgumentException::class.java) { deal(name = " ") }
        assertThrows(IllegalArgumentException::class.java) { deal(stageId = "") }
        assertEquals(0L, deal(paymentAmount = 0).paymentAmount)
    }

    @Test
    fun `사용자 속성 값은 보낸 키만 합치고 null 은 그 키를 지운다`() {
        // given
        val deal = deal(customFields = mapOf("c_type" to "o_edu", "c_invoice" to "o_planned"))

        // when
        deal.mergeCustomFields(mapOf("c_type" to "o_hire", "c_invoice" to null, "c_check" to true))

        // then
        assertEquals(mapOf("c_type" to "o_hire", "c_check" to true), deal.customFields)
    }

    @Test
    fun `지운 딜은 바꿀 수 없고 다시 지워도 처음 삭제 일시를 지킨다`() {
        // given
        val deal = deal()
        val first = LocalDateTime.of(2026, 12, 9, 10, 0)

        // when
        deal.delete(first)
        deal.delete(first.plusHours(1))

        // then
        assertEquals(first, deal.deletedAt)
        assertThrows(IllegalStateException::class.java) { deal.mergeCustomFields(mapOf("c_type" to "o_edu")) }
    }

    private fun deal(
        name: String = "취업 특강 6월",
        stageId: String = "NOT_STARTED",
        periodStartDate: LocalDate? = null,
        periodEndDate: LocalDate? = null,
        paymentAmount: Long? = null,
        customFields: Map<String, Any> = emptyMap(),
    ) = SalesDeal(
        salesLeadId = 1,
        name = name,
        stageId = stageId,
        periodStartDate = periodStartDate,
        periodEndDate = periodEndDate,
        managerUserId = null,
        memo = null,
        legacyId = null,
        paymentAmount = paymentAmount,
        paid = false,
        paidDate = null,
        customFields = customFields,
    )
}
