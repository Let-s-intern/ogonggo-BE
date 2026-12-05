package com.ogonggo.core.customer.domain

import com.ogonggo.core.enumeration.EnumField

/**
 * 고객사 영업 단계다(2026-12-05, LC-3704). 세일즈 대시보드 칸반의 열과 같다.
 * 단계 사이에 선후 관계가 없어 어느 단계로든 옮길 수 있다. 새 고객사와 리드에서 보낸 고객사는 컨택 시작에서 출발한다.
 */
enum class CustomerStage(
    override val code: Int,
    override val desc: String,
) : EnumField {
    CONTACT_STARTED(1, "컨택 시작"),
    IN_DISCUSSION(2, "논의 진행 중"),
    AWAITING_CONTRACT(3, "계약·결제 대기"),
    IN_BUSINESS(4, "사업 진행 중"),
    AD_COMPLETED(5, "광고 완료"),
    SETTLED(6, "정산 완료"),
    ;

    companion object {
        val INITIAL: CustomerStage = CONTACT_STARTED
    }
}
