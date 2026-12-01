package com.ogonggo.core.customer.domain

import com.ogonggo.core.enumeration.EnumField

/** 기업 회원을 고객사 담당자의 후보로 본 근거다. */
enum class CustomerMemberMatchReason(
    override val code: Int,
    override val desc: String,
) : EnumField {
    EMAIL(1, "이메일 일치"),
    NAME_AND_COMPANY(2, "이름·회사 일치"),
    EMAIL_DOMAIN(3, "같은 이메일 도메인"),
}
