package com.ogonggo.core.salesboardtable.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SalesBoardTableDomainTest {

    @Test
    fun `규칙에 맞는 문서는 통과하고 이름은 앞뒤 공백을 지워 저장한다`() {
        // given
        val properties = listOf(
            property("c_priority", "  우선순위 ", SalesBoardTablePropertyType.SELECT, listOf(option("o_high", " 높음 "), option("o_low", "낮음"))),
            property("c_" + "a".repeat(40), "가".repeat(SalesBoardTable.MAX_PROPERTY_NAME_LENGTH), SalesBoardTablePropertyType.TEXT),
        )

        // when
        val violation = violationOf(properties)
        val table = SalesBoardTable(properties, mapOf("order" to listOf("c_priority"), "hidden" to emptyList<String>()))

        // then
        assertEquals(null, violation)
        assertEquals("우선순위", table.properties[0].name)
        assertEquals(listOf("높음", "낮음"), table.properties[0].options.map { it.name })
    }

    @Test
    fun `속성은 50개까지다`() {
        val properties = (1..SalesBoardTable.MAX_PROPERTY_COUNT + 1).map { property("c_$it") }

        assertEquals("properties", violationOf(properties))
        assertEquals(null, violationOf(properties.take(SalesBoardTable.MAX_PROPERTY_COUNT)))
    }

    @Test
    fun `속성 id 는 c_ 로 시작하는 42자 이하의 영문·숫자·_·- 여야 한다`() {
        listOf("priority", "o_priority", "c_우선", "c_a b", "c_" + "a".repeat(41), "").forEach { id ->
            assertEquals("properties[0].id", violationOf(listOf(property(id))), id)
        }
    }

    @Test
    fun `속성 id 는 문서 안에서 겹치지 않는다`() {
        assertEquals("properties[1].id", violationOf(listOf(property("c_a"), property("c_a"))))
    }

    @Test
    fun `속성 이름은 앞뒤 공백을 빼고 1자 이상 50자 이하다`() {
        assertEquals("properties[0].name", violationOf(listOf(property("c_a", name = "   "))))
        assertEquals("properties[0].name", violationOf(listOf(property("c_a", name = "가".repeat(51)))))
        assertEquals(null, violationOf(listOf(property("c_a", name = " " + "가".repeat(50) + " "))))
    }

    @Test
    fun `선택지는 100개까지다`() {
        val options = (1..SalesBoardTable.MAX_OPTION_COUNT + 1).map { option("o_$it", "선택지 $it") }

        assertEquals("properties[0].options", violationOf(listOf(property("c_a", options = options))))
    }

    @Test
    fun `선택지 id 는 o_ 로 시작하는 42자 이하의 영문·숫자·_·- 이고 속성 안에서 겹치지 않는다`() {
        assertEquals("properties[0].options[0].id", violationOf(listOf(property("c_a", options = listOf(option("c_high", "높음"))))))
        assertEquals(
            "properties[0].options[0].id",
            violationOf(listOf(property("c_a", options = listOf(option("o_" + "a".repeat(41), "높음"))))),
        )
        assertEquals(
            "properties[0].options[1].id",
            violationOf(listOf(property("c_a", options = listOf(option("o_a", "높음"), option("o_a", "낮음"))))),
        )
    }

    @Test
    fun `선택지 이름은 1자 이상 30자 이하이고 속성 안에서 겹치지 않는다`() {
        assertEquals("properties[0].options[0].name", violationOf(listOf(property("c_a", options = listOf(option("o_a", " "))))))
        assertEquals(
            "properties[0].options[0].name",
            violationOf(listOf(property("c_a", options = listOf(option("o_a", "가".repeat(31)))))),
        )
        assertEquals(
            "properties[0].options[1].name",
            violationOf(listOf(property("c_a", options = listOf(option("o_a", "높음"), option("o_b", " 높음"))))),
        )
    }

    @Test
    fun `다른 속성의 선택지와는 id 도 이름도 겹쳐도 된다`() {
        val properties = listOf(
            property("c_a", options = listOf(option("o_a", "높음"))),
            property("c_b", options = listOf(option("o_a", "높음"))),
        )

        assertEquals(null, violationOf(properties))
    }

    @Test
    fun `뷰 설정은 JSON 으로 64KB 이하다`() {
        // given
        val overhead = """{"memo":""}""".length + 2
        val fits = mapOf("memo" to "a".repeat(SalesBoardTable.MAX_VIEW_SETTINGS_BYTES - overhead + 2))
        val tooLarge = mapOf("memo" to "a".repeat(SalesBoardTable.MAX_VIEW_SETTINGS_BYTES))

        // when & then
        assertEquals(null, violationOf(emptyList(), fits))
        assertEquals("view", violationOf(emptyList(), tooLarge))
    }

    @Test
    fun `규칙을 어긴 문서는 엔티티로 만들거나 바꿀 수 없다`() {
        assertThrows(IllegalArgumentException::class.java) { SalesBoardTable(listOf(property("x")), emptyMap()) }
        assertThrows(IllegalArgumentException::class.java) {
            SalesBoardTable.empty().replace(listOf(property("c_a"), property("c_a")), emptyMap())
        }
    }

    private fun violationOf(properties: List<SalesBoardTableProperty>, view: Map<String, Any?> = emptyMap()): String? =
        try {
            SalesBoardTable.validate(properties, view) { field, _ -> throw Violation(field) }
            null
        } catch (violation: Violation) {
            violation.field
        }

    private class Violation(val field: String) : RuntimeException()

    private fun property(
        id: String,
        name: String = "속성",
        type: SalesBoardTablePropertyType = SalesBoardTablePropertyType.SELECT,
        options: List<SalesBoardTablePropertyOption> = emptyList(),
    ) = SalesBoardTableProperty(id, name, type, options)

    private fun option(id: String, name: String) = SalesBoardTablePropertyOption(id, name)
}
