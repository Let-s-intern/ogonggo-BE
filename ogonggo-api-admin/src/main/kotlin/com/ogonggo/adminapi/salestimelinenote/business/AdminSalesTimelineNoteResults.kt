package com.ogonggo.adminapi.salestimelinenote.business

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.LocalDate
import java.time.LocalDateTime

/** 세일즈 상세 모달의 타임라인 메모 한 건이다. 리드·고객사가 같이 쓴다. */
data class AdminSalesTimelineNoteResult(
    val id: Long,
    val type: SalesTimelineNoteType,
    val date: LocalDate,
    /** 메모 채널 옵션. 옵션 순서다. */
    val channels: List<AdminSalesOptionRefResult>,
    val content: String?,
    /** 상태변경 메모의 이전 단계 이름. 바꿀 때 단계 옵션의 이름 글자다. */
    val fromStage: String?,
    val toStage: String?,
    /** 작성한 관리자. 컨택 기록에서 옮긴 메모는 null이다. */
    val author: AdminSalesTimelineNoteAuthorResult?,
    /** 붙은 딜과 붙일 때(딜 변경은 남길 때)의 딜 이름. 딜을 지워도 남는다. */
    val salesDealId: Long?,
    val salesDealName: String?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun from(
            note: SalesTimelineNote,
            authorNames: Map<Long, String?>,
            optionNames: AdminSalesOptionNames,
        ): AdminSalesTimelineNoteResult =
            AdminSalesTimelineNoteResult(
                id = note.requiredId(),
                type = note.noteType,
                date = note.noteDate,
                channels = optionNames.refs(SalesOptionKind.NOTE_CHANNEL, note.channelOptionIds),
                content = note.content,
                fromStage = note.fromStage,
                toStage = note.toStage,
                author = note.authorUserId?.let { AdminSalesTimelineNoteAuthorResult(it, authorNames[it]) },
                salesDealId = note.salesDealId,
                salesDealName = note.salesDealName,
                registeredAt = note.createdAt,
                updatedAt = note.updatedAt,
            )
    }
}

/** 작성한 관리자. 프로필이 없으면 이름이 null이다. */
data class AdminSalesTimelineNoteAuthorResult(
    val userId: Long,
    val name: String?,
)

/** 목록의 다음 예정. 오늘 이후(당일 포함) 가장 이른 예정 메모다. */
data class AdminSalesScheduledNoteResult(
    val id: Long,
    val date: LocalDate,
    val content: String?,
) {
    companion object {
        fun from(note: SalesTimelineNote): AdminSalesScheduledNoteResult =
            AdminSalesScheduledNoteResult(id = note.requiredId(), date = note.noteDate, content = note.content)
    }
}

internal fun SalesTimelineNote.requiredId(): Long = checkNotNull(id) { "타임라인 메모 식별자가 없습니다." }
