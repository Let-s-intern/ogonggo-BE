package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteUpdateDto
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesTimelineNoteManager internal constructor(
    private val salesTimelineNoteRepository: SalesTimelineNoteJpaRepository,
) {

    fun replace(note: SalesTimelineNote, dto: SalesTimelineNoteUpdateDto) {
        note.replace(dto.noteDate, dto.channelOptionIds, dto.content)
        salesTimelineNoteRepository.save(note)
    }

    fun delete(note: SalesTimelineNote, now: LocalDateTime) {
        note.delete(now)
        salesTimelineNoteRepository.save(note)
    }
}
