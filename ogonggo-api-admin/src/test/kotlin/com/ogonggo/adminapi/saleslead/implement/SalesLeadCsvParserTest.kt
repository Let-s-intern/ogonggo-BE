package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadKind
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
            " 컨택 ",하이퍼앰,,,,,,,
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray(), STAGES)

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second) = result.rows
        assertEquals(MEETING, first.stageOptionId)
        assertEquals(SalesLeadKind.LEAD, first.kind)
        assertEquals(SalesLeadContactChannel.EMAIL, first.fields.contactChannel)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2025, 11, 20), "통화 메모"), first.record)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2025, 11, 26), "미팅 확정"), first.scheduled)
        assertNull(first.fields.memo)
        assertEquals("하이퍼앰", second.fields.companyName)
        assertEquals(CONTACTED, second.stageOptionId)
        assertNull(second.fields.name)
        assertNull(second.record)
        assertNull(second.scheduled)
    }

    @Test
    fun `단계를 비우면 null(시작 전)이고, 컨택일 없는 기록은 올린 날로 두며, 날짜 없는 다음 액션은 메모 끝에 붙인다`() {
        // given
        val csv = "회사명,메모,컨택 기록,다음 액션일,다음 액션\n와디즈,기존 메모,소개서 요청함,,제안서 보내기\n하이퍼앰,,,2099-01-05,\n"

        // when
        val (wadiz, hyperam) = parser.parse(csv.toByteArray(), STAGES).rows

        // then
        assertNull(wadiz.stageOptionId)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2026, 11, 30), "소개서 요청함"), wadiz.record)
        assertNull(wadiz.scheduled)
        assertEquals("기존 메모\n다음 액션: 제안서 보내기", wadiz.fields.memo)
        assertEquals(SalesLeadImportNoteDto(LocalDate.of(2099, 1, 5), "다음 액션"), hyperam.scheduled)
    }

    @Test
    fun `이메일·전화·구분 열을 읽고, 구분은 화면 이름과 enum 이름을 받으며 비우면 리드다`() {
        // given
        val csv = """
            회사명,이메일,전화,구분
            클래스101,hanul@class101.net,010-1234-5678,고객사
            와디즈,,,CUSTOMER
            하이퍼앰,,,
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray(), STAGES)

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (hanul, wadiz, hyperam) = result.rows
        assertEquals("hanul@class101.net" to "010-1234-5678", hanul.fields.email to hanul.fields.phone)
        assertEquals(listOf(SalesLeadKind.CUSTOMER, SalesLeadKind.CUSTOMER, SalesLeadKind.LEAD), result.rows.map { it.kind })
        assertNull(wadiz.fields.email)
        assertNull(hyperam.fields.phone)
    }

    @Test
    fun `이메일·전화·구분 열이 없는 옛 양식도 읽는다`() {
        // given
        val csv = "회사명,이름,연락 채널,연락처,단계\n클래스101,김하늘,이메일,hanul@class101.net,컨택\n"

        // when
        val row = parser.parse(csv.toByteArray(), STAGES).rows.single()

        // then
        assertEquals("hanul@class101.net", row.fields.contact)
        assertNull(row.fields.email)
        assertNull(row.fields.phone)
        assertEquals(SalesLeadKind.LEAD, row.kind)
        assertEquals(CONTACTED, row.stageOptionId)
    }

    @Test
    fun `단계는 단계 옵션 이름만 받고, 없는 이름이나 enum 이름, 다른 구분 값, 길이를 넘은 전화는 행 오류다`() {
        // given
        val csv = """
            회사명,단계,구분,전화
            클래스101,계약,,
            와디즈,CONTACTED,,
            하이퍼앰,,파트너,
            셀리맥스,,,010-1234-5678-9012-3456
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray(), STAGES)

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(4, result.errors.size)
        assertEquals("2행 단계: '계약'은(는) 없는 단계입니다. (시작 전, 컨택, 미팅·제안)", result.errors[0])
        assertTrue(result.errors[1].startsWith("3행 단계: 'CONTACTED'"), result.errors[1])
        assertEquals("4행 구분: '파트너'은(는) 쓸 수 없는 값입니다. (리드, 고객사)", result.errors[2])
        assertEquals("5행 전화: 20자 이하여야 합니다.", result.errors[3])
    }

    @Test
    fun `큰따옴표 안의 쉼표와 줄바꿈은 한 칸으로 읽고 빈 행은 건너뛴다`() {
        // given
        val csv = "회사명,메모\r\n\"에코마케팅, 본사\",\"첫 줄\n둘째 줄 \"\"인용\"\"\"\r\n,\r\n비나우,\r\n"

        // when
        val result = parser.parse(csv.toByteArray(), STAGES)

        // then
        assertEquals(listOf("에코마케팅, 본사", "비나우"), result.rows.map { it.fields.companyName })
        assertEquals("첫 줄\n둘째 줄 \"인용\"", result.rows.first().fields.memo)
    }

    @Test
    fun `엑셀 기본 저장 인코딩과 UTF-8 BOM을 모두 읽는다`() {
        val csv = "회사명,이름\n클래스101,김하늘\n"

        val ms949 = parser.parse(csv.toByteArray(Charset.forName("MS949")), STAGES)
        val bom = parser.parse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray(), STAGES)

        assertEquals("김하늘", ms949.rows.single().fields.name)
        assertEquals("김하늘", bom.rows.single().fields.name)
    }

    @Test
    fun `양식에 없는 열이나 회사명 열이 없으면 파일 전체를 거절한다`() {
        val unknown = parser.parse("회사명,접촉일\n클래스101,2025-11-14\n".toByteArray(), STAGES)
        val missingCompany = parser.parse("이름\n김하늘\n".toByteArray(), STAGES)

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
        val result = parser.parse(csv.toByteArray(), STAGES)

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

        val result = parser.parse(csv.toByteArray(), STAGES)

        assertEquals(listOf("리드 행은 2000행 이하여야 합니다. (지금 2001행)"), result.errors)
    }

    private companion object {
        const val NOT_STARTED = 1L
        const val CONTACTED = 2L
        const val MEETING = 3L
        val STAGES = mapOf("시작 전" to NOT_STARTED, "컨택" to CONTACTED, "미팅·제안" to MEETING)
    }
}
