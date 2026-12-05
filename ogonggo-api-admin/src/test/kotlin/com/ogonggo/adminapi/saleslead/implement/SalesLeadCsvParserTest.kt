package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportNoteDto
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
    fun `양식대로 쓴 행을 리드로 바꾸고, 컨택 기록은 기록 메모로 다음 액션은 예정 메모로 나눈다`() {
        // given
        val csv = """
            단계,회사명,이름,연락 채널,연락처,다음 액션일,다음 액션,컨택일,컨택 기록
            미팅·제안,클래스101,김하늘,이메일,hanul@class101.net,2025.11.26,미팅 확정,2025/11/20,통화 메모
            CONTACTED,하이퍼앰,,,,,,,
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second) = result.rows
        assertEquals(SalesLeadStage.MEETING, first.stage)
        assertEquals(SalesLeadContactChannel.EMAIL, first.fields.contactChannel)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2025, 11, 20), "통화 메모"), first.record)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2025, 11, 26), "미팅 확정"), first.scheduled)
        assertNull(first.fields.memo)
        assertEquals("하이퍼앰", second.fields.companyName)
        assertEquals(SalesLeadStage.CONTACTED, second.stage)
        assertNull(second.fields.name)
        assertNull(second.record)
        assertNull(second.scheduled)
    }

    @Test
    fun `단계를 비우면 발굴이고, 컨택일 없는 기록은 올린 날로 두며, 날짜 없는 다음 액션은 메모 끝에 붙인다`() {
        // given
        val csv = "회사명,메모,컨택 기록,다음 액션일,다음 액션\n와디즈,기존 메모,소개서 요청함,,제안서 보내기\n하이퍼앰,,,2099-01-05,\n"

        // when
        val (wadiz, hyperam) = parser.parse(csv.toByteArray()).rows

        // then
        assertEquals(SalesLeadStage.DISCOVERED, wadiz.stage)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2026, 11, 30), "소개서 요청함"), wadiz.record)
        assertNull(wadiz.scheduled)
        assertEquals("기존 메모\n다음 액션: 제안서 보내기", wadiz.fields.memo)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2099, 1, 5), "다음 액션"), hyperam.scheduled)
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
