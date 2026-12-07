package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 리드인지 고객사인지 구분한다. 리드와 고객사는 한 테이블(`sales_lead`)이고 구분만 다르다(2026-12-07, LC-3705). */
enum class SalesLeadKind(
    override val code: Int,
    override val desc: String,
) : EnumField {
    LEAD(1, "리드"),
    CUSTOMER(2, "고객사"),
}
