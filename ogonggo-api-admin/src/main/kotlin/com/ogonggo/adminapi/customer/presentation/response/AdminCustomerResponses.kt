package com.ogonggo.adminapi.customer.presentation.response

import com.ogonggo.adminapi.customer.business.AdminCustomerColleagueResult
import com.ogonggo.adminapi.customer.business.AdminCustomerDealResult
import com.ogonggo.adminapi.customer.business.AdminCustomerFilterCountResult
import com.ogonggo.adminapi.customer.business.AdminCustomerManagerResult
import com.ogonggo.adminapi.customer.business.AdminCustomerMemberCandidateResult
import com.ogonggo.adminapi.customer.business.AdminCustomerMemberResult
import com.ogonggo.adminapi.customer.business.AdminCustomerResult
import com.ogonggo.adminapi.customer.business.AdminCustomerSummary
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesScheduledNoteResponse
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerMemberMatchReason
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.user.domain.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val JOINED_DESCRIPTION =
    "오공고 가입. 연결한 회원이 있거나, 법인 표기·공백을 뺀 회사명이 같은 기업 회원이 있으면 true입니다. 탈퇴 회원은 보지 않습니다."
private const val LAST_CONTACTED_DESCRIPTION = "마지막 컨택일. 구분(기록·예정·상태변경)을 가리지 않고 타임라인 메모 중 가장 늦은 날짜입니다. 메모가 없으면 null입니다."
private const val NEXT_SCHEDULED_DESCRIPTION = "다음 예정. 오늘 이후(당일 포함) 가장 이른 예정 메모입니다. 없으면 null입니다."
private const val TOTAL_PAYMENT_DESCRIPTION =
    "누적 거래액(원). 이 사람의 승인(APPROVED) 계약 결제 금액 합입니다. 계약 담당자 이메일이 같거나 연결한 회원이 신청한 계약을 이 사람의 계약으로 봅니다."

data class AdminCustomerSummaryResponse(
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    @Schema(description = "고객사 단계")
    val stage: CustomerStage,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminCustomerManagerResponse?,
    @Schema(description = JOINED_DESCRIPTION)
    val joined: Boolean,
    @Schema(description = "진행 중 딜(신청·협의 중 계약) 중 가장 최근 것. 없으면 null입니다.")
    val latestActiveDeal: AdminCustomerDealResponse?,
    @Schema(description = "진행 중 딜 수")
    val activeDealCount: Int,
    @Schema(description = TOTAL_PAYMENT_DESCRIPTION)
    val totalPaymentAmount: Long,
    @Schema(description = LAST_CONTACTED_DESCRIPTION)
    val lastContactedDate: LocalDate?,
    @Schema(description = NEXT_SCHEDULED_DESCRIPTION)
    val nextScheduledNote: AdminSalesScheduledNoteResponse?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminCustomerSummary): AdminCustomerSummaryResponse = AdminCustomerSummaryResponse(
            id = result.id,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            email = result.email,
            phone = result.phone,
            source = result.source,
            category = result.category,
            stage = result.stage,
            manager = result.manager?.let(AdminCustomerManagerResponse::from),
            joined = result.joined,
            latestActiveDeal = result.latestActiveDeal?.let(AdminCustomerDealResponse::from),
            activeDealCount = result.activeDealCount,
            totalPaymentAmount = result.totalPaymentAmount,
            lastContactedDate = result.lastContactedDate,
            nextScheduledNote = result.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

/** 세일즈 상세 모달. 리드 상세(AdminSalesLeadDetailResponse)와 같은 이름의 칸은 뜻도 같다. */
data class AdminCustomerDetailResponse(
    @Schema(description = "모달 대상. 고객사는 늘 CUSTOMER입니다.")
    val targetType: SalesTimelineNoteTargetType,
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    @Schema(description = "고객사 단계. 바꾸려면 PATCH /customers/{customerId}/stage")
    val stage: CustomerStage,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminCustomerManagerResponse?,
    @Schema(description = JOINED_DESCRIPTION)
    val joined: Boolean,
    @Schema(description = TOTAL_PAYMENT_DESCRIPTION)
    val totalPaymentAmount: Long,
    @Schema(description = LAST_CONTACTED_DESCRIPTION)
    val lastContactedDate: LocalDate?,
    @Schema(description = NEXT_SCHEDULED_DESCRIPTION)
    val nextScheduledNote: AdminSalesScheduledNoteResponse?,
    @Schema(description = "고정 메모")
    val memo: String?,
    @Schema(description = "타임라인 메모. 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터입니다. 리드에서 보낸 고객사는 리드 때의 메모도 있습니다.")
    val timelineNotes: List<AdminSalesTimelineNoteResponse>,
    @Schema(description = "이 사람의 광고 계약 전부(상태 무관). 등록 역순입니다.")
    val advertisementContracts: List<AdminCustomerDealResponse>,
    @Schema(description = "진행 중 딜(신청·협의 중 계약). 등록 역순입니다.")
    val activeDeals: List<AdminCustomerDealResponse>,
    @Schema(description = "연결한 오공고 기업 회원. 없으면 null입니다.")
    val linkedMember: AdminCustomerMemberResponse?,
    @Schema(description = "회원 후보. 이메일·이름과 회사·회사 이메일 도메인 중 하나가 맞는 기업 회원입니다. 연결이 있으면 비어 있습니다.")
    val memberCandidates: List<AdminCustomerMemberCandidateResponse>,
    @Schema(description = "회사명이 같은 다른 담당자. 등록 역순입니다.")
    val sameCompanyCustomers: List<AdminCustomerColleagueResponse>,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminCustomerResult): AdminCustomerDetailResponse {
            val summary = result.summary
            return AdminCustomerDetailResponse(
                targetType = SalesTimelineNoteTargetType.CUSTOMER,
                id = summary.id,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                email = summary.email,
                phone = summary.phone,
                source = summary.source,
                category = summary.category,
                stage = summary.stage,
                manager = summary.manager?.let(AdminCustomerManagerResponse::from),
                joined = summary.joined,
                totalPaymentAmount = summary.totalPaymentAmount,
                lastContactedDate = summary.lastContactedDate,
                nextScheduledNote = summary.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
                memo = result.memo,
                timelineNotes = result.timelineNotes.map(AdminSalesTimelineNoteResponse::from),
                advertisementContracts = result.advertisementContracts.map(AdminCustomerDealResponse::from),
                activeDeals = result.activeDeals.map(AdminCustomerDealResponse::from),
                linkedMember = result.linkedMember?.let(AdminCustomerMemberResponse::from),
                memberCandidates = result.memberCandidates.map(AdminCustomerMemberCandidateResponse::from),
                sameCompanyCustomers = result.sameCompanyCustomers.map(AdminCustomerColleagueResponse::from),
                registeredAt = summary.registeredAt,
                updatedAt = summary.updatedAt,
            )
        }
    }
}

data class AdminCustomerManagerResponse(
    @Schema(description = "관리자 식별자(users.id)")
    val userId: Long,
    @Schema(description = "관리자 이름. 프로필 이름이 없으면 닉네임, 프로필이 없으면 null입니다.")
    val name: String?,
) {
    companion object {
        internal fun from(result: AdminCustomerManagerResult): AdminCustomerManagerResponse =
            AdminCustomerManagerResponse(userId = result.userId, name = result.name)
    }
}

data class AdminCustomerDealResponse(
    @Schema(description = "광고 계약 식별자")
    val contractId: Long,
    @Schema(description = "공고명")
    val recruitmentTitle: String,
    val status: AdvertisementContractStatus,
    @Schema(description = "신청 때 적은 예정 예산(원). 없으면 null입니다.")
    val budgetAmount: Int?,
    @Schema(description = "협의로 정한 실제 결제 금액(원). 없으면 null입니다.")
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminCustomerDealResult): AdminCustomerDealResponse = AdminCustomerDealResponse(
            contractId = result.contractId,
            recruitmentTitle = result.recruitmentTitle,
            status = result.status,
            budgetAmount = result.budgetAmount,
            paymentAmount = result.paymentAmount,
            registeredAt = result.registeredAt,
        )
    }
}

data class AdminCustomerMemberResponse(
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
        internal fun from(result: AdminCustomerMemberResult): AdminCustomerMemberResponse = AdminCustomerMemberResponse(
            userId = result.userId,
            email = result.email,
            status = result.status,
            organizationName = result.organizationName,
            managerName = result.managerName,
        )
    }
}

data class AdminCustomerMemberCandidateResponse(
    val member: AdminCustomerMemberResponse,
    @Schema(description = "후보로 본 근거")
    val reasons: List<CustomerMemberMatchReason>,
) {
    companion object {
        internal fun from(result: AdminCustomerMemberCandidateResult): AdminCustomerMemberCandidateResponse =
            AdminCustomerMemberCandidateResponse(member = AdminCustomerMemberResponse.from(result.member), reasons = result.reasons)
    }
}

data class AdminCustomerColleagueResponse(
    val id: Long,
    val name: String?,
    val title: String?,
) {
    companion object {
        internal fun from(result: AdminCustomerColleagueResult): AdminCustomerColleagueResponse =
            AdminCustomerColleagueResponse(id = result.id, name = result.name, title = result.title)
    }
}

data class AdminCustomerFilterCountResponse(
    @Schema(description = "검색어·담당자 조건에 맞는 고객사 수")
    val total: Int,
    @Schema(description = "그중 오공고 가입")
    val joined: Int,
    @Schema(description = "그중 미가입")
    val notJoined: Int,
    @Schema(description = "그중 진행 중 딜이 있는 고객사")
    val activeDeal: Int,
) {
    companion object {
        internal fun from(result: AdminCustomerFilterCountResult): AdminCustomerFilterCountResponse = AdminCustomerFilterCountResponse(
            total = result.total,
            joined = result.joined,
            notJoined = result.notJoined,
            activeDeal = result.activeDeal,
        )
    }
}
