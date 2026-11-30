package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 담당자에게 주로 연락하는 수단이다. 연락처 칸(`contact`)에 무엇이 들었는지 알려 준다. */
enum class SalesLeadContactChannel(
    override val code: Int,
    override val desc: String,
) : EnumField {
    EMAIL(1, "이메일"),
    PHONE(2, "전화"),
    LINKEDIN(3, "링크드인"),
    ETC(4, "기타"),
}
