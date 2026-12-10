package com.ogonggo.core.salesdeal.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SalesDealOptionDomainTest {

    @Test
    fun `시작 값은 옛 대시보드의 딜 단계 8개이고 Drop·Fail 만 미결제에서 뺀다`() {
        val stages = SalesDealOption.initial().stages

        assertEquals(
            listOf("시작 전", "논의 진행 중", "사업 진행 중", "광고 완료", "보고 완료", "완료", "Drop", "Fail"),
            stages.map { it.name },
        )
        assertEquals(listOf("DROP", "FAIL"), stages.filter { it.excludeFromUnpaid }.map { it.id })
    }

    @Test
    fun `단계 목록은 비울 수 없다`() {
        assertEquals("stages", violationOf(emptyList()))
    }

    @Test
    fun `단계 id 는 1~40자이고 겹치지 않는다`() {
        assertEquals("stages[0].id", violationOf(listOf(stage(""))))
        assertEquals("stages[0].id", violationOf(listOf(stage("a".repeat(41)))))
        assertEquals("stages[1].id", violationOf(listOf(stage("A", "가"), stage("A", "나"))))
        assertEquals(null, violationOf(listOf(stage("a".repeat(40), "가"))))
    }

    @Test
    fun `단계 이름은 앞뒤 공백을 지운 1~30자이고 겹치지 않으며, 지운 이름으로 저장한다`() {
        assertEquals("stages[0].name", violationOf(listOf(stage("A", "  "))))
        assertEquals("stages[0].name", violationOf(listOf(stage("A", "가".repeat(31)))))
        assertEquals("stages[1].name", violationOf(listOf(stage("A", "완료"), stage("B", " 완료 "))))
        assertEquals("완료", SalesDealOption(listOf(stage("A", " 완료 "))).stages.single().name)
    }

    private fun stage(id: String, name: String = "단계 $id") = SalesDealStage(id, name, false)

    private fun violationOf(stages: List<SalesDealStage>): String? {
        var field: String? = null
        try {
            SalesDealOption.validate(stages) { invalid, _ ->
                field = invalid
                throw Violation()
            }
        } catch (_: Violation) {
        }
        return field
    }

    private class Violation : RuntimeException()
}
