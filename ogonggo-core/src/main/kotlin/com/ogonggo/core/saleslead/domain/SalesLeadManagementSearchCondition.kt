package com.ogonggo.core.saleslead.domain

/**
 * 관리자 콘솔 리드·고객사 목록의 선택 조건이다. null인 조건은 적용하지 않는다.
 *
 * 구분·단계·카테고리·검색어·담당자는 칼럼 조건이라 SQL로 거른다. 회원 연결 상태·가입 여부·진행 중 딜은 읽을 때마다 기업 회원·광고 계약과 견준
 * 값이라 SQL로 거를 수 없어 메모리에서 거른다.
 */
data class SalesLeadManagementSearchCondition(
    /** 리드인지 고객사인지. */
    val kind: SalesLeadKind? = null,
    /** 단계 옵션(sales_option.id). */
    val stageOptionId: Long? = null,
    /** 카테고리 옵션(sales_option.id). */
    val categoryOptionId: Long? = null,
    /**
     * 회사명·담당자 이름·이메일·추가 연락수단 값에서 대소문자를 가리지 않고 부분 일치로 찾는다.
     * 숫자·하이픈·공백·`+`만인 검색어는 전화번호도 숫자만 견준다.
     */
    val keyword: String? = null,
    /** 담당 관리자 식별자(users.id). */
    val managerUserId: Long? = null,
    /** 오공고 회원 연결 상태. 배너를 누르면 후보가 있는 행만 본다. */
    val memberStatus: SalesLeadMemberStatus? = null,
    /** 오공고 가입 여부. 연결 회원이 탈퇴하지 않았거나 회사명이 같은 기업 회원(탈퇴 제외)이 있으면 가입이다. */
    val joined: Boolean? = null,
    /** 진행 중 딜(연결 회원의 신청·협의 중 유료 광고 신청)이 있는지. */
    val hasActiveDeal: Boolean? = null,
) {
    /** 메모리에서 걸러야 하는 조건이 하나라도 있는지. */
    val hasComputedCondition: Boolean
        get() = memberStatus != null || joined != null || hasActiveDeal != null

    /** 필터 칩 숫자를 셀 때 쓰는, 메모리에서 거르는 조건을 뺀 조건. */
    fun withoutComputedConditions(): SalesLeadManagementSearchCondition =
        copy(memberStatus = null, joined = null, hasActiveDeal = null)
}
