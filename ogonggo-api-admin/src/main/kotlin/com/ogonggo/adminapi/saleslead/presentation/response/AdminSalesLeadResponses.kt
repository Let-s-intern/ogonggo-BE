package com.ogonggo.adminapi.saleslead.presentation.response

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadContractResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadManagerResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberCandidateCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberCandidateResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadStageCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadSummary
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesScheduledNoteResponse
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.user.domain.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val MEMBER_STATUS_DESCRIPTION =
    "오공고 회원 연결 상태. 연결이 있으면 LINKED, 없으면 사람 후보(CANDIDATE), 회사 후보(COMPANY_CANDIDATE) 순으로 봅니다. 자동으로 연결하지 않습니다."
private const val LAST_CONTACTED_DESCRIPTION = "마지막 컨택일. 구분(기록·예정·상태변경)을 가리지 않고 타임라인 메모 중 가장 늦은 날짜입니다. 메모가 없으면 null입니다."
private const val NEXT_SCHEDULED_DESCRIPTION = "다음 예정. 오늘 이후(당일 포함) 가장 이른 예정 메모입니다. 없으면 null입니다."

data class AdminSalesLeadSummaryResponse(
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminSalesLeadManagerResponse?,
    @Schema(description = LAST_CONTACTED_DESCRIPTION)
    val lastContactedDate: LocalDate?,
    @Schema(description = NEXT_SCHEDULED_DESCRIPTION)
    val nextScheduledNote: AdminSalesScheduledNoteResponse?,
    @Schema(description = MEMBER_STATUS_DESCRIPTION)
    val memberStatus: SalesLeadMemberStatus,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadSummary): AdminSalesLeadSummaryResponse = AdminSalesLeadSummaryResponse(
            id = result.id,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            contactChannel = result.contactChannel,
            contact = result.contact,
            source = result.source,
            category = result.category,
            websiteUrl = result.websiteUrl,
            businessNumber = result.businessNumber,
            stage = result.stage,
            manager = result.manager?.let(AdminSalesLeadManagerResponse::from),
            lastContactedDate = result.lastContactedDate,
            nextScheduledNote = result.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
            memberStatus = result.memberStatus,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

/** 세일즈 상세 모달. 고객사 상세(AdminCustomerDetailResponse)와 같은 이름의 칸은 뜻도 같다. */
data class AdminSalesLeadDetailResponse(
    @Schema(description = "모달 대상. 리드는 늘 SALES_LEAD입니다.")
    val targetType: SalesTimelineNoteTargetType,
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    @Schema(description = "연락 채널이 이메일일 때의 연락처. 아니면 null입니다.")
    val email: String?,
    @Schema(description = "연락 채널이 전화일 때의 연락처. 아니면 null입니다.")
    val phone: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    @Schema(description = "리드 단계. 바꾸려면 PATCH /sales-leads/{salesLeadId}/stage")
    val stage: SalesLeadStage,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminSalesLeadManagerResponse?,
    @Schema(description = LAST_CONTACTED_DESCRIPTION)
    val lastContactedDate: LocalDate?,
    @Schema(description = NEXT_SCHEDULED_DESCRIPTION)
    val nextScheduledNote: AdminSalesScheduledNoteResponse?,
    val memo: String?,
    @Schema(description = "타임라인 메모. 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터입니다.")
    val timelineNotes: List<AdminSalesTimelineNoteResponse>,
    @Schema(description = "이 사람의 광고 계약 전부. 연락처가 이메일이면 계약 담당자 이메일이 같은 계약과, 연결한 회원이 신청한 계약입니다. 등록 역순입니다.")
    val advertisementContracts: List<AdminSalesLeadContractResponse>,
    @Schema(description = MEMBER_STATUS_DESCRIPTION)
    val memberStatus: SalesLeadMemberStatus,
    @Schema(description = "연결한 오공고 기업 회원. 없으면 null입니다.")
    val linkedMember: AdminSalesLeadMemberResponse?,
    @Schema(description = "사람 후보 카드. 이메일·이름과 회사·이메일 도메인 중 하나가 맞는 회원입니다. 연결이 있으면 비어 있습니다.")
    val memberCandidates: List<AdminSalesLeadMemberCandidateResponse>,
    @Schema(description = "회사 후보. 사업자등록번호만 같은 회원입니다. 사람 연결은 따로 합니다. 연결이 있으면 비어 있습니다.")
    val companyCandidates: List<AdminSalesLeadMemberCandidateResponse>,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadResult): AdminSalesLeadDetailResponse {
            val summary = result.summary
            return AdminSalesLeadDetailResponse(
                targetType = SalesTimelineNoteTargetType.SALES_LEAD,
                id = summary.id,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                contactChannel = summary.contactChannel,
                contact = summary.contact,
                email = result.email,
                phone = result.phone,
                source = summary.source,
                category = summary.category,
                websiteUrl = summary.websiteUrl,
                businessNumber = summary.businessNumber,
                stage = summary.stage,
                manager = summary.manager?.let(AdminSalesLeadManagerResponse::from),
                lastContactedDate = summary.lastContactedDate,
                nextScheduledNote = summary.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
                memo = result.memo,
                timelineNotes = result.timelineNotes.map(AdminSalesTimelineNoteResponse::from),
                advertisementContracts = result.advertisementContracts.map(AdminSalesLeadContractResponse::from),
                memberStatus = summary.memberStatus,
                linkedMember = result.linkedMember?.let(AdminSalesLeadMemberResponse::from),
                memberCandidates = result.memberCandidates.map(AdminSalesLeadMemberCandidateResponse::from),
                companyCandidates = result.companyCandidates.map(AdminSalesLeadMemberCandidateResponse::from),
                registeredAt = summary.registeredAt,
                updatedAt = summary.updatedAt,
            )
        }
    }
}

data class AdminSalesLeadManagerResponse(
    val userId: Long,
    @Schema(description = "프로필 이름, 없으면 닉네임. 프로필이 없으면 null입니다.")
    val name: String?,
) {
    companion object {
        internal fun from(result: AdminSalesLeadManagerResult): AdminSalesLeadManagerResponse =
            AdminSalesLeadManagerResponse(userId = result.userId, name = result.name)
    }
}

data class AdminSalesLeadContractResponse(
    val contractId: Long,
    @Schema(description = "공고명")
    val recruitmentTitle: String,
    val status: AdvertisementContractStatus,
    @Schema(description = "신청 때 적은 예정 예산(원). 없을 수 있습니다.")
    val budgetAmount: Int?,
    @Schema(description = "협의로 정한 실제 결제 금액(원). 없을 수 있습니다.")
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadContractResult): AdminSalesLeadContractResponse = AdminSalesLeadContractResponse(
            contractId = result.contractId,
            recruitmentTitle = result.recruitmentTitle,
            status = result.status,
            budgetAmount = result.budgetAmount,
            paymentAmount = result.paymentAmount,
            registeredAt = result.registeredAt,
        )
    }
}

data class AdminSalesLeadStageCountResponse(
    @Schema(description = "삭제되지 않은 리드 전체 수")
    val total: Long,
    @Schema(description = "단계별 리드 수. 모든 단계를 정의 순서대로 담고, 리드가 없는 단계는 0입니다.")
    val counts: Map<SalesLeadStage, Long>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadStageCountResult): AdminSalesLeadStageCountResponse =
            AdminSalesLeadStageCountResponse(total = result.total, counts = result.counts)
    }
}

data class AdminSalesLeadCsvImportResponse(
    @Schema(description = "새로 만든 리드 수")
    val createdCount: Int,
    @Schema(description = "같은 연락처의 리드가 이미 있거나 파일 앞 행과 연락처가 같아 건너뛴 행 수")
    val skippedCount: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadCsvImportResult): AdminSalesLeadCsvImportResponse =
            AdminSalesLeadCsvImportResponse(createdCount = result.createdCount, skippedCount = result.skippedCount)
    }
}

data class AdminSalesLeadMemberResponse(
    val userId: Long,
    @Schema(description = "로그인 이메일")
    val email: String?,
    val status: UserStatus,
    @Schema(description = "기관명. 기업 정보가 없는 계정이면 null입니다.")
    val organizationName: String?,
    @Schema(description = "담당자 이름. 기업 정보가 없는 계정이면 null입니다.")
    val managerName: String?,
) {
    companion object {
        internal fun from(result: AdminSalesLeadMemberResult): AdminSalesLeadMemberResponse = AdminSalesLeadMemberResponse(
            userId = result.userId,
            email = result.email,
            status = result.status,
            organizationName = result.organizationName,
            managerName = result.managerName,
        )
    }
}

data class AdminSalesLeadMemberCandidateResponse(
    val member: AdminSalesLeadMemberResponse,
    @Schema(description = "후보로 본 근거")
    val reasons: List<SalesLeadMemberMatchReason>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadMemberCandidateResult): AdminSalesLeadMemberCandidateResponse =
            AdminSalesLeadMemberCandidateResponse(
                member = AdminSalesLeadMemberResponse.from(result.member),
                reasons = result.reasons,
            )
    }
}

data class AdminSalesLeadMemberCandidateCountResponse(
    @Schema(description = "연결하지 않은 리드 중 사람 후보가 있는 리드 수")
    val candidate: Int,
    @Schema(description = "연결하지 않은 리드 중 사람 후보 없이 회사 후보만 있는 리드 수")
    val companyCandidate: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadMemberCandidateCountResult): AdminSalesLeadMemberCandidateCountResponse =
            AdminSalesLeadMemberCandidateCountResponse(candidate = result.candidate, companyCandidate = result.companyCandidate)
    }
}
