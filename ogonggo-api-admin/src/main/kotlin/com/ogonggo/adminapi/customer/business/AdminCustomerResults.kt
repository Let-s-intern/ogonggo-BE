package com.ogonggo.adminapi.customer.business

import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerMemberMatchReason
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.customer.implement.dto.CustomerDetailDto
import com.ogonggo.core.customer.implement.dto.CustomerMemberCandidateDto
import com.ogonggo.core.customer.implement.dto.CustomerMemberDto
import com.ogonggo.core.customer.implement.dto.CustomerOverviewDto
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminCustomerPageResult(
    val items: List<AdminCustomerSummary>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

/** 목록 항목. 고정 메모·타임라인·회원 후보·같은 회사는 상세에만 싣는다. */
data class AdminCustomerSummary(
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    val stage: CustomerStage,
    val manager: AdminCustomerManagerResult?,
    /** 연결한 회원이 있거나 회사명이 같은 기업 회원이 있으면 true. 탈퇴 회원은 보지 않는다. */
    val joined: Boolean,
    /** 진행 중 딜 중 가장 최근 계약. 없으면 null이다. */
    val latestActiveDeal: AdminCustomerDealResult?,
    val activeDealCount: Int,
    /** 이 사람의 승인 계약 결제 금액 합(원). */
    val totalPaymentAmount: Long,
    /** 타임라인 메모 중 가장 늦은 날짜. 메모가 없으면 null이다. */
    val lastContactedDate: LocalDate?,
    /** 오늘 이후(당일 포함) 가장 이른 예정 메모. 없으면 null이다. */
    val nextScheduledNote: AdminSalesScheduledNoteResult?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(
            overview: CustomerOverviewDto,
            managers: Map<Long, String?>,
            lastContactedDate: LocalDate?,
            nextScheduledNote: AdminSalesScheduledNoteResult?,
        ): AdminCustomerSummary {
            val customer = overview.customer
            return AdminCustomerSummary(
                id = customer.requiredId(),
                companyName = customer.companyName,
                name = customer.name,
                title = customer.title,
                email = customer.email,
                phone = customer.phone,
                source = customer.source,
                category = customer.category,
                stage = customer.stage,
                manager = customer.managerUserId?.let { AdminCustomerManagerResult(it, managers[it]) },
                joined = overview.joined,
                latestActiveDeal = overview.activeDeals.firstOrNull()?.let(AdminCustomerDealResult::from),
                activeDealCount = overview.activeDeals.size,
                totalPaymentAmount = overview.totalPaymentAmount,
                lastContactedDate = lastContactedDate,
                nextScheduledNote = nextScheduledNote,
                registeredAt = customer.createdAt,
                updatedAt = customer.updatedAt,
            )
        }
    }
}

/** 담당 관리자. 프로필이 없으면 이름이 null이다. */
data class AdminCustomerManagerResult(
    val userId: Long,
    val name: String?,
)

/** 고객사 상세(세일즈 상세 모달). 리드 상세와 칸 이름을 맞췄다. */
data class AdminCustomerResult(
    val summary: AdminCustomerSummary,
    val memo: String?,
    /** 진행 중 딜. 등록 역순이다. */
    val activeDeals: List<AdminCustomerDealResult>,
    /** 이 사람의 광고 계약 전부. 등록 역순이다. */
    val advertisementContracts: List<AdminCustomerDealResult>,
    /** 날짜가 늦은 순이다. */
    val timelineNotes: List<AdminSalesTimelineNoteResult>,
    /** 연결한 오공고 기업 회원. 없으면 null이다. */
    val linkedMember: AdminCustomerMemberResult?,
    /** 회원 후보. 연결이 있으면 비어 있다. */
    val memberCandidates: List<AdminCustomerMemberCandidateResult>,
    /** 회사명이 같은 다른 담당자. 등록 역순이다. */
    val sameCompanyCustomers: List<AdminCustomerColleagueResult>,
) {
    companion object {
        internal fun from(
            detail: CustomerDetailDto,
            managers: Map<Long, String?>,
            timelineNotes: List<AdminSalesTimelineNoteResult>,
            nextScheduledNote: AdminSalesScheduledNoteResult?,
        ): AdminCustomerResult = AdminCustomerResult(
            summary = AdminCustomerSummary.from(detail.overview, managers, timelineNotes.maxOfOrNull { it.date }, nextScheduledNote),
            memo = detail.overview.customer.memo,
            activeDeals = detail.overview.activeDeals.map(AdminCustomerDealResult::from),
            advertisementContracts = detail.overview.contracts.map(AdminCustomerDealResult::from),
            timelineNotes = timelineNotes,
            linkedMember = detail.overview.linkedMember?.let(AdminCustomerMemberResult::from),
            memberCandidates = detail.memberCandidates.map(AdminCustomerMemberCandidateResult::from),
            sameCompanyCustomers = detail.sameCompanyCustomers.map(AdminCustomerColleagueResult::from),
        )
    }
}

data class AdminCustomerDealResult(
    val contractId: Long,
    val recruitmentTitle: String,
    val status: AdvertisementContractStatus,
    val budgetAmount: Int?,
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(contract: CustomerContractDto): AdminCustomerDealResult = AdminCustomerDealResult(
            contractId = contract.contractId,
            recruitmentTitle = contract.recruitmentTitle,
            status = contract.status,
            budgetAmount = contract.budgetAmount,
            paymentAmount = contract.paymentAmount,
            registeredAt = contract.registeredAt,
        )
    }
}

data class AdminCustomerMemberResult(
    val userId: Long,
    val email: String?,
    val status: UserStatus,
    val organizationName: String?,
    val managerName: String?,
) {
    companion object {
        internal fun from(member: CustomerMemberDto): AdminCustomerMemberResult = AdminCustomerMemberResult(
            userId = member.userId,
            email = member.email,
            status = member.status,
            organizationName = member.organizationName,
            managerName = member.managerName,
        )
    }
}

data class AdminCustomerMemberCandidateResult(
    val member: AdminCustomerMemberResult,
    /** 후보로 본 근거. enum 정의 순서다. */
    val reasons: List<CustomerMemberMatchReason>,
) {
    companion object {
        internal fun from(candidate: CustomerMemberCandidateDto): AdminCustomerMemberCandidateResult =
            AdminCustomerMemberCandidateResult(
                member = AdminCustomerMemberResult.from(candidate.member),
                reasons = candidate.reasons.sorted(),
            )
    }
}

data class AdminCustomerColleagueResult(
    val id: Long,
    val name: String?,
    val title: String?,
) {
    companion object {
        internal fun from(customer: Customer): AdminCustomerColleagueResult = AdminCustomerColleagueResult(
            id = customer.requiredId(),
            name = customer.name,
            title = customer.title,
        )
    }
}

data class AdminCustomerFilterCountResult(
    val total: Int,
    val joined: Int,
    val notJoined: Int,
    val activeDeal: Int,
)

internal fun Customer.requiredId(): Long = checkNotNull(id) { "고객사 식별자가 없습니다." }
