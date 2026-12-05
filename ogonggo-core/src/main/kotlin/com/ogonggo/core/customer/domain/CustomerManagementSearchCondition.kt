package com.ogonggo.core.customer.domain

/** 관리자 콘솔 고객사 목록의 선택 조건이다. null인 조건은 적용하지 않는다. */
data class CustomerManagementSearchCondition(
    /** 회사명·이름·이메일에서 대소문자를 가리지 않고 부분 일치로 찾는다. 전화번호는 숫자만 견준다. */
    val keyword: String? = null,
    /** 담당 관리자 식별자(users.id). */
    val managerUserId: Long? = null,
    /** 오공고 가입 여부. */
    val joined: Boolean? = null,
    /** 진행 중인 광고 계약(딜)이 있는지. */
    val hasActiveDeal: Boolean? = null,
    /** 영업 단계. */
    val stage: CustomerStage? = null,
)
