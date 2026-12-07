package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadPersonIndex
import com.ogonggo.core.saleslead.domain.SalesLeadPersonKey
import com.ogonggo.core.saleslead.implement.SalesLeadAppender
import com.ogonggo.core.saleslead.implement.SalesLeadMemberLinkManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.saleslead.implement.dto.SalesLeadCompanyMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 리드·고객사 행과 연결되지 않은 비즈니스 회원을 리드로 옮기는 관리자 콘솔 유스케이스다(2026-12-07, LC-3707).
 * 비슷한 리드는 같은 사람 규칙([SalesLeadPersonKey])으로 찾되 다른 회원과 이미 연결된 행은 보지 않는다.
 */
@Service
class AdminSalesLeadMemberImportService(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadMemberLinkManager: SalesLeadMemberLinkManager,
) {

    fun getUnlinkedMembers(keyword: String?, page: Int, size: Int): AdminSalesLeadUnlinkedMemberPageResult {
        val result = salesLeadMemberReader.readUnlinkedCompanyMembers(keyword, page, size)
        val index = readUnlinkedLeadIndex()
        return AdminSalesLeadUnlinkedMemberPageResult(
            items = result.items.map { AdminSalesLeadUnlinkedMemberResult.from(it, index.findMember(it)?.requiredId()) },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /**
     * 회원마다 비슷한 리드(회원과 연결되지 않은 행)가 있으면 그 행에 연결만 하고, 없으면 회원 값으로 리드를 만들어 연결한다. 한 트랜잭션이다.
     * 이미 연결된 회원, 없거나 기업 회원이 아니거나 탈퇴한 회원, 기업명이 없는 회원은 건너뛴다.
     * 한 행에는 이 요청에서 회원 하나만 잇는다. 두 회원이 같은 행에 맞으면 뒤 회원은 새 리드를 만든다.
     * 새 리드는 구분 리드, 단계 시작 전이고 첫 연락 수단·카테고리는 비운다.
     */
    @Transactional
    fun importMembers(userIds: List<Long>): AdminSalesLeadMemberImportResult {
        val members = salesLeadMemberReader.readCompanyMembers(userIds).associateBy { it.userId }
        val alreadyLinked = salesLeadMemberReader.readLinkedMemberIds(userIds)
        val index = readUnlinkedLeadIndex()
        val usedSalesLeadIds = mutableSetOf<Long>()
        var created = 0
        var linked = 0
        userIds.forEach { userId ->
            val member = members[userId]?.takeIf { userId !in alreadyLinked && !it.organizationName.isNullOrBlank() } ?: return@forEach
            val similar = index.findMember(member)?.takeIf { usedSalesLeadIds.add(it.requiredId()) }
            if (similar != null) {
                salesLeadReader.readForUpdate(similar.requiredId())
                salesLeadMemberLinkManager.link(similar.requiredId(), userId)
                linked++
            } else {
                val salesLeadId = salesLeadAppender.append(member.toFields(), SalesLeadKind.LEAD).requiredId()
                salesLeadMemberLinkManager.link(salesLeadId, userId)
                created++
            }
        }
        return AdminSalesLeadMemberImportResult(createdCount = created, linkedCount = linked, skippedCount = userIds.size - created - linked)
    }

    /** 회원과 연결되지 않은 지우지 않은 행을 등록 순으로 넣은 같은 사람 색인. */
    private fun readUnlinkedLeadIndex(): SalesLeadPersonIndex<SalesLead> {
        val salesLeads = salesLeadReader.readAllActive()
        val linkedSalesLeadIds = salesLeadMemberReader.readLinkedUserIds(salesLeads.map { it.requiredId() }).keys
        return SalesLeadPersonIndex.of(
            salesLeads.filter { it.requiredId() !in linkedSalesLeadIds }.sortedBy { it.requiredId() },
            SalesLeadPersonKey::of,
        )
    }

    /** 수신 이메일(없으면 로그인 이메일)과 기업명·담당자 이름으로 찾고, 없으면 로그인 이메일로 한 번 더 찾는다. */
    private fun SalesLeadPersonIndex<SalesLead>.findMember(member: SalesLeadCompanyMemberDto): SalesLead? =
        find(SalesLeadPersonKey.of(member.contactEmail(), member.organizationName.orEmpty(), member.managerName))
            ?: member.email?.let { find(SalesLeadPersonKey.of(it, "", null)) }
}

/** 회원을 리드로 옮길 때 쓰는 이메일. 수신 이메일이 있으면 그것, 없으면 로그인 이메일이다. 리드 칸보다 길면 로그인 이메일이다. */
internal fun SalesLeadCompanyMemberDto.contactEmail(): String? =
    notificationEmail?.takeIf { it.isNotBlank() && it.length <= SalesLead.MAX_EMAIL_LENGTH } ?: email

/**
 * 회원 값을 리드 칸으로 옮긴다(프론트 `salesLeadPrefillFromMember`와 같은 대응). 회사명=기업명, 이름=담당자 이름, 직함=담당자 직책,
 * 이메일=수신 이메일(없으면 로그인 이메일), 전화=담당자 연락처, 웹사이트=홈페이지, 사업자등록번호. 리드 칸보다 긴 이름은 자른다.
 */
private fun SalesLeadCompanyMemberDto.toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
    companyName = checkNotNull(organizationName).trim().take(SalesLead.MAX_COMPANY_NAME_LENGTH),
    name = managerName?.trim()?.take(SalesLead.MAX_NAME_LENGTH)?.takeIf { it.isNotEmpty() },
    title = managerTitle?.trim()?.take(SalesLead.MAX_TITLE_LENGTH)?.takeIf { it.isNotEmpty() },
    email = contactEmail()?.trim()?.takeIf { it.isNotEmpty() },
    phone = managerPhone?.trim()?.take(SalesLead.MAX_PHONE_LENGTH)?.takeIf { it.isNotEmpty() },
    sourceOptionId = null,
    categoryOptionId = null,
    websiteUrl = homepageUrl?.trim()?.take(SalesLead.MAX_WEBSITE_URL_LENGTH)?.takeIf { it.isNotEmpty() },
    businessNumber = businessNumber?.trim()?.take(SalesLead.MAX_BUSINESS_NUMBER_LENGTH)?.takeIf { it.isNotEmpty() },
    managerUserId = null,
    memo = null,
)
