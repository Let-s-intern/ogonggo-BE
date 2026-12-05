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
        assertNull(note(SalesTimelineNoteType.STAGE_CHANGE, content = null, stages = "DISCOVERED" to "CONTACTED").content)
    }

    @Test
    fun `고치면 날짜·채널·내용을 통째로 바꾸고, 지운 메모는 고칠 수 없으며 삭제 일시는 처음 것을 지킨다`() {
        // given
        val note = note(SalesTimelineNoteType.RECORD, channels = setOf(SalesTimelineNoteChannel.PHONE))

        // when
        note.replace(LocalDate.of(2025, 11, 25), setOf(SalesTimelineNoteChannel.EMAIL), "메일 보냄")
        note.delete(FIRST_DELETED_AT)
        note.delete(FIRST_DELETED_AT.plusDays(1))

        // then
        assertEquals(LocalDate.of(2025, 11, 25), note.noteDate)
        assertEquals(setOf(SalesTimelineNoteChannel.EMAIL), note.channels)
        assertEquals(FIRST_DELETED_AT, note.deletedAt)
        assertThrows(IllegalStateException::class.java) { note.replace(LocalDate.of(2025, 11, 26), emptySet(), "다시") }
    }

    @Test
    fun `고객사로 옮기면 대상만 바뀐다`() {
        // given
        val note = note(SalesTimelineNoteType.RECORD)

        // when
        note.moveTo(SalesTimelineNoteTargetType.CUSTOMER, 9L)

        // then
        assertEquals(SalesTimelineNoteTargetType.CUSTOMER to 9L, note.targetType to note.targetId)
        assertEquals("통화", note.content)
    }

    private fun note(
        type: SalesTimelineNoteType,
        content: String? = "통화",
        stages: Pair<String, String>? = null,
        channels: Set<SalesTimelineNoteChannel> = emptySet(),
    ) = SalesTimelineNote(
        targetType = SalesTimelineNoteTargetType.SALES_LEAD,
        targetId = 1L,
        noteType = type,
        noteDate = LocalDate.of(2025, 11, 20),
        channels = channels,
        content = content,
        fromStage = stages?.first,
        toStage = stages?.second,
        authorUserId = 7L,
    )

    private companion object {
        val FIRST_DELETED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 5, 10, 0)
    }
}
