package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 리드를 처음 알게 된 경로(출처)다. */
enum class SalesLeadSource(
    override val code: Int,
    override val desc: String,
) : EnumField {
    COLD_EMAIL(1, "콜드 메일"),
    COLD_CALL(2, "콜드콜"),
    LINKEDIN_DM(3, "링크드인 DM"),
    RESEARCH(4, "리서치"),
    ETC(5, "기타"),
    INBOUND(6, "인바운드"),
    EXISTING_CUSTOMER(7, "기존 고객"),
}
