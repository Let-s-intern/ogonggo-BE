package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadMatchKey
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLink
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLinkStatus
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatcher
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.saleslead.implement.dto.SalesLeadCompanyMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadCompanyMemberPageDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberCandidateDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberMatchDto
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberLinkJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.user.domain.UserStatus
import org.springframework.data.domain.PageRequest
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

    /** [readStatuses]와 같고, 이미 읽은 기업 회원 전체([members])로 견준다. */
    internal fun readStatuses(salesLeads: List<SalesLead>, members: List<SalesLeadMemberDto>): Map<Long, SalesLeadMemberStatus> =
        statusesOf(salesLeads.map { it.toMatchKey() }, members)

    /** 삭제되지 않은 모든 리드의 연결 상태. 배너 숫자에 쓴다. */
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

    /** 모든 기업 회원. 탈퇴한 회원도 연결을 보여 주려고 함께 읽는다. */
    internal fun readAllCompanyMembers(): List<SalesLeadMemberDto> = salesLeadMemberQueryRepository.findAllCompanyMembers()

    /** 지우지 않은 행과 연결되지 않은 탈퇴하지 않은 기업 회원을 가입 역순으로 한 쪽 준다(2026-12-07, LC-3707). */
    fun readUnlinkedCompanyMembers(keyword: String?, page: Int, size: Int): SalesLeadCompanyMemberPageDto {
        validatePageRequest(page, size)
        val result = salesLeadMemberQueryRepository.findUnlinkedCompanyMembers(keyword, PageRequest.of(page, size))
        return SalesLeadCompanyMemberPageDto(
            items = result.content,
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /** 넘긴 식별자 중 탈퇴하지 않은 기업 회원. 없거나 기업 회원이 아닌 식별자는 빠진다. */
    fun readCompanyMembers(userIds: Collection<Long>): List<SalesLeadCompanyMemberDto> =
        userIds.distinct().chunked(LINK_CHUNK_SIZE).flatMap(salesLeadMemberQueryRepository::findCompanyMembers)

    /** 넘긴 회원 중 지우지 않은 행과 연결된 회원. */
    fun readLinkedMemberIds(userIds: Collection<Long>): Set<Long> =
        userIds.distinct().chunked(LINK_CHUNK_SIZE).flatMap(salesLeadMemberQueryRepository::findLinkedUserIds).toSet()

    /** 연결한 기업 회원 식별자. 연결이 없으면 null이다. */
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

    private fun statusesOf(
        keys: List<SalesLeadMatchKey>,
        knownMembers: List<SalesLeadMemberDto>? = null,
    ): Map<Long, SalesLeadMemberStatus> {
        if (keys.isEmpty()) return emptyMap()
        val members = knownMembers ?: salesLeadMemberQueryRepository.findAllCompanyMembers()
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
        email = email,
        businessNumber = businessNumber,
    )

    private companion object {
        const val LINK_CHUNK_SIZE = 500
    }
}
