package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.companyname.domain.CompanyIdentity

/**
 * 리드 담당자와 광고 계약이 같은 사람의 것인지 본다. 이메일 정리는 [CompanyIdentity]를 따른다.
 *
 * - 이 사람의 계약: 계약 담당자 이메일이 리드 [SalesLead.email]과 같거나 계약을 신청한 회원이 이 리드에 연결한 회원이다
 *   (사람 기준, 2026-12-01 결정). 비즈니스 공고 계약은 이메일 없이 회원만 있어서 둘째 조건이 필요하다.
 * - 구분(리드·고객사)과 상관없이 모든 행에 같은 규칙을 쓴다(2026-12-07, LC-3705).
 */
object SalesLeadContractMatcher {

    /** 진행 중 딜로 보는 계약 상태. 반려는 끝난 계약이다. */
    val ACTIVE_DEAL_STATUSES: Set<AdvertisementContractStatus> =
        setOf(AdvertisementContractStatus.REQUESTED, AdvertisementContractStatus.NEGOTIATING)

    fun isOwnContract(leadEmail: String?, linkedUserId: Long?, contractEmail: String?, contractUserId: Long?): Boolean {
        val email = leadEmail?.let(CompanyIdentity::normalizeEmail)
        val sameEmail = email != null && email == contractEmail?.let(CompanyIdentity::normalizeEmail)
        val sameMember = linkedUserId != null && linkedUserId == contractUserId
        return sameEmail || sameMember
    }
}
