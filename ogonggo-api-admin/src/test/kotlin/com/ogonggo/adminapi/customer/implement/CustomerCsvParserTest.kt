package com.ogonggo.adminapi.customer.implement

import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.Charset

class CustomerCsvParserTest {

    private val parser = CustomerCsvParser()

    @Test
    fun `양식대로 쓴 행을 고객사로 바꾸고 선택지는 화면 라벨과 이름을 모두 받는다`() {
        // given
        val csv = """
            회사명,이름,직함,이메일,전화,유입 경로,카테고리,메모
            클래스101,김하늘,팀장,Hanul@Class101.net,010-1111-2222,인바운드,기업 인하우스,첫 미팅 완료
            와디즈,이도윤,,,,EXISTING_CUSTOMER,AGENCY,
        """.trimIndent()

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(emptyList<String>(), result.errors)
        val (first, second) = result.rows
        assertEquals("클래스101", first.companyName)
        assertEquals("김하늘", first.name)
        assertEquals("팀장", first.title)
        assertEquals("Hanul@Class101.net", first.email)
        assertEquals("010-1111-2222", first.phone)
        assertEquals(CustomerSource.INBOUND, first.source)
        assertEquals(CustomerCategory.IN_HOUSE, first.category)
        assertEquals("첫 미팅 완료", first.memo)
        assertNull(first.managerUserId)
        assertEquals("와디즈", second.companyName)
        assertNull(second.title)
        assertNull(second.email)
        assertEquals(CustomerSource.EXISTING_CUSTOMER, second.source)
        assertEquals(CustomerCategory.AGENCY, second.category)
        assertNull(second.memo)
    }

    @Test
    fun `열 순서는 자유이고 없는 선택 열은 빈 값이다`() {
        val result = parser.parse("이름,회사명\n김하늘,클래스101\n".toByteArray())

        val row = result.rows.single()
        assertEquals("클래스101", row.companyName)
        assertEquals("김하늘", row.name)
        assertNull(row.email)
        assertNull(row.source)
        assertNull(row.category)
    }

    @Test
    fun `칸의 앞뒤 공백은 지우고 큰따옴표 안의 쉼표와 줄바꿈은 한 칸으로 읽고 빈 행은 건너뛴다`() {
        // given
        val csv = "회사명,이름,메모\r\n\" 에코마케팅, 본사 \", 박서준 ,\"첫 줄\n둘째 줄 \"\"인용\"\"\"\r\n,,\r\n비나우,최지우,\r\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertEquals(listOf("에코마케팅, 본사", "비나우"), result.rows.map { it.companyName })
        assertEquals("박서준", result.rows.first().name)
        assertEquals("첫 줄\n둘째 줄 \"인용\"", result.rows.first().memo)
    }

    @Test
    fun `회사명이나 이름이 비면 행 번호와 열로 알린다`() {
        // given
        val csv = "회사명,이름\n클래스101,\n,김하늘\n와디즈,이도윤\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(listOf("2행 이름: 비어 있습니다.", "3행 회사명: 비어 있습니다."), result.errors)
    }

    @Test
    fun `이메일 형식이 아니거나 도메인에 점이 없으면 행 번호와 열로 알린다`() {
        // given
        val csv = "회사명,이름,이메일\n클래스101,김하늘,hanul@class101\n와디즈,이도윤,doyoon.wadiz.com\n셀리맥스,박서준,sally@sellymax.com\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(2, result.errors.size)
        assertTrue(result.errors[0].startsWith("2행 이메일: 'hanul@class101'"), result.errors[0])
        assertTrue(result.errors[1].startsWith("3행 이메일: 'doyoon.wadiz.com'"), result.errors[1])
    }

    @Test
    fun `칸이 길이 한도를 넘으면 열마다 알린다`() {
        // given
        val csv = "회사명,이름,직함,이메일,전화,메모\n" +
            "${"가".repeat(151)},${"나".repeat(51)},${"다".repeat(51)},${"a".repeat(250)}@x.com,${"0".repeat(21)},${"메".repeat(10_001)}\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(
            listOf(
                "2행 회사명: 150자 이하여야 합니다.",
                "2행 이름: 50자 이하여야 합니다.",
                "2행 직함: 50자 이하여야 합니다.",
                "2행 이메일: 255자 이하여야 합니다.",
                "2행 전화: 20자 이하여야 합니다.",
                "2행 메모: 10000자 이하여야 합니다.",
            ),
            result.errors,
        )
    }

    @Test
    fun `쓸 수 없는 유입 경로와 카테고리는 가능한 값을 알려 준다`() {
        // given
        val csv = "회사명,이름,유입 경로,카테고리\n클래스101,김하늘,팩스,학원\n"

        // when
        val result = parser.parse(csv.toByteArray())

        // then
        assertTrue(result.rows.isEmpty())
        assertEquals(2, result.errors.size)
        assertTrue(result.errors[0].startsWith("2행 유입 경로: '팩스'은(는) 쓸 수 없는 값입니다."), result.errors[0])
        assertTrue(result.errors[0].contains("인바운드") && result.errors[0].contains("기존 고객"), result.errors[0])
        assertTrue(result.errors[1].startsWith("2행 카테고리: '학원'"), result.errors[1])
        assertTrue(result.errors[1].contains("부트캠프"), result.errors[1])
    }

    @Test
    fun `엑셀 기본 저장 인코딩과 UTF-8 BOM을 모두 읽는다`() {
        val csv = "회사명,이름\n클래스101,김하늘\n"

        val ms949 = parser.parse(csv.toByteArray(Charset.forName("MS949")))
        val bom = parser.parse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray())

        assertEquals("김하늘", ms949.rows.single().name)
        assertEquals("김하늘", bom.rows.single().name)
    }

    @Test
    fun `양식에 없는 열이나 같은 열이 두 번 있거나 필수 열이 없으면 파일 전체를 거절한다`() {
        val unknown = parser.parse("회사명,이름,담당자\n클래스101,김하늘,박서준\n".toByteArray())
        val duplicated = parser.parse("회사명,이름,이름\n클래스101,김하늘,박서준\n".toByteArray())
        val missingCompany = parser.parse("이름\n김하늘\n".toByteArray())
        val missingName = parser.parse("회사명\n클래스101\n".toByteArray())

        assertTrue(unknown.errors.single().startsWith("양식에 없는 열이 있습니다: 담당자"))
        assertEquals(listOf("같은 열이 두 번 있습니다: 이름"), duplicated.errors)
        assertEquals(listOf("필수 열 '회사명'이 없습니다."), missingCompany.errors)
        assertEquals(listOf("필수 열 '이름'이 없습니다."), missingName.errors)
        assertTrue(listOf(unknown, duplicated, missingCompany, missingName).all { it.rows.isEmpty() })
    }

    @Test
    fun `담당 관리자 열은 양식에 없다`() {
        val result = parser.parse("회사명,이름,담당 관리자\n클래스101,김하늘,7\n".toByteArray())

        assertTrue(result.errors.single().startsWith("양식에 없는 열이 있습니다: 담당 관리자"))
    }

    @Test
    fun `행이 2000개를 넘으면 거절하고 2000개까지는 받는다`() {
        val over = "회사명,이름\n" + (1..2001).joinToString("\n") { "회사$it,담당$it" }
        val limit = "회사명,이름\n" + (1..2000).joinToString("\n") { "회사$it,담당$it" }

        assertEquals(listOf("고객사 행은 2000행 이하여야 합니다. (지금 2001행)"), parser.parse(over.toByteArray()).errors)
        assertEquals(2000, parser.parse(limit.toByteArray()).rows.size)
    }

    @Test
    fun `빈 파일이나 헤더만 있는 파일은 거절한다`() {
        assertEquals(listOf("파일이 비어 있습니다."), parser.parse(ByteArray(0)).errors)
        assertEquals(listOf("파일이 비어 있습니다."), parser.parse("\n\n".toByteArray()).errors)
        assertEquals(listOf("헤더 아래에 고객사 행이 없습니다."), parser.parse("회사명,이름\n,\n".toByteArray()).errors)
    }

    @Test
    fun `칸이 헤더보다 많은 행은 거절한다`() {
        val result = parser.parse("회사명,이름\n클래스101,김하늘,남는 칸\n".toByteArray())

        assertEquals(listOf("2행: 헤더보다 칸이 많습니다."), result.errors)
    }
}
