package com.ogonggo.core.salestimelinenote.domain

import com.ogonggo.core.enumeration.EnumField

/**
 * 타임라인 메모의 구분이다. 상태변경은 단계를 바꿀 때, 딜 변경은 딜을 만들고 고치고 지울 때(2026-12-09, LC-3721) 서버가 만들고
 * 직접 추가하지 않는다. 딜 변경 메모는 고치거나 지울 수도 없다.
 */
enum class SalesTimelineNoteType(
    override val code: Int,
    override val desc: String,
) : EnumField {
    RECORD(1, "기록"),
    SCHEDULED(2, "예정"),
    STAGE_CHANGE(3, "상태변경"),
    DEAL_CHANGE(4, "딜 변경"),
}
