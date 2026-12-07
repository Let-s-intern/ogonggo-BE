package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus

/**
 * 리드·고객사 행과 광고 계약이 같은 사람의 것인지 본다.
 *
 * - 이 사람의 계약: 이 행에 연결한 오공고 회원이 신청한 계약(`advertisement_contract.user_id`)이다. 연결 회원이 없으면 계약도 없다.
 *   계약 담당자 이메일만 같은 계약은 붙이지 않는다(2026-12-07, LC-3708. 그 전에는 이메일이 같아도 붙였다).
 * - 구분(리드·고객사)과 상관없이 모든 행에 같은 규칙을 쓴다(2026-12-07, LC-3705).
 */
object SalesLeadContractMatcher {

    /** 진행 중 딜로 보는 계약 상태. 반려는 끝난 계약이다. */
    val ACTIVE_DEAL_STATUSES: Set<AdvertisementContractStatus> =
        setOf(AdvertisementContractStatus.REQUESTED, AdvertisementContractStatus.NEGOTIATING)

    fun isOwnContract(linkedUserId: Long?, contractUserId: Long?): Boolean =
        linkedUserId != null && linkedUserId == contractUserId
}
