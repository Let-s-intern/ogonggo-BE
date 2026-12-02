package com.ogonggo.adminapi.customer.presentation.response

import com.ogonggo.adminapi.customer.business.AdminCustomerColleagueResult
import com.ogonggo.adminapi.customer.business.AdminCustomerCompanySummary
import com.ogonggo.adminapi.customer.business.AdminCustomerCsvImportResult
import com.ogonggo.adminapi.customer.business.AdminCustomerDealResult
import com.ogonggo.adminapi.customer.business.AdminCustomerFilterCountResult
import com.ogonggo.adminapi.customer.business.AdminCustomerManagerResult
import com.ogonggo.adminapi.customer.business.AdminCustomerMemberCandidateResult
import com.ogonggo.adminapi.customer.business.AdminCustomerMemberResult
import com.ogonggo.adminapi.customer.business.AdminCustomerResult
import com.ogonggo.adminapi.customer.business.AdminCustomerSummary
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerMemberMatchReason
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.user.domain.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val JOINED_DESCRIPTION =
    "오공고 가입. 연결한 회원이 있거나, 법인 표기·공백을 뺀 회사명이 같은 기업 회원이 있으면 true입니다. 탈퇴 회원은 보지 않습니다."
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
    @Schema(description = "마지막 컨택일. 타임라인이 정해지기 전까지 늘 null입니다.")
    val lastContactedDate: LocalDate?,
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
            manager = result.manager?.let(AdminCustomerManagerResponse::from),
            joined = result.joined,
            latestActiveDeal = result.latestActiveDeal?.let(AdminCustomerDealResponse::from),
            activeDealCount = result.activeDealCount,
            totalPaymentAmount = result.totalPaymentAmount,
            lastContactedDate = result.lastContactedDate,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

data class AdminCustomerDetailResponse(
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminCustomerManagerResponse?,
    @Schema(description = JOINED_DESCRIPTION)
    val joined: Boolean,
    @Schema(description = TOTAL_PAYMENT_DESCRIPTION)
    val totalPaymentAmount: Long,
    @Schema(description = "마지막 컨택일. 타임라인이 정해지기 전까지 늘 null입니다.")
    val lastContactedDate: LocalDate?,
    @Schema(description = "고정 메모")
    val memo: String?,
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
                id = summary.id,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                email = summary.email,
                phone = summary.phone,
                source = summary.source,
                category = summary.category,
                manager = summary.manager?.let(AdminCustomerManagerResponse::from),
                joined = summary.joined,
                totalPaymentAmount = summary.totalPaymentAmount,
                lastContactedDate = summary.lastContactedDate,
                memo = result.memo,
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
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminCustomerDealResult): AdminCustomerDealResponse = AdminCustomerDealResponse(
            contractId = result.contractId,
            recruitmentTitle = result.recruitmentTitle,
            status = result.status,
            budgetAmount = result.budgetAmount,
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

data class AdminCustomerCompanySummaryResponse(
    @Schema(description = "회사를 가리키는 값. 법인 표기·공백을 뺀 소문자 회사명입니다. 그 결과가 비면 `#`과 담당자 식별자입니다. 목록 항목의 키로 쓸 수 있습니다.")
    val companyKey: String,
    @Schema(description = "대표 표기. 담당자들이 가장 많이 적은 회사명이고, 같으면 가장 먼저 등록된 표기입니다.")
    val companyName: String,
    @Schema(description = "이 회사의 담당자 수(삭제되지 않은 전체). 검색어·담당자 조건과 관계없이 셉니다.")
    val contactCount: Int,
    @Schema(description = "담당자 중 한 명이라도 오공고에 가입했으면 true입니다. 가입 기준은 담당자 목록의 joined와 같습니다.")
    val joined: Boolean,
    @Schema(description = "회사 담당자들의 진행 중 딜(신청·협의 중 계약) 수. 같은 계약은 한 번만 셉니다.")
    val activeDealCount: Int,
    @Schema(description = "회사 총 결제액(원). 담당자들의 승인(APPROVED) 계약 결제 금액을 계약 단위로 중복 없이 더합니다. 담당자별 금액을 더한 값이 아닙니다.")
    val totalPaymentAmount: Long,
    @Schema(description = "마지막 컨택일. 타임라인이 정해지기 전까지 늘 null입니다.")
    val lastContactedDate: LocalDate?,
    @Schema(description = "검색어·담당자 조건에 맞는 담당자. 등록 역순입니다. 조건이 없으면 회사의 모든 담당자입니다.")
    val contacts: List<AdminCustomerColleagueResponse>,
) {
    companion object {
        internal fun from(result: AdminCustomerCompanySummary): AdminCustomerCompanySummaryResponse = AdminCustomerCompanySummaryResponse(
            companyKey = result.companyKey,
            companyName = result.companyName,
            contactCount = result.contactCount,
            joined = result.joined,
            activeDealCount = result.activeDealCount,
            totalPaymentAmount = result.totalPaymentAmount,
            lastContactedDate = result.lastContactedDate,
            contacts = result.contacts.map(AdminCustomerColleagueResponse::from),
        )
    }
}

data class AdminCustomerCompanyFilterCountResponse(
    @Schema(description = "검색어·담당자 조건에 맞는 담당자가 있는 회사 수")
    val total: Int,
    @Schema(description = "그중 오공고 가입 회사")
    val joined: Int,
    @Schema(description = "그중 미가입 회사")
    val notJoined: Int,
    @Schema(description = "그중 진행 중 딜이 있는 회사")
    val activeDeal: Int,
) {
    companion object {
        internal fun from(result: AdminCustomerFilterCountResult): AdminCustomerCompanyFilterCountResponse =
            AdminCustomerCompanyFilterCountResponse(
                total = result.total,
                joined = result.joined,
                notJoined = result.notJoined,
                activeDeal = result.activeDeal,
            )
    }
}

data class AdminCustomerCsvImportResponse(
    @Schema(description = "새로 만든 고객사 수")
    val createdCount: Int,
    @Schema(description = "같은 회사명과 이메일의 고객사가 이미 있거나 파일 앞 행과 같아 건너뛴 행 수")
    val skippedCount: Int,
) {
    companion object {
        internal fun from(result: AdminCustomerCsvImportResult): AdminCustomerCsvImportResponse =
            AdminCustomerCsvImportResponse(createdCount = result.createdCount, skippedCount = result.skippedCount)
    }
}
