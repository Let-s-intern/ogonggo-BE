package com.ogonggo.core.salesoption.domain

import com.ogonggo.core.enumeration.EnumField

/** 운영자가 이름·순서를 고치는 세일즈 옵션의 종류다. 종류마다 옵션 목록이 따로 있다. */
enum class SalesOptionKind(
    override val code: Int,
    override val desc: String,
) : EnumField {
    STAGE(1, "단계"),
    /** 리드·고객사를 처음 알게 된 경로. 화면 이름은 2026-12-07(LC-3706)에 출처에서 첫 연락 수단으로 바꿨다. */
    SOURCE(2, "첫 연락 수단"),
    NOTE_CHANNEL(3, "메모 채널"),
    /** 리드·고객사의 추가 연락수단 줄([com.ogonggo.core.saleslead.domain.SalesLeadContact])의 종류. 2026-12-07(LC-3706)에 연락 수단에서 이름을 바꿨다. */
    CONTACT_CHANNEL(4, "추가 연락수단"),

    /** 리드·고객사 회사의 분류. 2026-12-07(LC-3706)에 코드 enum(교육 플랫폼·기타)에서 옮겼다. */
    CATEGORY(5, "카테고리"),
}
