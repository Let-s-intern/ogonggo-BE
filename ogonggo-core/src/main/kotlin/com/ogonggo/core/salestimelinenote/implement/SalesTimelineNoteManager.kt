package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteUpdateDto
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesTimelineNoteManager internal constructor(
    private val salesTimelineNoteRepository: SalesTimelineNoteJpaRepository,
) {

    fun replace(note: SalesTimelineNote, dto: SalesTimelineNoteUpdateDto) {
        note.replace(dto.noteDate, dto.channels, dto.content)
        salesTimelineNoteRepository.save(note)
    }

    fun delete(note: SalesTimelineNote, now: LocalDateTime) {
        note.delete(now)
        salesTimelineNoteRepository.save(note)
    }

    /** 한 대상의 메모를 모두 다른 대상으로 옮긴다. 리드를 고객사로 보낼 때 쓴다. */
    fun moveAll(
        fromType: SalesTimelineNoteTargetType,
        fromId: Long,
        toType: SalesTimelineNoteTargetType,
        toId: Long,
    ) {
        val notes = salesTimelineNoteRepository.findAllByTargetTypeAndTargetId(fromType, fromId)
        notes.forEach { it.moveTo(toType, toId) }
        salesTimelineNoteRepository.saveAll(notes)
    }
}
