package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadMatchKey
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLink
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLinkStatus
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatcher
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberCandidateDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberMatchDto
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberLinkJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.user.domain.UserStatus
import org.springframework.stereotype.Component

/**
 * 리드와 오공고 기업 회원의 연결과 후보를 읽는다. 후보는 저장하지 않고 읽을 때마다 기업 회원 전체와 견준다.
 * 기업 회원이 적어(2026-12 기준 25명) 메모리에서 견준다. 탈퇴한 회원은 후보로 보지 않는다.
 */
@Component
class SalesLeadMemberReader internal constructor(
    private val salesLeadMemberLinkRepository: SalesLeadMemberLinkJpaRepository,
    private val salesLeadMemberQueryRepository: SalesLeadMemberQueryRepository,
) {

    /** 넘긴 리드마다 연결 상태. 모든 리드가 맵에 있다. */
    fun readStatuses(salesLeads: List<SalesLead>): Map<Long, SalesLeadMemberStatus> =
        statusesOf(salesLeads.map { it.toMatchKey() })

    /** 삭제되지 않은 모든 리드의 연결 상태. 배너 숫자와 목록 필터에 쓴다. */
    fun readAllStatuses(): Map<Long, SalesLeadMemberStatus> =
        statusesOf(salesLeadMemberQueryRepository.findAllMatchKeys())

    fun readMatch(salesLead: SalesLead): SalesLeadMemberMatchDto {
        val salesLeadId = checkNotNull(salesLead.id)
        return matchOf(
            key = salesLead.toMatchKey(),
            links = salesLeadMemberLinkRepository.findAllBySalesLeadId(salesLeadId),
            members = salesLeadMemberQueryRepository.findAllCompanyMembers(),
        )
    }

    /** 연결한 기업 회원 식별자. 연결이 없으면 null이다. 고객사로 보낼 때 연결을 옮긴다. */
    fun readLinkedUserId(salesLeadId: Long): Long? =
        salesLeadMemberLinkRepository.findAllBySalesLeadId(salesLeadId)
            .firstOrNull { it.status == SalesLeadMemberLinkStatus.LINKED }
            ?.userId

    /** 넘긴 리드마다 연결한 기업 회원 식별자. 연결이 없는 리드는 맵에 없다. */
    fun readLinkedUserIds(salesLeadIds: Collection<Long>): Map<Long, Long> =
        salesLeadIds.distinct().chunked(LINK_CHUNK_SIZE)
            .flatMap(salesLeadMemberLinkRepository::findAllBySalesLeadIdIn)
            .filter { it.status == SalesLeadMemberLinkStatus.LINKED }
            .associate { it.salesLeadId to it.userId }

    private fun statusesOf(keys: List<SalesLeadMatchKey>): Map<Long, SalesLeadMemberStatus> {
        if (keys.isEmpty()) return emptyMap()
        val members = salesLeadMemberQueryRepository.findAllCompanyMembers()
        val links = keys.map { it.salesLeadId }.chunked(LINK_CHUNK_SIZE)
            .flatMap(salesLeadMemberLinkRepository::findAllBySalesLeadIdIn)
            .groupBy { it.salesLeadId }
        return keys.associate { key -> key.salesLeadId to matchOf(key, links[key.salesLeadId].orEmpty(), members).status }
    }

    private fun matchOf(
        key: SalesLeadMatchKey,
        links: List<SalesLeadMemberLink>,
        members: List<SalesLeadMemberDto>,
    ): SalesLeadMemberMatchDto {
        val linkedUserId = links.firstOrNull { it.status == SalesLeadMemberLinkStatus.LINKED }?.userId
        val linkedMember = linkedUserId?.let { userId -> members.firstOrNull { it.userId == userId } }
        if (linkedMember != null) {
            return SalesLeadMemberMatchDto(SalesLeadMemberStatus.LINKED, linkedMember, emptyList(), emptyList())
        }

        val dismissed = links.filter { it.status == SalesLeadMemberLinkStatus.DISMISSED }.mapTo(HashSet()) { it.userId }
        val matched = members
            .filter { it.status != UserStatus.WITHDRAWN && it.userId !in dismissed }
            .mapNotNull { member ->
                SalesLeadMemberMatcher.reasons(key, member.toMatchTarget())
                    .takeIf { it.isNotEmpty() }
                    ?.let { SalesLeadMemberCandidateDto(member, it) }
            }
        val (candidates, companyCandidates) = matched.partition { candidate ->
            candidate.reasons.any { it in SalesLeadMemberMatchReason.PERSON_REASONS }
        }
        val status = when {
            candidates.isNotEmpty() -> SalesLeadMemberStatus.CANDIDATE
            companyCandidates.isNotEmpty() -> SalesLeadMemberStatus.COMPANY_CANDIDATE
            else -> SalesLeadMemberStatus.NONE
        }
        return SalesLeadMemberMatchDto(status, null, candidates, companyCandidates)
    }

    private fun SalesLead.toMatchKey(): SalesLeadMatchKey = SalesLeadMatchKey(
        salesLeadId = checkNotNull(id),
        companyName = companyName,
        name = name,
        contact = contact,
        businessNumber = businessNumber,
    )

    private companion object {
        const val LINK_CHUNK_SIZE = 500
    }
}
