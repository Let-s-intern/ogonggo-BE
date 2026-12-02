package com.ogonggo.core.customer.domain

import com.ogonggo.core.enumeration.EnumField

/**
 * 고객사 담당자를 처음 알게 된 경로(출처)다. 값은 리드 출처와 같지만, 리드와 고객사의 관계가 정해지지 않아
 * 따로 둔다(2026-12-01). 둘을 잇기로 하면 하나로 합친다.
 */
enum class CustomerSource(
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
