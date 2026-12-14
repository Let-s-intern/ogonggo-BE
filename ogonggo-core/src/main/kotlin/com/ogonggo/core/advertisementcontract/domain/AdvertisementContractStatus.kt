package com.ogonggo.core.advertisementcontract.domain

import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.enumeration.EnumField

/**
 * 광고 계약이 어디까지 왔는지다. 신청 폼으로 들어온 계약은 신청 → 협의 중 → 승인 → 진행 중 → 완료로 가고 반려는 따로다.
 * 비즈니스 공고 계약은 승인까지 공고 검수 상태를 그대로 따른다([of]).
 *
 * 진행 중·완료는 승인 뒤 광고를 집행하는 동안과 끝난 뒤다(2026-12-14, LC-3740). 승인과 함께 승인 계약([APPROVED_STATUSES])으로 센다.
 * 선언 순서가 화면의 순서이고, code는 더한 순서라 반려 뒤 번호다.
 *
 * 영업이 잘못 바꾼 상태를 되돌릴 수 있도록 값 사이의 전이를 막지 않는다.
 */
enum class AdvertisementContractStatus(
    override val code: Int,
    override val desc: String,
) : EnumField {
    REQUESTED(1, "신청"),
    NEGOTIATING(2, "협의 중"),
    APPROVED(3, "승인"),
    IN_PROGRESS(5, "진행 중"),
    COMPLETED(6, "완료"),
    REJECTED(4, "반려"),
    ;

    companion object {
        /** 승인 계약으로 보는 상태. 승인과 그 뒤인 진행 중·완료다. 리드의 누적 거래액이 이 상태의 계약을 센다. */
        val APPROVED_STATUSES: Set<AdvertisementContractStatus> = setOf(APPROVED, IN_PROGRESS, COMPLETED)

        /** 승인 뒤 집행에 들어간 상태. 비즈니스 공고 계약도 이 상태가 되면 공고 검수를 더 따르지 않는다. */
        val EXECUTION_STATUSES: Set<AdvertisementContractStatus> = setOf(IN_PROGRESS, COMPLETED)

        /** 비즈니스 공고의 검수 상태에 맞는 계약 상태다. 검수 대기는 신청이다. */
        fun of(reviewStatus: ContentReviewStatus): AdvertisementContractStatus = when (reviewStatus) {
            ContentReviewStatus.PENDING -> REQUESTED
            ContentReviewStatus.APPROVED -> APPROVED
            ContentReviewStatus.REJECTED -> REJECTED
        }
    }
}
