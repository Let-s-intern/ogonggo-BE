package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 목록의 "오공고 가입" 칸. 연결이 있으면 연결, 없으면 사람 후보, 회사 후보 순으로 본다. 자동으로 연결하지 않는다. */
enum class SalesLeadMemberStatus(
    override val code: Int,
    override val desc: String,
) : EnumField {
    LINKED(1, "연결됨"),
    CANDIDATE(2, "후보 · 확인 필요"),
    COMPANY_CANDIDATE(3, "회사 후보"),
    NONE(4, "연결 없음"),
}
