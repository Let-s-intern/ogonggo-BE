package com.ogonggo.adminapi.saleslead.presentation.response

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadBulkDeleteResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadColleagueResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadContactResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadContractResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCustomFieldsResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadFilterCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadManagerResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberCandidateResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadStageCount
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadStageCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadSummary
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionRefResponse
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesScheduledNoteResponse
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.user.domain.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val ADDITIONAL_CONTACTS_DESCRIPTION =
    "추가 연락수단(링크드인·카카오톡 등). 저장한 순서대로입니다. 이메일·전화는 email·phone에 있습니다. 없으면 빈 배열입니다."
private const val CATEGORY_DESCRIPTION = "카테고리 옵션(세일즈 옵션의 CATEGORY). 고르지 않았으면 null입니다."
private const val KIND_DESCRIPTION = "구분. LEAD 리드, CUSTOMER 고객사. 바꾸려면 PATCH /sales-leads/{salesLeadId}/kind"
private const val STAGE_DESCRIPTION = "단계 옵션(세일즈 옵션의 STAGE). 바꾸려면 PATCH /sales-leads/{salesLeadId}/stage"
private const val SOURCE_DESCRIPTION = "첫 연락 수단 옵션(세일즈 옵션의 SOURCE). 고르지 않았으면 null입니다."
private const val MEMBER_STATUS_DESCRIPTION =
    "오공고 회원 연결 상태(사람 기준). 연결이 있으면 LINKED, 없으면 사람 후보(CANDIDATE), 회사 후보(COMPANY_CANDIDATE) 순으로 봅니다. 자동으로 연결하지 않습니다."
private const val JOINED_DESCRIPTION =
    "오공고 가입(회사 기준). 연결한 회원이 있거나, 법인 표기·공백을 뺀 회사명이 같은 기업 회원이 있으면 true입니다. 탈퇴 회원은 보지 않습니다."
private const val TOTAL_PAYMENT_DESCRIPTION =
    "누적 거래액(원). 이 사람의 유료 광고 신청(APPLICATION_FORM) 중 승인 계약(APPROVED·IN_PROGRESS·COMPLETED) 결제 금액 합입니다. 이 행에 연결한 회원이 신청한 계약을 이 사람의 계약으로 보고, 연결이 없으면 0입니다."
private const val LAST_CONTACTED_DESCRIPTION = "마지막 컨택일. 구분(기록·예정·상태변경)을 가리지 않고 타임라인 메모 중 가장 늦은 날짜입니다. 메모가 없으면 null입니다."
private const val NEXT_SCHEDULED_DESCRIPTION = "다음 예정. 오늘 이후(당일 포함) 가장 이른 예정 메모입니다. 없으면 null입니다."
private const val CUSTOM_FIELDS_DESCRIPTION =
    "세일즈 보드 목록 표의 사용자 속성 값. 키는 속성 id(GET /sales-board/table), 값은 그 속성 타입의 값입니다. " +
        "없으면 빈 객체입니다. 속성을 지우거나 타입을 바꿔도 남은 값은 그대로 오므로 정의에 없거나 타입이 맞지 않는 값은 빈 값으로 봅니다."

data class AdminSalesLeadSummaryResponse(
    val id: Long,
    @Schema(description = KIND_DESCRIPTION)
    val kind: SalesLeadKind,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 행이면 null입니다.")
    val name: String?,
    val title: String?,
    @Schema(description = ADDITIONAL_CONTACTS_DESCRIPTION)
    val additionalContacts: List<AdminSalesLeadContactResponse>,
    val email: String?,
    val phone: String?,
    @Schema(description = SOURCE_DESCRIPTION)
    val source: AdminSalesOptionRefResponse?,
    @Schema(description = CATEGORY_DESCRIPTION)
    val category: AdminSalesOptionRefResponse?,
    val websiteUrl: String?,
    val businessNumber: String?,
    @Schema(description = STAGE_DESCRIPTION)
    val stage: AdminSalesOptionRefResponse,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminSalesLeadManagerResponse?,
    @Schema(description = MEMBER_STATUS_DESCRIPTION)
    val memberStatus: SalesLeadMemberStatus,
    @Schema(description = JOINED_DESCRIPTION)
    val joined: Boolean,
    @Schema(description = "진행 중 딜(신청·협의 중 유료 광고 신청) 중 가장 최근 것. 없으면 null입니다.")
    val latestActiveDeal: AdminSalesLeadContractResponse?,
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
        internal fun from(result: AdminSalesLeadSummary): AdminSalesLeadSummaryResponse = AdminSalesLeadSummaryResponse(
            id = result.id,
            kind = result.kind,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            additionalContacts = result.additionalContacts.map(AdminSalesLeadContactResponse::from),
            email = result.email,
            phone = result.phone,
            source = result.source?.let(AdminSalesOptionRefResponse::from),
            category = result.category?.let(AdminSalesOptionRefResponse::from),
            websiteUrl = result.websiteUrl,
            businessNumber = result.businessNumber,
            stage = AdminSalesOptionRefResponse.from(result.stage),
            manager = result.manager?.let(AdminSalesLeadManagerResponse::from),
            memberStatus = result.memberStatus,
            joined = result.joined,
            latestActiveDeal = result.latestActiveDeal?.let(AdminSalesLeadContractResponse::from),
            activeDealCount = result.activeDealCount,
            totalPaymentAmount = result.totalPaymentAmount,
            lastContactedDate = result.lastContactedDate,
            nextScheduledNote = result.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

/** 세일즈 상세 모달. 리드·고객사가 같은 모양이고 목록 항목의 칸을 모두 담는다. */
data class AdminSalesLeadDetailResponse(
    val id: Long,
    @Schema(description = KIND_DESCRIPTION)
    val kind: SalesLeadKind,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 행이면 null입니다.")
    val name: String?,
    val title: String?,
    @Schema(description = ADDITIONAL_CONTACTS_DESCRIPTION)
    val additionalContacts: List<AdminSalesLeadContactResponse>,
    val email: String?,
    val phone: String?,
    @Schema(description = SOURCE_DESCRIPTION)
    val source: AdminSalesOptionRefResponse?,
    @Schema(description = CATEGORY_DESCRIPTION)
    val category: AdminSalesOptionRefResponse?,
    val websiteUrl: String?,
    val businessNumber: String?,
    @Schema(description = STAGE_DESCRIPTION)
    val stage: AdminSalesOptionRefResponse,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminSalesLeadManagerResponse?,
    @Schema(description = MEMBER_STATUS_DESCRIPTION)
    val memberStatus: SalesLeadMemberStatus,
    @Schema(description = JOINED_DESCRIPTION)
    val joined: Boolean,
    @Schema(description = "진행 중 딜(신청·협의 중 유료 광고 신청) 중 가장 최근 것. 없으면 null입니다.")
    val latestActiveDeal: AdminSalesLeadContractResponse?,
    @Schema(description = "진행 중 딜 수")
    val activeDealCount: Int,
    @Schema(description = TOTAL_PAYMENT_DESCRIPTION)
    val totalPaymentAmount: Long,
    @Schema(description = LAST_CONTACTED_DESCRIPTION)
    val lastContactedDate: LocalDate?,
    @Schema(description = NEXT_SCHEDULED_DESCRIPTION)
    val nextScheduledNote: AdminSalesScheduledNoteResponse?,
    @Schema(description = "고정 메모")
    val memo: String?,
    @Schema(description = CUSTOM_FIELDS_DESCRIPTION)
    val customFields: Map<String, Any>,
    @Schema(description = "타임라인 메모. 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터입니다.")
    val timelineNotes: List<AdminSalesTimelineNoteResponse>,
    @Schema(description = "이 사람의 광고 계약 전부(상태·경로 무관). 이 행에 연결한 회원이 신청한 계약이고, 연결이 없으면 빈 배열입니다. 등록 역순입니다.")
    val advertisementContracts: List<AdminSalesLeadContractResponse>,
    @Schema(description = "진행 중 딜(신청·협의 중 유료 광고 신청). 비즈니스 공고 등록 계약은 넣지 않습니다. 등록 역순입니다.")
    val activeDeals: List<AdminSalesLeadContractResponse>,
    @Schema(description = "법인 표기·공백을 뺀 회사명이 같은 다른 리드·고객사 담당자. 등록 역순입니다.")
    val sameCompanyPeople: List<AdminSalesLeadColleagueResponse>,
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
                kind = summary.kind,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                additionalContacts = summary.additionalContacts.map(AdminSalesLeadContactResponse::from),
                email = summary.email,
                phone = summary.phone,
                source = summary.source?.let(AdminSalesOptionRefResponse::from),
                category = summary.category?.let(AdminSalesOptionRefResponse::from),
                websiteUrl = summary.websiteUrl,
                businessNumber = summary.businessNumber,
                stage = AdminSalesOptionRefResponse.from(summary.stage),
                manager = summary.manager?.let(AdminSalesLeadManagerResponse::from),
                memberStatus = summary.memberStatus,
                joined = summary.joined,
                latestActiveDeal = summary.latestActiveDeal?.let(AdminSalesLeadContractResponse::from),
                activeDealCount = summary.activeDealCount,
                totalPaymentAmount = summary.totalPaymentAmount,
                lastContactedDate = summary.lastContactedDate,
                nextScheduledNote = summary.nextScheduledNote?.let(AdminSalesScheduledNoteResponse::from),
                memo = result.memo,
                customFields = result.customFields,
                timelineNotes = result.timelineNotes.map(AdminSalesTimelineNoteResponse::from),
                advertisementContracts = result.advertisementContracts.map(AdminSalesLeadContractResponse::from),
                activeDeals = result.activeDeals.map(AdminSalesLeadContractResponse::from),
                sameCompanyPeople = result.sameCompanyPeople.map(AdminSalesLeadColleagueResponse::from),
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
    @Schema(description = "광고 계약 식별자")
    val contractId: Long,
    @Schema(description = "계약 이름. 화면이 공고명 대신 보입니다.")
    val contractName: String,
    @Schema(description = "공고명. 어드민 계약은 null일 수 있습니다.")
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
    @Schema(description = "계약이 생긴 경로. APPLICATION_FORM 광고 신청(유료), COMPANY_POSTING 비즈니스 공고 등록입니다.")
    val source: AdvertisementContractSource,
    @Schema(description = "신청 때 적은 예정 예산(원). 없을 수 있습니다.")
    val budgetAmount: Int?,
    @Schema(description = "협의로 정한 실제 결제 금액(원). 없을 수 있습니다.")
    val paymentAmount: Int?,
    @Schema(description = "상품 광고 기간 중 가장 이른 시작일. 기간이 정해진 상품이 없으면 null입니다.")
    val startDate: LocalDate?,
    @Schema(description = "상품 광고 기간 중 가장 늦은 종료일. 기간이 정해진 상품이 없으면 null입니다.")
    val endDate: LocalDate?,
    @Schema(description = "광고 항목(계약 상품) 수")
    val productCount: Int,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadContractResult): AdminSalesLeadContractResponse = AdminSalesLeadContractResponse(
            contractId = result.contractId,
            contractName = result.contractName,
            recruitmentTitle = result.recruitmentTitle,
            status = result.status,
            source = result.source,
            budgetAmount = result.budgetAmount,
            paymentAmount = result.paymentAmount,
            startDate = result.startDate,
            endDate = result.endDate,
            productCount = result.productCount,
            registeredAt = result.registeredAt,
        )
    }
}

data class AdminSalesLeadColleagueResponse(
    val id: Long,
    @Schema(description = "구분. LEAD 리드, CUSTOMER 고객사")
    val kind: SalesLeadKind,
    val name: String?,
    val title: String?,
) {
    companion object {
        internal fun from(result: AdminSalesLeadColleagueResult): AdminSalesLeadColleagueResponse =
            AdminSalesLeadColleagueResponse(id = result.id, kind = result.kind, name = result.name, title = result.title)
    }
}

data class AdminSalesLeadFilterCountResponse(
    @Schema(description = "구분·단계·검색어·담당자 조건에 맞는 행 수")
    val total: Int,
    @Schema(description = "그중 오공고 가입(회사 기준)")
    val joined: Int,
    @Schema(description = "그중 미가입")
    val notJoined: Int,
    @Schema(description = "그중 진행 중 딜이 있는 행")
    val activeDeal: Int,
    @Schema(description = "그중 회원을 연결하지 않았고 사람 후보가 있는 행")
    val candidate: Int,
    @Schema(description = "그중 회원을 연결하지 않았고 사람 후보 없이 회사 후보만 있는 행")
    val companyCandidate: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadFilterCountResult): AdminSalesLeadFilterCountResponse = AdminSalesLeadFilterCountResponse(
            total = result.total,
            joined = result.joined,
            notJoined = result.notJoined,
            activeDeal = result.activeDeal,
            candidate = result.candidate,
            companyCandidate = result.companyCandidate,
        )
    }
}

data class AdminSalesLeadStageCountResponse(
    @Schema(description = "조건에 맞는 행 전체 수(단계 조건 제외)")
    val total: Long,
    @Schema(description = "단계별 수. 지우지 않은 단계 옵션 전부를 옵션 순서대로 담고, 행이 없는 단계는 0입니다.")
    val counts: List<AdminSalesLeadStageCountItemResponse>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadStageCountResult): AdminSalesLeadStageCountResponse =
            AdminSalesLeadStageCountResponse(total = result.total, counts = result.counts.map(AdminSalesLeadStageCountItemResponse::from))
    }
}

data class AdminSalesLeadStageCountItemResponse(
    @Schema(description = "단계 옵션 식별자(sales_option.id)")
    val stageOptionId: Long,
    @Schema(description = "단계 옵션 이름")
    val name: String,
    val count: Long,
) {
    companion object {
        internal fun from(result: AdminSalesLeadStageCount): AdminSalesLeadStageCountItemResponse =
            AdminSalesLeadStageCountItemResponse(stageOptionId = result.stageOptionId, name = result.name, count = result.count)
    }
}

data class AdminSalesLeadCustomFieldsResponse(
    val salesLeadId: Long,
    @Schema(description = CUSTOM_FIELDS_DESCRIPTION)
    val customFields: Map<String, Any>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadCustomFieldsResult) =
            AdminSalesLeadCustomFieldsResponse(salesLeadId = result.salesLeadId, customFields = result.customFields)
    }
}

data class AdminSalesLeadBulkDeleteResponse(
    @Schema(description = "지운 행 수")
    val deletedCount: Int,
    @Schema(description = "없거나 이미 지운 식별자 수. 같은 식별자가 여러 번 와도 한 번만 셉니다.")
    val skippedCount: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadBulkDeleteResult) =
            AdminSalesLeadBulkDeleteResponse(deletedCount = result.deletedCount, skippedCount = result.skippedCount)
    }
}

data class AdminSalesLeadCsvImportResponse(
    @Schema(description = "새로 만든 행 수")
    val createdCount: Int,
    @Schema(description = "같은 사람인 기존 행에 파일 값을 덮어쓴 행 수. duplicatePolicy가 OVERWRITE일 때만 0보다 큽니다.")
    val overwrittenCount: Int,
    @Schema(description = "건너뛴 파일 행 수. 파일 앞 행과 같은 사람인 행과, SKIP 정책에서 같은 사람인 기존 행이 있는 행입니다.")
    val skippedCount: Int,
    @Schema(description = "건너뛴 행 번호(헤더를 1행으로 센 파일 행 번호). 파일 순서입니다.")
    val skippedRowNumbers: List<Int>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadCsvImportResult): AdminSalesLeadCsvImportResponse =
            AdminSalesLeadCsvImportResponse(
                createdCount = result.createdCount,
                overwrittenCount = result.overwrittenCount,
                skippedCount = result.skippedCount,
                skippedRowNumbers = result.skippedRowNumbers,
            )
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

/** 추가 연락수단 한 줄. */
data class AdminSalesLeadContactResponse(
    @Schema(description = "추가 연락수단 옵션(세일즈 옵션의 CONTACT_CHANNEL)")
    val channel: AdminSalesOptionRefResponse,
    val value: String,
) {
    companion object {
        internal fun from(result: AdminSalesLeadContactResult): AdminSalesLeadContactResponse =
            AdminSalesLeadContactResponse(channel = AdminSalesOptionRefResponse.from(result.channel), value = result.value)
    }
}
