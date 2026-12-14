package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus

/**
 * 리드·고객사 행과 광고 계약이 같은 사람의 것인지 본다.
 *
 * - 이 사람의 계약: 이 행에 연결한 오공고 회원이 신청한 계약(`advertisement_contract.user_id`)이다. 연결 회원이 없으면 계약도 없다.
 *   계약 담당자 이메일만 같은 계약은 붙이지 않는다(2026-12-07, LC-3708. 그 전에는 이메일이 같아도 붙였다).
 * - 구분(리드·고객사)과 상관없이 모든 행에 같은 규칙을 쓴다(2026-12-07, LC-3705).
 * - 진행 중 딜·누적 거래액·세일즈 보드 카드의 대표 계약은 유료 계약([DEAL_SOURCES])만 센다. 비즈니스 공고 등록 계약은
 *   목록에 보이지만 딜이 아니다(2026-12-07, LC-3708). 세일즈가 어드민에서 만든 계약도 유료 계약이다(2026-12-11, LC-3730).
 * - 누적 거래액은 승인 계약([AdvertisementContractStatus.APPROVED_STATUSES]: 승인·진행 중·완료)을 센다(2026-12-14, LC-3740).
 */
object SalesLeadContractMatcher {

    /** 진행 중 딜로 보는 계약 상태. 반려는 끝난 계약이다. */
    val ACTIVE_DEAL_STATUSES: Set<AdvertisementContractStatus> =
        setOf(AdvertisementContractStatus.REQUESTED, AdvertisementContractStatus.NEGOTIATING)

    /** 딜·거래액으로 세는 계약 경로. 광고 신청 폼과 어드민 등록이 유료 계약이다. */
    val DEAL_SOURCES: Set<AdvertisementContractSource> =
        setOf(AdvertisementContractSource.APPLICATION_FORM, AdvertisementContractSource.ADMIN)

    fun isOwnContract(linkedUserId: Long?, contractUserId: Long?): Boolean =
        linkedUserId != null && linkedUserId == contractUserId
}
