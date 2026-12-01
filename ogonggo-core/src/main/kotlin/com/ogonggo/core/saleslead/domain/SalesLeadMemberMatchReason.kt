package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 기업 회원을 리드의 후보로 본 근거다. 사업자등록번호만 같으면 사람이 아니라 회사 후보다. */
enum class SalesLeadMemberMatchReason(
    override val code: Int,
    override val desc: String,
) : EnumField {
    EMAIL(1, "이메일 일치"),
    NAME_AND_COMPANY(2, "이름·회사 일치"),
    EMAIL_DOMAIN(3, "같은 이메일 도메인"),
    BUSINESS_NUMBER(4, "사업자등록번호 일치"),
    ;

    companion object {
        /** 이 근거가 하나라도 있으면 사람 후보다. */
        val PERSON_REASONS: Set<SalesLeadMemberMatchReason> = setOf(EMAIL, NAME_AND_COMPANY, EMAIL_DOMAIN)
    }
}
