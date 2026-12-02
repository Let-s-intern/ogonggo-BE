package com.ogonggo.adminapi.saleslead.presentation.response

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadActivityResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberCandidateCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberCandidateResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadStageCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadSummary
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.user.domain.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesLeadSummaryResponse(
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    @Schema(description = "이메일. 연락 채널과 상관없이 따로 가집니다. 없으면 null입니다.")
    val email: String?,
    @Schema(description = "전화번호. 받은 그대로입니다. 없으면 null입니다.")
    val phone: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    @Schema(description = "컨택 기록 중 가장 늦은 날. 기록이 없으면 null입니다.")
    val lastContactedDate: LocalDate?,
    @Schema(description = "오공고 회원 연결 상태. 연결이 있으면 LINKED, 없으면 사람 후보(CANDIDATE), 회사 후보(COMPANY_CANDIDATE) 순으로 봅니다. 자동으로 연결하지 않습니다.")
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
            email = result.email,
            phone = result.phone,
            source = result.source,
            category = result.category,
            websiteUrl = result.websiteUrl,
            businessNumber = result.businessNumber,
            stage = result.stage,
            nextActionDate = result.nextActionDate,
            nextAction = result.nextAction,
            lastContactedDate = result.lastContactedDate,
            memberStatus = result.memberStatus,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

data class AdminSalesLeadDetailResponse(
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    @Schema(description = "이메일. 연락 채널과 상관없이 따로 가집니다. 없으면 null입니다.")
    val email: String?,
    @Schema(description = "전화번호. 받은 그대로입니다. 없으면 null입니다.")
    val phone: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    @Schema(description = "컨택 기록 중 가장 늦은 날. 기록이 없으면 null입니다.")
    val lastContactedDate: LocalDate?,
    val memo: String?,
    @Schema(description = "컨택 기록. 연락한 날이 늦은 순입니다.")
    val activities: List<AdminSalesLeadActivityResponse>,
    @Schema(description = "오공고 회원 연결 상태. 연결이 있으면 LINKED, 없으면 사람 후보(CANDIDATE), 회사 후보(COMPANY_CANDIDATE) 순으로 봅니다. 자동으로 연결하지 않습니다.")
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
                id = summary.id,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                contactChannel = summary.contactChannel,
                contact = summary.contact,
                email = summary.email,
                phone = summary.phone,
                source = summary.source,
                category = summary.category,
                websiteUrl = summary.websiteUrl,
                businessNumber = summary.businessNumber,
                stage = summary.stage,
                nextActionDate = summary.nextActionDate,
                nextAction = summary.nextAction,
                lastContactedDate = summary.lastContactedDate,
                memo = result.memo,
                activities = result.activities.map(AdminSalesLeadActivityResponse::from),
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

data class AdminSalesLeadActivityResponse(
    val id: Long,
    val contactedDate: LocalDate,
    val content: String,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadActivityResult): AdminSalesLeadActivityResponse = AdminSalesLeadActivityResponse(
            id = result.id,
            contactedDate = result.contactedDate,
            content = result.content,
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
