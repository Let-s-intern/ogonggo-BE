package com.ogonggo.core.salestimelinenote.domain

import com.ogonggo.core.enumeration.EnumField

/** 타임라인 메모의 구분이다. 상태변경은 단계를 바꿀 때 서버가 만들고 직접 추가하지 않는다. */
enum class SalesTimelineNoteType(
    override val code: Int,
    override val desc: String,
) : EnumField {
    RECORD(1, "기록"),
    SCHEDULED(2, "예정"),
    STAGE_CHANGE(3, "상태변경"),
}
