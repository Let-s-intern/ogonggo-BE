package com.ogonggo.core.salestimelinenote.implement.dto

import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteChannel
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.LocalDate

/** 타임라인 메모를 만들 때 넣는 값이다. 상태변경 메모만 이전·이후 단계 이름을 가진다. */
data class SalesTimelineNoteAppendDto(
    val targetType: SalesTimelineNoteTargetType,
    val targetId: Long,
    val noteType: SalesTimelineNoteType,
    val noteDate: LocalDate,
    val channels: Set<SalesTimelineNoteChannel>,
    val content: String?,
    val authorUserId: Long?,
    val fromStage: String? = null,
    val toStage: String? = null,
)

/** 메모 수정 폼 값이다. 구분은 바꾸지 않는다. */
data class SalesTimelineNoteUpdateDto(
    val noteDate: LocalDate,
    val channels: Set<SalesTimelineNoteChannel>,
    val content: String?,
)
