package com.ogonggo.core.salesboardtable.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class SalesBoardTableCustomFieldValueTest {

    private val table = SalesBoardTable(
        listOf(
            property("c_text", SalesBoardTablePropertyType.TEXT),
            property("c_url", SalesBoardTablePropertyType.URL),
            property("c_number", SalesBoardTablePropertyType.NUMBER),
            property("c_date", SalesBoardTablePropertyType.DATE),
            property("c_select", SalesBoardTablePropertyType.SELECT, "o_high", "o_low"),
            property("c_multi", SalesBoardTablePropertyType.MULTI_SELECT, *(1..60).map { "o_$it" }.toTypedArray()),
            property("c_check", SalesBoardTablePropertyType.CHECKBOX),
        ),
        emptyMap(),
    )

    @Test
    fun `텍스트는 2000자 이하의 글자다`() {
        assertValid("c_text", "", "첫 미팅", "가".repeat(SalesBoardTable.MAX_TEXT_VALUE_LENGTH))
        assertInvalid("c_text", "가".repeat(SalesBoardTable.MAX_TEXT_VALUE_LENGTH + 1), 3, true, listOf("a"))
    }

    @Test
    fun `URL 은 2048자 이하의 글자다`() {
        assertValid("c_url", "https://class101.net", "a".repeat(SalesBoardTable.MAX_URL_VALUE_LENGTH))
        assertInvalid("c_url", "a".repeat(SalesBoardTable.MAX_URL_VALUE_LENGTH + 1), 1)
    }

    @Test
    fun `숫자는 유한한 수다`() {
        assertValid("c_number", 0, -3, 1_200_000_000_000L, 1.5, BigDecimal("12.34"))
        assertInvalid("c_number", Double.NaN, Double.POSITIVE_INFINITY, "12", true)
    }

    @Test
    fun `날짜는 YYYY-MM-DD 이고 있는 날이다`() {
        assertValid("c_date", "2026-12-08", "2028-02-29")
        assertInvalid("c_date", "2026-02-30", "2026-1-8", "2026/12/08", "2026-12-08T10:00", 20261208)
    }

    @Test
    fun `선택은 그 속성 선택지의 id 하나다`() {
        assertValid("c_select", "o_high")
        assertInvalid("c_select", "o_unknown", "높음", listOf("o_high"))
    }

    @Test
    fun `다중 선택은 그 속성 선택지 id 의 겹치지 않는 목록이고 50개까지다`() {
        val ids = (1..60).map { "o_$it" }
        assertValid("c_multi", emptyList<String>(), listOf("o_1", "o_2"), ids.take(SalesBoardTable.MAX_MULTI_SELECT_VALUE_COUNT))
        assertInvalid(
            "c_multi",
            listOf("o_1", "o_1"),
            listOf("o_unknown"),
            listOf(1),
            ids.take(SalesBoardTable.MAX_MULTI_SELECT_VALUE_COUNT + 1),
            "o_1",
        )
    }

    @Test
    fun `체크박스는 참·거짓이다`() {
        assertValid("c_check", true, false)
        assertInvalid("c_check", "true", 1)
    }

    @Test
    fun `표 문서에 없는 속성은 거절하고 null 은 정의에 없는 키여도 지우기로 받는다`() {
        assertEquals("values.c_unknown", violationOf(mapOf("c_unknown" to "값")))
        assertEquals(null, violationOf(mapOf("c_unknown" to null, "c_text" to null)))
    }

    @Test
    fun `저장한 적이 없는 빈 문서는 모든 값을 거절한다`() {
        assertEquals("values.c_text", violationOf(mapOf("c_text" to "값"), SalesBoardTable.empty()))
    }

    private fun assertValid(key: String, vararg values: Any) {
        values.forEach { assertEquals(null, violationOf(mapOf(key to it)), "$key=$it") }
    }

    private fun assertInvalid(key: String, vararg values: Any) {
        values.forEach { assertEquals("values.$key", violationOf(mapOf(key to it)), "$key=$it") }
    }

    private fun violationOf(values: Map<String, Any?>, table: SalesBoardTable = this.table): String? =
        try {
            table.validateCustomFieldValues(values) { field, _ -> throw Violation(field) }
            null
        } catch (violation: Violation) {
            violation.field
        }

    private class Violation(val field: String) : RuntimeException()

    private fun property(id: String, type: SalesBoardTablePropertyType, vararg optionIds: String) =
        SalesBoardTableProperty(id, id, type, optionIds.mapIndexed { index, optionId -> SalesBoardTablePropertyOption(optionId, "선택지 $index") })
}
