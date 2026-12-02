package com.ogonggo.core.customer.domain

import com.ogonggo.core.enumeration.EnumField

/** 고객사 회사 단위 목록의 정렬 기준이다. 어느 쪽이든 총 결제액이 같거나 회사명이 같으면 정규화한 회사명 순으로 확정한다. */
enum class CustomerCompanySortType(
    override val code: Int,
    override val desc: String,
) : EnumField {
    COMPANY_NAME(1, "회사명순"),
    TOTAL_PAYMENT_DESC(2, "총 결제액 높은 순"),
}
