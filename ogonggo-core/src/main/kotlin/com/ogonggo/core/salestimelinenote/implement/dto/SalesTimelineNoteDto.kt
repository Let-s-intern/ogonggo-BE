package com.ogonggo.core.salestimelinenote.implement.dto

import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.LocalDate

/**
 * 타임라인 메모를 만들 때 넣는 값이다. [targetId]는 리드·고객사 행(sales_lead.id)이다.
 * 상태변경 메모만 이전·이후 단계 이름을 가지며, 그때 단계 옵션의 이름 글자를 넣는다.
 * 딜 변경 메모는 딜이 붙고 내용이 있어야 한다.
 */
data class SalesTimelineNoteAppendDto(
    val targetId: Long,
    val noteType: SalesTimelineNoteType,
    val noteDate: LocalDate,
    /** 메모 채널 옵션(sales_option.id). */
    val channelOptionIds: Set<Long>,
    val content: String?,
    val authorUserId: Long?,
    val fromStage: String? = null,
    val toStage: String? = null,
    /** 붙일 딜(sales_deal.id)과 그때 이름. 딜 변경 메모는 늘 있다. */
    val salesDealId: Long? = null,
    val salesDealName: String? = null,
)

/** 메모 수정 폼 값이다. 구분은 바꾸지 않는다. */
data class SalesTimelineNoteUpdateDto(
    val noteDate: LocalDate,
    /** 메모 채널 옵션(sales_option.id). */
    val channelOptionIds: Set<Long>,
    val content: String?,
)
