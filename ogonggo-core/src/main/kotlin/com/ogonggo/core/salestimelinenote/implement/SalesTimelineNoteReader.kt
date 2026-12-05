package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.error.SalesTimelineNoteErrorCode
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteJpaRepository
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteQueryRepository
import java.time.LocalDate
import org.springframework.stereotype.Component

@Component
class SalesTimelineNoteReader internal constructor(
    private val salesTimelineNoteRepository: SalesTimelineNoteJpaRepository,
    private val salesTimelineNoteQueryRepository: SalesTimelineNoteQueryRepository,
) {

    /** 삭제되지 않은 메모를 날짜가 늦은 순으로, 같은 날은 나중에 쓴 것부터 준다. */
    fun readAll(targetType: SalesTimelineNoteTargetType, targetId: Long): List<SalesTimelineNote> =
        salesTimelineNoteRepository.findAllByTargetTypeAndTargetIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(targetType, targetId)

    /** 여러 대상의 삭제되지 않은 메모를 날짜가 늦은 순으로, 같은 날은 나중에 쓴 것부터 준다. */
    fun readAllOf(targetType: SalesTimelineNoteTargetType, targetIds: Collection<Long>): List<SalesTimelineNote> =
        targetIds.distinct().chunked(CHUNK_SIZE)
            .flatMap { salesTimelineNoteRepository.findAllByTargetTypeAndTargetIdInAndDeletedAtIsNull(targetType, it) }
            .sortedWith(compareByDescending<SalesTimelineNote> { it.noteDate }.thenByDescending { it.id })

    /** 삭제한 메모나 다른 대상의 메모면 없는 메모와 같다. */
    fun read(targetType: SalesTimelineNoteTargetType, targetId: Long, noteId: Long): SalesTimelineNote =
        salesTimelineNoteRepository.findByIdAndTargetTypeAndTargetIdAndDeletedAtIsNull(noteId, targetType, targetId)
            ?: throw EntityNotFoundException(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 메모도 찾는다. 다른 대상의 메모면 없는 메모와 같다. */
    fun readForDelete(targetType: SalesTimelineNoteTargetType, targetId: Long, noteId: Long): SalesTimelineNote =
        salesTimelineNoteRepository.findByIdAndTargetTypeAndTargetId(noteId, targetType, targetId)
            ?: throw EntityNotFoundException(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND)

    /**
     * 대상마다 마지막 컨택일. 구분을 가리지 않고 삭제되지 않은 메모 중 가장 늦은 날짜다(2026-12-05 결정).
     * 메모가 없는 대상은 맵에 없다.
     */
    fun readLastNoteDates(targetType: SalesTimelineNoteTargetType, targetIds: Collection<Long>): Map<Long, LocalDate> =
        salesTimelineNoteQueryRepository.findLastNoteDates(targetType, targetIds.distinct())

    /** 대상마다 [today] 이후(당일 포함) 가장 이른 예정 메모. 없는 대상은 맵에 없다. */
    fun readNextScheduled(
        targetType: SalesTimelineNoteTargetType,
        targetIds: Collection<Long>,
        today: LocalDate,
    ): Map<Long, SalesTimelineNote> =
        salesTimelineNoteQueryRepository.findScheduledFrom(targetType, targetIds.distinct(), today)
            .groupBy { it.targetId }
            .mapValues { (_, notes) -> notes.first() }

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
