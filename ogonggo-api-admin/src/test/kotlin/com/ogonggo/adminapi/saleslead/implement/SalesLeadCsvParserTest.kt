package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.Charset
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SalesLeadCsvParserTest {

    private val parser = SalesLeadCsvParser(
        Clock.fixed(Instant.parse("2026-11-30T01:00:00Z"), ZoneId.of("Asia/Seoul")),
    )

    @Test
    fun `양식대로 쓴 행을 리드로 바꾸고 선택지는 화면 라벨과 이름을 모두 받는다`() {
        // given
        val csv = """
            단계,회사명,이름,연락 채널,연락처,다음 액션일,컨택일,컨택 기록
            미팅·제안,클래스101,김하늘,이메일,hanul@class101.net,2025.11.26,2025/11/20,통화 메모
            CONTACTED,하이퍼앰,,,,,,
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second) = result.rows
        assertEquals(SalesLeadStage.MEETING, first.fields.stage)
        assertEquals(SalesLeadContactChannel.EMAIL, first.fields.contactChannel)
        assertEquals(LocalDate.of(2025, 11, 26), first.fields.nextActionDate)
        assertEquals(LocalDate.of(2025, 11, 20), first.activity?.contactedDate)
        assertEquals("통화 메모", first.activity?.content)
        assertEquals("하이퍼앰", second.fields.companyName)
        assertEquals(SalesLeadStage.CONTACTED, second.fields.stage)
        assertNull(second.fields.name)
        assertNull(second.activity)
    }

    @Test
    fun `단계를 비우면 시작 전이고 컨택일 없는 기록은 올린 날로 둔다`() {
        val result = parser.parse("회사명,컨택 기록\n와디즈,소개서 요청함\n".toByteArray())

        assertEquals(SalesLeadStage.DISCOVERED, result.rows.single().fields.stage)
        assertEquals(LocalDate.of(2026, 11, 30), result.rows.single().activity?.contactedDate)
    }

    @Test
    fun `이메일과 전화 열을 읽고 새 단계와 출처와 카테고리는 화면 라벨과 이름을 모두 받는다`() {
        // given
        val csv = """
            회사명,이메일,전화,단계,출처,카테고리
            클래스101,hanul@class101.net,010.1111.2222,컨택 실패,인바운드,기업 인하우스
            와디즈,,010-3333-4444,COMPLETED,EXISTING_CUSTOMER,AGENCY
            하이퍼앰,,,완료,기존 고객,부트캠프
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second, third) = result.rows.map { it.fields }
        assertEquals("hanul@class101.net", first.email)
        assertEquals("010.1111.2222", first.phone)
        assertEquals(SalesLeadStage.CONTACT_FAILED, first.stage)
        assertEquals(SalesLeadSource.INBOUND, first.source)
        assertEquals(SalesLeadCategory.IN_HOUSE, first.category)
        assertNull(second.email)
        assertEquals("010-3333-4444", second.phone)
        assertEquals(SalesLeadStage.COMPLETED, second.stage)
        assertEquals(SalesLeadSource.EXISTING_CUSTOMER, second.source)
        assertEquals(SalesLeadCategory.AGENCY, second.category)
        assertEquals(SalesLeadStage.COMPLETED, third.stage)
        assertEquals(SalesLeadSource.EXISTING_CUSTOMER, third.source)
        assertEquals(SalesLeadCategory.BOOTCAMP, third.category)
    }

    @Test
    fun `이메일 형식이 아니거나 전화가 20자를 넘으면 행 번호와 열로 알린다`() {
        // given
        val csv = "회사명,이메일,전화\n클래스101,hanul@class101,010\n와디즈,doyoon@wadiz.com,${"0".repeat(21)}\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(2, result.errors.size)
        assertTrue(result.errors[0].startsWith("2행 이메일: 'hanul@class101'"), result.errors[0])
        assertEquals("3행 전화: 20자 이하여야 합니다.", result.errors[1])
    }

    @Test
    fun `큰따옴표 안의 쉼표와 줄바꿈은 한 칸으로 읽고 빈 행은 건너뛴다`() {
        // given
        val csv = "회사명,메모\r\n\"에코마케팅, 본사\",\"첫 줄\n둘째 줄 \"\"인용\"\"\"\r\n,\r\n비나우,\r\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(listOf("에코마케팅, 본사", "비나우"), result.rows.map { it.fields.companyName })
        assertEquals("첫 줄\n둘째 줄 \"인용\"", result.rows.first().fields.memo)
    }

    @Test
    fun `엑셀 기본 저장 인코딩과 UTF-8 BOM을 모두 읽는다`() {
        val csv = "회사명,이름\n클래스101,김하늘\n"

        val ms949 = parser.parse(csv.toByteArray(Charset.forName("MS949")))
        val bom = parser.parse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray())

        assertEquals("김하늘", ms949.rows.single().fields.name)
        assertEquals("김하늘", bom.rows.single().fields.name)
    }

    @Test
    fun `양식에 없는 열이나 회사명 열이 없으면 파일 전체를 거절한다`() {
        val unknown = parser.parse("회사명,접촉일\n클래스101,2025-11-14\n".toByteArray())
        val missingCompany = parser.parse("이름\n김하늘\n".toByteArray())

        assertTrue(unknown.errors.single().startsWith("양식에 없는 열이 있습니다: 접촉일"))
        assertEquals(listOf("필수 열 '회사명'이 없습니다."), missingCompany.errors)
        assertTrue(unknown.rows.isEmpty() && missingCompany.rows.isEmpty())
    }

    @Test
    fun `잘못된 행이 하나라도 있으면 행을 돌려주지 않고 모든 문제를 행 번호와 열로 알린다`() {
        // given
        val csv = """
            회사명,연락 채널,다음 액션일
            클래스101,이메일,2025-11-14
            ,팩스,25.11.14
            와디즈,,2025-02-30
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(4, result.errors.size)
        assertEquals("3행 회사명: 비어 있습니다.", result.errors[0])
        assertTrue(result.errors[1].startsWith("3행 연락 채널: '팩스'"))
        assertTrue(result.errors[2].startsWith("3행 다음 액션일: '25.11.14'"))
        assertTrue(result.errors[3].startsWith("4행 다음 액션일: '2025-02-30'"))
    }

    @Test
    fun `리드 행이 2000개를 넘으면 거절한다`() {
        val csv = "회사명\n" + (1..2001).joinToString("\n") { "회사$it" }

        val result = parser.parse(csv.toByteArray())

        assertEquals(listOf("리드 행은 2000행 이하여야 합니다. (지금 2001행)"), result.errors)
    }
}
