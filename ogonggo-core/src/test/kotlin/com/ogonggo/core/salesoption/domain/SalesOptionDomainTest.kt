package com.ogonggo.core.salesoption.domain

import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class SalesOptionDomainTest {

    @Test
    fun `이름은 앞뒤 공백을 지워 저장한다`() {
        // when
        val option = SalesOption(SalesOptionKind.SOURCE, "  콜드 메일 ", 0, false)

        // then
        assertEquals("콜드 메일", option.name)
    }

    @Test
    fun `공백뿐인 이름은 받지 않는다`() {
        assertThrows(IllegalArgumentException::class.java) {
            SalesOption(SalesOptionKind.SOURCE, "   ", 0, false)
        }
    }

    @Test
    fun `공백을 지우고 30자를 넘는 이름은 받지 않고 30자까지는 받는다`() {
        // given
        val max = "가".repeat(SalesOption.MAX_NAME_LENGTH)

        // when
        val option = SalesOption(SalesOptionKind.SOURCE, " $max ", 0, false)

        // then
        assertEquals(max, option.name)
        assertThrows(IllegalArgumentException::class.java) {
            SalesOption(SalesOptionKind.SOURCE, max + "가", 0, false)
        }
        assertThrows(IllegalArgumentException::class.java) { option.rename(max + "가") }
    }

    @Test
    fun `고정 첫 옵션은 단계에만 둘 수 있다`() {
        SalesOptionKind.entries.filter { it != SalesOptionKind.STAGE }.forEach { kind ->
            assertThrows(IllegalArgumentException::class.java) { SalesOption(kind, "시작 전", 0, true) }
        }
    }

    @Test
    fun `고정 첫 단계는 지울 수 없다`() {
        // given
        val option = fixedFirstStage()

        // when
        val exception = assertThrows(InvalidValueException::class.java) { option.delete(NOW) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST, exception.errorCode)
        assertNull(option.deletedAt)
    }

    @Test
    fun `고정 첫 단계도 이름은 바꿀 수 있다`() {
        // given
        val option = fixedFirstStage()

        // when
        option.rename(" 발굴 ")

        // then
        assertEquals("발굴", option.name)
    }

    @Test
    fun `삭제를 반복해도 최초 삭제 일시를 유지하고 지운 옵션은 바꿀 수 없다`() {
        // given
        val option = SalesOption(SalesOptionKind.STAGE, "보류", 1, false)
        option.delete(NOW)

        // when
        option.delete(NOW.plusDays(1))

        // then
        assertEquals(NOW, option.deletedAt)
        assertThrows(IllegalStateException::class.java) { option.rename("보류 중") }
        assertThrows(IllegalStateException::class.java) { option.changeSortOrder(0) }
    }

    private fun fixedFirstStage(): SalesOption = SalesOption(SalesOptionKind.STAGE, "시작 전", 0, true)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    }
}
