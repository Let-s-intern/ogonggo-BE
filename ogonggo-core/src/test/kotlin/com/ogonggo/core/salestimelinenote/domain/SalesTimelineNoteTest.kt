package com.ogonggo.core.salestimelinenote.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SalesTimelineNoteTest {

    @Test
    fun `기록·예정은 내용이 있어야 하고, 상태변경만 이전·이후 단계를 가지며 내용을 비울 수 있다`() {
        // when & then
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.RECORD, content = null) }
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.SCHEDULED, content = " ") }
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.RECORD, stages = "A" to "B") }
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.STAGE_CHANGE, content = null) }
        assertNull(note(SalesTimelineNoteType.STAGE_CHANGE, content = null, stages = "시작 전" to "컨택").content)
    }

    @Test
    fun `메모 채널 옵션 식별자는 양수여야 한다`() {
        // given
        val note = note(SalesTimelineNoteType.RECORD, channelOptionIds = setOf(PHONE))

        // when & then
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.RECORD, channelOptionIds = setOf(0L)) }
        assertThrows(IllegalArgumentException::class.java) { note.replace(LocalDate.of(2025, 11, 25), setOf(EMAIL, -1L), "메일") }
        assertEquals(setOf(PHONE), note.channelOptionIds)
    }

    @Test
    fun `고치면 날짜·채널·내용을 통째로 바꾸고, 지운 메모는 고칠 수 없으며 삭제 일시는 처음 것을 지킨다`() {
        // given
        val note = note(SalesTimelineNoteType.RECORD, channelOptionIds = setOf(PHONE))

        // when
        note.replace(LocalDate.of(2025, 11, 25), setOf(EMAIL), "메일 보냄")
        note.delete(FIRST_DELETED_AT)
        note.delete(FIRST_DELETED_AT.plusDays(1))

        // then
        assertEquals(LocalDate.of(2025, 11, 25), note.noteDate)
        assertEquals(setOf(EMAIL), note.channelOptionIds)
        assertEquals(FIRST_DELETED_AT, note.deletedAt)
        assertThrows(IllegalStateException::class.java) { note.replace(LocalDate.of(2025, 11, 26), emptySet(), "다시") }
    }

    @Test
    fun `딜 변경 메모는 딜이 붙어야 하고 고치거나 지울 수 없다`() {
        // given
        val note = note(SalesTimelineNoteType.DEAL_CHANGE, content = "딜 '특강' 만듦", salesDeal = 5L to "특강")

        // when & then
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.DEAL_CHANGE, content = "딜 '특강' 만듦") }
        assertThrows(IllegalArgumentException::class.java) { note(SalesTimelineNoteType.DEAL_CHANGE, content = null, salesDeal = 5L to "특강") }
        assertThrows(IllegalStateException::class.java) { note.replace(LocalDate.of(2025, 11, 26), emptySet(), "다시") }
        assertThrows(IllegalStateException::class.java) { note.changeSalesDeal(null, null) }
        assertThrows(IllegalStateException::class.java) { note.delete(FIRST_DELETED_AT) }
    }

    @Test
    fun `기록·예정에 딜을 붙이고 바꾸고 뗄 수 있고, 딜과 이름은 함께 있거나 함께 없다`() {
        // given
        val note = note(SalesTimelineNoteType.SCHEDULED, salesDeal = 5L to "특강")

        // when
        note.changeSalesDeal(6L, "채용 연계")
        val changed = note.salesDealId to note.salesDealName
        note.changeSalesDeal(null, null)

        // then
        assertEquals(6L to "채용 연계", changed)
        assertEquals(null to null, note.salesDealId to note.salesDealName)
        assertThrows(IllegalArgumentException::class.java) { note.changeSalesDeal(6L, null) }
    }

    private fun note(
        type: SalesTimelineNoteType,
        content: String? = "통화",
        stages: Pair<String, String>? = null,
        channelOptionIds: Set<Long> = emptySet(),
        salesDeal: Pair<Long, String>? = null,
    ) = SalesTimelineNote(
        targetId = 1L,
        noteType = type,
        noteDate = LocalDate.of(2025, 11, 20),
        channelOptionIds = channelOptionIds,
        content = content,
        fromStage = stages?.first,
        toStage = stages?.second,
        authorUserId = 7L,
        salesDealId = salesDeal?.first,
        salesDealName = salesDeal?.second,
    )

    private companion object {
        const val PHONE = 11L
        const val EMAIL = 12L
        val FIRST_DELETED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 5, 10, 0)
    }
}
