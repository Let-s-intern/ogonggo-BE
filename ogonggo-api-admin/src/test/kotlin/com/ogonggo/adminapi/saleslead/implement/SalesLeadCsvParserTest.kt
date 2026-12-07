package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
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
        val result = parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second) = result.rows
        assertEquals(MEETING, first.stageOptionId)
        assertEquals(SalesLeadKind.LEAD, first.kind)
        assertEquals(SalesLeadContactDto(EMAIL_CHANNEL, "hanul@class101.net"), first.contact)
        assertNull(second.contact)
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
        val (wadiz, hyperam) = parse(csv.toByteArray()).rows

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
        val result = parse(csv.toByteArray())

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
        val row = parse(csv.toByteArray()).rows.single()

        // then
        assertEquals(SalesLeadContactDto(EMAIL_CHANNEL, "hanul@class101.net"), row.contact)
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
        val result = parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(4, result.errors.size)
        assertEquals("2행 단계: '계약'은(는) 없는 단계입니다. (시작 전, 컨택, 미팅·제안)", result.errors[0])
        assertTrue(result.errors[1].startsWith("3행 단계: 'CONTACTED'"), result.errors[1])
        assertEquals("4행 구분: '파트너'은(는) 쓸 수 없는 값입니다. (리드, 고객사)", result.errors[2])
        assertEquals("5행 전화: 20자 이하여야 합니다.", result.errors[3])
    }

    @Test
    fun `첫 연락 수단은 옵션 이름(앞뒤 공백 무시)으로 찾고 비우면 null이며 예전 열 이름 출처도 같은 열로 읽는다`() {
        // given
        val renamed = "회사명,첫 연락 수단,연락 채널\n클래스101, 콜드콜 ,링크드인\n와디즈,,\n"
        val legacy = "회사명,출처,연락 채널\n클래스101, 콜드콜 ,링크드인\n와디즈,,\n"

        // when
        val results = listOf(renamed, legacy).map { parse(it.toByteArray()) }

        // then
        results.forEach { result ->
            assertEquals(emptyList<String>(), result.errors)
            val (class101, wadiz) = result.rows
            assertEquals(COLD_CALL, class101.fields.sourceOptionId)
            assertNull(wadiz.fields.sourceOptionId)
        }
    }

    @Test
    fun `첫 연락 수단 열과 예전 출처 열이 함께 있으면 같은 열이 두 번 있는 것이다`() {
        // when
        val result = parse("회사명,첫 연락 수단,출처\n클래스101,콜드콜,콜드콜\n".toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(listOf("같은 열이 두 번 있습니다: 첫 연락 수단"), result.errors)
    }

    @Test
    fun `첫 연락 수단·추가 연락수단의 없는 이름과 예전 enum 이름은 고를 수 있는 이름을 담아 행 오류다`() {
        // given
        val csv = "회사명,출처,연락 채널,연락처\n클래스101,COLD_EMAIL,EMAIL,a\n와디즈,전시회,팩스,b\n"

        // when
        val result = parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(
            listOf(
                "2행 추가 연락수단: 'EMAIL'은(는) 없는 추가 연락수단입니다. (이메일, 링크드인, 기타)",
                "2행 첫 연락 수단: 'COLD_EMAIL'은(는) 없는 첫 연락 수단입니다. (콜드 메일, 콜드콜)",
                "3행 추가 연락수단: '팩스'은(는) 없는 추가 연락수단입니다. (이메일, 링크드인, 기타)",
                "3행 첫 연락 수단: '전시회'은(는) 없는 첫 연락 수단입니다. (콜드 메일, 콜드콜)",
            ),
            result.errors,
        )
    }

    @Test
    fun `추가 연락수단·추가 연락처는 한 줄로 읽고, 종류가 비면 기타이며 종류만 있고 값이 없으면 버린다`() {
        // given
        val csv = "회사명,추가 연락수단,추가 연락처\n클래스101,링크드인, linkedin.com/in/hanul \n와디즈,,doyoon\n셀리맥스,링크드인,\n하이퍼앰,없는 종류,\n"

        // when
        val result = parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        assertEquals(
            listOf(SalesLeadContactDto(LINKEDIN_CHANNEL, "linkedin.com/in/hanul"), SalesLeadContactDto(ETC_CHANNEL, "doyoon"), null, null),
            result.rows.map { it.contact },
        )
    }

    @Test
    fun `카테고리는 옵션 이름으로 찾고 예전 enum 이름도 받으며 없는 이름은 행 오류다`() {
        // given
        val csv = "회사명,카테고리\n클래스101, 대행사 \n와디즈,EDUCATION_PLATFORM\n셀리맥스,etc\n하이퍼앰,교육 플랫폼\n에코,\n"

        // when
        val rows = parse(csv.toByteArray()).rows
        val unknown = parse("회사명,카테고리\n클래스101,부트캠프\n".toByteArray())

        // then
        assertEquals(listOf(AGENCY_CATEGORY, PLATFORM_CATEGORY, ETC_CATEGORY, PLATFORM_CATEGORY, null), rows.map { it.fields.categoryOptionId })
        assertEquals(listOf("2행 카테고리: '부트캠프'은(는) 없는 카테고리입니다. (교육 플랫폼, 기타, 대행사)"), unknown.errors)
    }

    @Test
    fun `종류 없이 추가 연락처만 있는데 기타 옵션이 없으면 행 오류다`() {
        // when
        val result = parser.parse("회사명,연락처\n클래스101,hanul\n".toByteArray(), STAGES, SOURCES, mapOf("이메일" to EMAIL_CHANNEL), CATEGORIES)

        // then
        assertEquals(listOf("2행 추가 연락수단: 비어 있고 '기타' 옵션이 없습니다."), result.errors)
    }

    @Test
    fun `큰따옴표 안의 쉼표와 줄바꿈은 한 칸으로 읽고 빈 행은 건너뛴다`() {
        // given
        val csv = "회사명,메모\r\n\"에코마케팅, 본사\",\"첫 줄\n둘째 줄 \"\"인용\"\"\"\r\n,\r\n비나우,\r\n"

        // when
        val result = parse(csv.toByteArray())

        // then
        assertEquals(listOf("에코마케팅, 본사", "비나우"), result.rows.map { it.fields.companyName })
        assertEquals("첫 줄\n둘째 줄 \"인용\"", result.rows.first().fields.memo)
    }

    @Test
    fun `엑셀 기본 저장 인코딩과 UTF-8 BOM을 모두 읽는다`() {
        val csv = "회사명,이름\n클래스101,김하늘\n"

        val ms949 = parse(csv.toByteArray(Charset.forName("MS949")))
        val bom = parse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray())

        assertEquals("김하늘", ms949.rows.single().fields.name)
        assertEquals("김하늘", bom.rows.single().fields.name)
    }

    @Test
    fun `양식에 없는 열이나 회사명 열이 없으면 파일 전체를 거절한다`() {
        val unknown = parse("회사명,접촉일\n클래스101,2025-11-14\n".toByteArray())
        val missingCompany = parse("이름\n김하늘\n".toByteArray())

        assertTrue(unknown.errors.single().startsWith("양식에 없는 열이 있습니다: 접촉일"))
        assertEquals(listOf("필수 열 '회사명'이 없습니다."), missingCompany.errors)
        assertTrue(unknown.rows.isEmpty() && missingCompany.rows.isEmpty())
    }

    @Test
    fun `잘못된 행이 하나라도 있으면 행을 돌려주지 않고 모든 문제를 행 번호와 열로 알린다`() {
        // given
        val csv = """
            회사명,연락 채널,연락처,다음 액션일
            클래스101,이메일,a,2025-11-14
            ,팩스,b,25.11.14
            와디즈,,,2025-02-30
        """.trimIndent()

        // when
        val result = parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(4, result.errors.size)
        assertEquals("3행 회사명: 비어 있습니다.", result.errors[0])
        assertTrue(result.errors[1].startsWith("3행 추가 연락수단: '팩스'"))
        assertTrue(result.errors[2].startsWith("3행 다음 액션일: '25.11.14'"))
        assertTrue(result.errors[3].startsWith("4행 다음 액션일: '2025-02-30'"))
    }

    @Test
    fun `리드 행이 2000개를 넘으면 거절한다`() {
        val csv = "회사명\n" + (1..2001).joinToString("\n") { "회사$it" }

        val result = parse(csv.toByteArray())

        assertEquals(listOf("리드 행은 2000행 이하여야 합니다. (지금 2001행)"), result.errors)
    }

    private fun parse(bytes: ByteArray): SalesLeadCsvParseResult = parser.parse(bytes, STAGES, SOURCES, CONTACT_CHANNELS, CATEGORIES)

    private companion object {
        const val NOT_STARTED = 1L
        const val CONTACTED = 2L
        const val MEETING = 3L
        val STAGES = mapOf("시작 전" to NOT_STARTED, "컨택" to CONTACTED, "미팅·제안" to MEETING)
        const val COLD_MAIL = 11L
        const val COLD_CALL = 12L
        val SOURCES = mapOf("콜드 메일" to COLD_MAIL, "콜드콜" to COLD_CALL)
        const val EMAIL_CHANNEL = 21L
        const val LINKEDIN_CHANNEL = 22L
        const val ETC_CHANNEL = 23L
        const val PLATFORM_CATEGORY = 41L
        const val ETC_CATEGORY = 42L
        const val AGENCY_CATEGORY = 43L
        val CATEGORIES = mapOf("교육 플랫폼" to PLATFORM_CATEGORY, "기타" to ETC_CATEGORY, "대행사" to AGENCY_CATEGORY)
        val CONTACT_CHANNELS = mapOf("이메일" to EMAIL_CHANNEL, "링크드인" to LINKEDIN_CHANNEL, "기타" to ETC_CHANNEL)
    }
}
