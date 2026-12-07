package com.ogonggo.core.salesoption.domain

import com.ogonggo.core.enumeration.EnumField

/** 운영자가 이름·순서를 고치는 세일즈 옵션의 종류다. 종류마다 옵션 목록이 따로 있다. */
enum class SalesOptionKind(
    override val code: Int,
    override val desc: String,
) : EnumField {
    STAGE(1, "단계"),
    SOURCE(2, "출처"),
    NOTE_CHANNEL(3, "메모 채널"),
    CONTACT_CHANNEL(4, "연락 수단"),
}
