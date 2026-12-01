package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.enumeration.EnumField

/** 리드 회사의 분류다. 값은 운영하며 늘린다. */
enum class SalesLeadCategory(
    override val code: Int,
    override val desc: String,
) : EnumField {
    EDUCATION_PLATFORM(1, "교육 플랫폼"),
    ETC(2, "기타"),
}
