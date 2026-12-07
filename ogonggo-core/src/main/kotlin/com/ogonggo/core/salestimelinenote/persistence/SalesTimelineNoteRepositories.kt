package com.ogonggo.core.salestimelinenote.persistence

import com.ogonggo.core.salestimelinenote.domain.QSalesTimelineNote.salesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.querydsl.jpa.impl.JPAQueryFactory
import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

internal interface SalesTimelineNoteJpaRepository : JpaRepository<SalesTimelineNote, Long> {
    fun findAllByTargetIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(targetId: Long): List<SalesTimelineNote>

    fun findByIdAndTargetIdAndDeletedAtIsNull(id: Long, targetId: Long): SalesTimelineNote?

    /** 삭제는 멱등해야 하므로 이미 삭제된 메모도 찾는다. */
    fun findByIdAndTargetId(id: Long, targetId: Long): SalesTimelineNote?

    fun findAllByTargetIdInAndDeletedAtIsNull(targetIds: Collection<Long>): List<SalesTimelineNote>
}

@Repository
internal class SalesTimelineNoteQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /** 대상마다 삭제되지 않은 메모의 가장 늦은 날짜. 메모가 없는 대상은 빠진다. */
    fun findLastNoteDates(targetIds: Collection<Long>): Map<Long, LocalDate> {
        if (targetIds.isEmpty()) return emptyMap()
        val lastDate = salesTimelineNote.noteDate.max()
        return targetIds.chunked(CHUNK_SIZE).flatMap { chunk ->
            queryFactory.select(salesTimelineNote.targetId, lastDate)
                .from(salesTimelineNote)
                .where(
                    salesTimelineNote.targetId.`in`(chunk),
                    salesTimelineNote.deletedAt.isNull,
                )
                .groupBy(salesTimelineNote.targetId)
                .fetch()
                .map { row -> checkNotNull(row.get(salesTimelineNote.targetId)) to checkNotNull(row.get(lastDate)) }
        }.toMap()
    }

    /** 대상들의 [from] 이후(당일 포함) 예정 메모를 날짜·등록 순으로 준다. */
    fun findScheduledFrom(targetIds: Collection<Long>, from: LocalDate): List<SalesTimelineNote> {
        if (targetIds.isEmpty()) return emptyList()
        return targetIds.chunked(CHUNK_SIZE).flatMap { chunk ->
            queryFactory.selectFrom(salesTimelineNote)
                .where(
                    salesTimelineNote.targetId.`in`(chunk),
                    salesTimelineNote.noteType.eq(SalesTimelineNoteType.SCHEDULED),
                    salesTimelineNote.noteDate.goe(from),
                    salesTimelineNote.deletedAt.isNull,
                )
                .orderBy(salesTimelineNote.noteDate.asc(), salesTimelineNote.id.asc())
                .fetch()
        }
    }

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
