package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesTimelineNoteAppender internal constructor(
    private val salesTimelineNoteRepository: SalesTimelineNoteJpaRepository,
) {

    fun append(dto: SalesTimelineNoteAppendDto): SalesTimelineNote = salesTimelineNoteRepository.save(dto.toNote())

    /** CSV처럼 한꺼번에 넣는다. 호출한 트랜잭션 안에서 넣는다. */
    fun appendAll(dtos: List<SalesTimelineNoteAppendDto>): List<SalesTimelineNote> =
        salesTimelineNoteRepository.saveAll(dtos.map { it.toNote() })
}

private fun SalesTimelineNoteAppendDto.toNote(): SalesTimelineNote = SalesTimelineNote(
    targetId = targetId,
    noteType = noteType,
    noteDate = noteDate,
    channelOptionIds = channelOptionIds,
    content = content,
    fromStage = fromStage,
    toStage = toStage,
    authorUserId = authorUserId,
    salesDealId = salesDealId,
    salesDealName = salesDealName,
)
