package com.ogonggo.core.enumeration.catalog

import com.ogonggo.core.enumeration.EnumField
import com.ogonggo.core.job.domain.JobRole
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.filter.AssignableTypeFilter

class EnumOptionReaderTest {

    private val enums = EnumOptionReader().readAll()

    @Test
    fun `enum 값을 선언 순서대로 이름과 라벨, 상위 값으로 제공한다`() {
        assertEquals(
            JobRole.entries.map { Triple(it.name, it.desc, it.parent.name) },
            enums.getValue("JobRole").map { Triple(it.name, it.desc, it.parent) },
        )
    }

    @Test
    fun `콘텐츠 이벤트 대상 종류에 취준고민과 모집글이 있다`() {
        assertEquals(
            listOf("JOB", "BOOTCAMP", "CONCERN", "RECRUITMENT_POST"),
            enums.getValue("ContentEventTargetType").map { it.name },
        )
    }

    @Test
    fun `콘텐츠 이벤트 종류에 공고 카드 노출이 있다`() {
        val cardImpression = enums.getValue("ContentEventType").single { it.name == "CARD_IMPRESSION" }

        assertEquals("공고 카드 노출", cardImpression.desc)
    }

    @Test
    fun `리드 단계에 컨택 실패와 완료가 있고 첫 단계의 라벨은 시작 전이다`() {
        val stages = enums.getValue("SalesLeadStage").associate { it.name to it.desc }

        assertEquals("시작 전", stages["DISCOVERED"])
        assertEquals("컨택 실패", stages["CONTACT_FAILED"])
        assertEquals("완료", stages["COMPLETED"])
        assertEquals(
            listOf("DISCOVERED", "CONTACTED", "RESPONDED", "MEETING", "ON_HOLD", "CONTACT_FAILED", "COMPLETED"),
            stages.keys.toList(),
        )
    }

    @Test
    fun `리드와 고객사 출처에 인바운드와 기존 고객이 있다`() {
        listOf("SalesLeadSource", "CustomerSource").forEach { type ->
            val sources = enums.getValue(type).associate { it.name to it.desc }

            assertEquals("인바운드", sources["INBOUND"], type)
            assertEquals("기존 고객", sources["EXISTING_CUSTOMER"], type)
        }
    }

    @Test
    fun `리드와 고객사 카테고리에 기업 인하우스와 대행사와 부트캠프가 있다`() {
        listOf("SalesLeadCategory", "CustomerCategory").forEach { type ->
            val categories = enums.getValue(type).associate { it.name to it.desc }

            assertEquals("기업 인하우스", categories["IN_HOUSE"], type)
            assertEquals("대행사", categories["AGENCY"], type)
            assertEquals("부트캠프", categories["BOOTCAMP"], type)
        }
    }

    /** core에 업무 enum을 새로 만들고 목록에 빠뜨리면 두 API 모두 그 값의 라벨을 내려 주지 못한다. */
    @Test
    fun `core의 업무 enum을 모두 제공한다`() {
        val scanner = ClassPathScanningCandidateComponentProvider(false).apply {
            addIncludeFilter(AssignableTypeFilter(EnumField::class.java))
        }
        val coreEnums = scanner.findCandidateComponents("com.ogonggo.core")
            .map { Class.forName(it.beanClassName) }
            .filter { it.isEnum }
            .map { it.simpleName }
            .toSet()

        val missing = coreEnums - enums.keys
        assertTrue(coreEnums.isNotEmpty())
        assertTrue(missing.isEmpty(), "선택지 목록에 없는 enum: $missing")
    }
}
