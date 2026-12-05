package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberCandidateDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesLeadPageResult(
    val items: List<AdminSalesLeadSummary>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

/** 목록 항목. 메모와 타임라인은 상세에만 싣는다. */
data class AdminSalesLeadSummary(
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val manager: AdminSalesLeadManagerResult?,
    /** 타임라인 메모 중 가장 늦은 날짜. 메모가 없으면 null이다. */
    val lastContactedDate: LocalDate?,
    /** 오늘 이후(당일 포함) 가장 이른 예정 메모. 없으면 null이다. */
    val nextScheduledNote: AdminSalesScheduledNoteResult?,
    /** 오공고 회원 연결 상태. 목록의 "오공고 가입" 칸이다. */
    val memberStatus: SalesLeadMemberStatus,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(
            salesLead: SalesLead,
            managerNames: Map<Long, String?>,
            lastContactedDate: LocalDate?,
            nextScheduledNote: AdminSalesScheduledNoteResult?,
            memberStatus: SalesLeadMemberStatus,
        ): AdminSalesLeadSummary = AdminSalesLeadSummary(
            id = salesLead.requiredId(),
            companyName = salesLead.companyName,
            name = salesLead.name,
            title = salesLead.title,
            contactChannel = salesLead.contactChannel,
            contact = salesLead.contact,
            source = salesLead.source,
            category = salesLead.category,
            websiteUrl = salesLead.websiteUrl,
            businessNumber = salesLead.businessNumber,
            stage = salesLead.stage,
            manager = salesLead.managerUserId?.let { AdminSalesLeadManagerResult(it, managerNames[it]) },
            lastContactedDate = lastContactedDate,
            nextScheduledNote = nextScheduledNote,
            memberStatus = memberStatus,
            registeredAt = salesLead.createdAt,
            updatedAt = salesLead.updatedAt,
        )
    }
}

/** 담당 관리자. 프로필이 없으면 이름이 null이다. */
data class AdminSalesLeadManagerResult(
    val userId: Long,
    val name: String?,
)

/**
 * 리드 상세(세일즈 상세 모달). 고객사 상세와 칸 이름을 맞췄다.
 * 이메일·전화는 연락 채널이 이메일·전화일 때 연락처를 옮겨 담는다.
 */
data class AdminSalesLeadResult(
    val summary: AdminSalesLeadSummary,
    val email: String?,
    val phone: String?,
    val memo: String?,
    /** 날짜가 늦은 순이다. */
    val timelineNotes: List<AdminSalesTimelineNoteResult>,
    /** 이 사람의 광고 계약 전부. 등록 역순이다. */
    val advertisementContracts: List<AdminSalesLeadContractResult>,
    /** 연결한 오공고 기업 회원. 없으면 null이다. */
    val linkedMember: AdminSalesLeadMemberResult?,
    /** 사람 후보. 연결이 있으면 비어 있다. */
    val memberCandidates: List<AdminSalesLeadMemberCandidateResult>,
    /** 사업자등록번호만 같은 회사 후보. 연결이 있으면 비어 있다. */
    val companyCandidates: List<AdminSalesLeadMemberCandidateResult>,
)

data class AdminSalesLeadContractResult(
    val contractId: Long,
    val recruitmentTitle: String,
    val status: AdvertisementContractStatus,
    val budgetAmount: Int?,
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(contract: CustomerContractDto): AdminSalesLeadContractResult = AdminSalesLeadContractResult(
            contractId = contract.contractId,
            recruitmentTitle = contract.recruitmentTitle,
            status = contract.status,
            budgetAmount = contract.budgetAmount,
            paymentAmount = contract.paymentAmount,
            registeredAt = contract.registeredAt,
        )
    }
}

data class AdminSalesLeadMemberResult(
    val userId: Long,
    val email: String?,
    val status: UserStatus,
    val organizationName: String?,
    val managerName: String?,
) {
    companion object {
        internal fun from(member: SalesLeadMemberDto): AdminSalesLeadMemberResult = AdminSalesLeadMemberResult(
            userId = member.userId,
            email = member.email,
            status = member.status,
            organizationName = member.organizationName,
            managerName = member.managerName,
        )
    }
}

data class AdminSalesLeadMemberCandidateResult(
    val member: AdminSalesLeadMemberResult,
    /** 후보로 본 근거. enum 정의 순서다. */
    val reasons: List<SalesLeadMemberMatchReason>,
) {
    companion object {
        internal fun from(candidate: SalesLeadMemberCandidateDto): AdminSalesLeadMemberCandidateResult =
            AdminSalesLeadMemberCandidateResult(
                member = AdminSalesLeadMemberResult.from(candidate.member),
                reasons = candidate.reasons.sorted(),
            )
    }
}

/** 보드 상단 배너 숫자. 연결하지 않은 리드 중 후보가 있는 리드 수다. */
data class AdminSalesLeadMemberCandidateCountResult(
    val candidate: Int,
    val companyCandidate: Int,
)

data class AdminSalesLeadStageCountResult(
    val total: Long,
    /** 모든 단계를 정의 순서대로 담고, 리드가 없는 단계는 0이다. */
    val counts: Map<SalesLeadStage, Long>,
)

data class AdminSalesLeadCsvImportResult(
    val createdCount: Int,
    /** 같은 연락처의 리드가 이미 있거나 파일 앞 행과 연락처가 같아 건너뛴 행 수. */
    val skippedCount: Int,
)

internal fun SalesLead.requiredId(): Long = checkNotNull(id) { "리드 식별자가 없습니다." }
