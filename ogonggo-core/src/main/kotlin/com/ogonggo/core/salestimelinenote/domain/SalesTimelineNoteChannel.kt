package com.ogonggo.core.salestimelinenote.domain

import com.ogonggo.core.enumeration.EnumField

/** 타임라인 메모의 연락 채널이다. 한 메모에 여러 개를 고른다(예: 통화+이메일). 목록은 잠정이다(2026-12-05 보류). */
enum class SalesTimelineNoteChannel(
    override val code: Int,
    override val desc: String,
) : EnumField {
    PHONE(1, "통화"),
    EMAIL(2, "이메일"),
    ONLINE_MEETING(3, "비대면 미팅"),
    OFFLINE_MEETING(4, "대면 미팅"),
    MESSAGE(5, "문자·메신저"),
    ETC(6, "기타"),
}
