package com.ogonggo.core.salesboardtable.domain

import com.ogonggo.core.enumeration.EnumField

/** 세일즈 보드 목록 표에서 운영자가 만든 속성(컬럼)의 타입이다. 리드·고객사 행에 저장할 수 있는 값의 모양을 정한다. */
enum class SalesBoardTablePropertyType(
    override val code: Int,
    override val desc: String,
) : EnumField {
    TEXT(1, "텍스트"),
    NUMBER(2, "숫자"),
    DATE(3, "날짜"),
    SELECT(4, "선택"),
    MULTI_SELECT(5, "다중 선택"),
    CHECKBOX(6, "체크박스"),
    URL(7, "URL"),
}
