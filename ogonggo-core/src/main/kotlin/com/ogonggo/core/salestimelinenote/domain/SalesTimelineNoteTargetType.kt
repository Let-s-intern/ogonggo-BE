package com.ogonggo.core.salestimelinenote.domain

import com.ogonggo.core.enumeration.EnumField

/** 타임라인 메모가 달린 대상이다. 리드를 고객사로 보내면 메모의 대상이 리드에서 고객사로 바뀐다. */
enum class SalesTimelineNoteTargetType(
    override val code: Int,
    override val desc: String,
) : EnumField {
    SALES_LEAD(1, "리드"),
    CUSTOMER(2, "고객사"),
}
