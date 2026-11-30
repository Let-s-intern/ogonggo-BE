package com.ogonggo.core.saleslead.domain

/** 관리자 콘솔 리드 목록의 선택 조건이다. null인 조건은 적용하지 않는다. */
data class SalesLeadManagementSearchCondition(
    val stage: SalesLeadStage? = null,
    /** 회사명·담당자 이름·연락처에서 대소문자를 가리지 않고 부분 일치로 찾는다. */
    val keyword: String? = null,
)
