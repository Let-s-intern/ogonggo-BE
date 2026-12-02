package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 리드 영업 단계다. 단계 사이에 선후 관계가 없어 어느 단계로든 옮길 수 있다. */
enum class SalesLeadStage(
    override val code: Int,
    override val desc: String,
) : EnumField {
    DISCOVERED(1, "시작 전"),
    CONTACTED(2, "컨택"),
    RESPONDED(3, "응답"),
    MEETING(4, "미팅·제안"),
    ON_HOLD(5, "보류"),
    CONTACT_FAILED(6, "컨택 실패"),
    COMPLETED(7, "완료"),
}
