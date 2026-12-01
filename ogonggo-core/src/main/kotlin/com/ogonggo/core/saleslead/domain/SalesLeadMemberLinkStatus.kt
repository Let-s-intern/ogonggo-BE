package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 운영자가 리드와 오공고 기업 회원 사이에 정한 것이다. 후보는 저장하지 않고 조회할 때 센다. */
enum class SalesLeadMemberLinkStatus(
    override val code: Int,
    override val desc: String,
) : EnumField {
    LINKED(1, "연결"),
    DISMISSED(2, "후보 아님"),
}
