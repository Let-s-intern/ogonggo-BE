package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberCandidateDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadMemberDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadOverviewDto
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate
import java.time.LocalDateTime

/** 추가 연락수단 한 줄. 종류는 옵션의 지금 이름이다. */
data class AdminSalesLeadContactResult(
    val channel: AdminSalesOptionRefResult,
    val value: String,
)

data class AdminSalesLeadPageResult(
    val items: List<AdminSalesLeadSummary>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

/** 목록 항목. 메모·타임라인·계약 목록·회원 후보·같은 회사 담당자는 상세에만 싣는다. */
data class AdminSalesLeadSummary(
    val id: Long,
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val title: String?,
    /** 추가 연락수단. 순서대로다. */
    val additionalContacts: List<AdminSalesLeadContactResult>,
    val email: String?,
    val phone: String?,
    /** 출처 옵션. 고르지 않았으면 null이다. */
    val source: AdminSalesOptionRefResult?,
    /** 카테고리 옵션. 고르지 않았으면 null이다. */
    val category: AdminSalesOptionRefResult?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: AdminSalesOptionRefResult,
    val manager: AdminSalesLeadManagerResult?,
    /** 오공고 회원 연결 상태. 사람 기준이다. */
    val memberStatus: SalesLeadMemberStatus,
    /** 연결 회원이 있거나 회사명이 같은 기업 회원이 있으면 true. 회사 기준이다. */
    val joined: Boolean,
    /** 진행 중 딜(유료 광고 신청의 신청·협의 중 계약) 중 가장 최근 계약. 없으면 null이다. */
    val latestActiveDeal: AdminSalesLeadContractResult?,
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
            overview: SalesLeadOverviewDto,
            optionNames: AdminSalesOptionNames,
            contacts: List<SalesLeadContact>,
            managerNames: Map<Long, String?>,
            memberStatus: SalesLeadMemberStatus,
            lastContactedDate: LocalDate?,
            nextScheduledNote: AdminSalesScheduledNoteResult?,
            productsByContract: Map<Long, List<AdvertisementContractProductDto>>,
        ): AdminSalesLeadSummary {
            val salesLead = overview.salesLead
            return AdminSalesLeadSummary(
                id = salesLead.requiredId(),
                kind = salesLead.kind,
                companyName = salesLead.companyName,
                name = salesLead.name,
                title = salesLead.title,
                additionalContacts = contacts.map {
                    AdminSalesLeadContactResult(optionNames.ref(SalesOptionKind.CONTACT_CHANNEL, it.channelOptionId), it.value)
                },
                email = salesLead.email,
                phone = salesLead.phone,
                source = optionNames.refOrNull(SalesOptionKind.SOURCE, salesLead.sourceOptionId),
                category = optionNames.refOrNull(SalesOptionKind.CATEGORY, salesLead.categoryOptionId),
                websiteUrl = salesLead.websiteUrl,
                businessNumber = salesLead.businessNumber,
                stage = optionNames.ref(SalesOptionKind.STAGE, salesLead.stageOptionId),
                manager = salesLead.managerUserId?.let { AdminSalesLeadManagerResult(it, managerNames[it]) },
                memberStatus = memberStatus,
                joined = overview.joined,
                latestActiveDeal = overview.activeDeals.firstOrNull()?.let { AdminSalesLeadContractResult.from(it, productsByContract) },
                activeDealCount = overview.activeDeals.size,
                totalPaymentAmount = overview.totalPaymentAmount,
                lastContactedDate = lastContactedDate,
                nextScheduledNote = nextScheduledNote,
                registeredAt = salesLead.createdAt,
                updatedAt = salesLead.updatedAt,
            )
        }
    }
}

/** 담당 관리자. 프로필이 없으면 이름이 null이다. */
data class AdminSalesLeadManagerResult(
    val userId: Long,
    val name: String?,
)

/** 리드·고객사 상세(세일즈 상세 모달). 구분과 상관없이 같은 모양이다. */
data class AdminSalesLeadResult(
    val summary: AdminSalesLeadSummary,
    val memo: String?,
    /** 세일즈 보드 목록 표의 사용자 속성 값. 키는 속성 id이고 없으면 빈 객체다. */
    val customFields: Map<String, Any>,
    /** 날짜가 늦은 순이다. */
    val timelineNotes: List<AdminSalesTimelineNoteResult>,
    /** 이 사람의 광고 계약 전부(상태 무관). 등록 역순이다. */
    val advertisementContracts: List<AdminSalesLeadContractResult>,
    /** 진행 중 딜. 유료 광고 신청만이고 등록 역순이다. */
    val activeDeals: List<AdminSalesLeadContractResult>,
    /** 회사가 같은 다른 행(구분 무관). 등록 역순이다. */
    val sameCompanyPeople: List<AdminSalesLeadColleagueResult>,
    /** 연결한 오공고 기업 회원. 없으면 null이다. */
    val linkedMember: AdminSalesLeadMemberResult?,
    /** 사람 후보. 연결이 있으면 비어 있다. */
    val memberCandidates: List<AdminSalesLeadMemberCandidateResult>,
    /** 사업자등록번호만 같은 회사 후보. 연결이 있으면 비어 있다. */
    val companyCandidates: List<AdminSalesLeadMemberCandidateResult>,
)

/** 리드·고객사의 광고 계약 하나. 기간과 상품 수는 세일즈 보드 카드 계약과 같은 뜻이다. */
data class AdminSalesLeadContractResult(
    val contractId: Long,
    /** 계약 이름. 화면이 공고명 대신 보인다(2026-12-14, LC-3740). */
    val contractName: String,
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
    /** 계약이 생긴 경로. 광고 신청(유료)과 비즈니스 공고 등록을 가른다. */
    val source: AdvertisementContractSource,
    val budgetAmount: Int?,
    val paymentAmount: Int?,
    /** 상품 게시 기간 중 가장 이른 시작일. 기간이 정해진 상품이 없으면 null이다. */
    val startDate: LocalDate?,
    /** 상품 게시 기간 중 가장 늦은 종료일. 기간이 정해진 상품이 없으면 null이다. */
    val endDate: LocalDate?,
    /** 계약 상품 수. 계약에서 뺀 상품은 세지 않는다. */
    val productCount: Int,
    val registeredAt: LocalDateTime,
) {
    companion object {
        /** [productsByContract]에 이 계약이 없으면 상품이 없는 계약이다. */
        internal fun from(
            contract: SalesLeadContractDto,
            productsByContract: Map<Long, List<AdvertisementContractProductDto>>,
        ): AdminSalesLeadContractResult {
            val products = productsByContract[contract.contractId].orEmpty()
            return AdminSalesLeadContractResult(
                contractId = contract.contractId,
                contractName = contract.contractName,
                recruitmentTitle = contract.recruitmentTitle,
                status = contract.status,
                source = contract.source,
                budgetAmount = contract.budgetAmount,
                paymentAmount = contract.paymentAmount,
                startDate = products.mapNotNull { it.startDate }.minOrNull(),
                endDate = products.mapNotNull { it.endDate }.maxOrNull(),
                productCount = products.size,
                registeredAt = contract.registeredAt,
            )
        }
    }
}

/** 같은 회사의 다른 담당자. 구분을 함께 준다. */
data class AdminSalesLeadColleagueResult(
    val id: Long,
    val kind: SalesLeadKind,
    val name: String?,
    val title: String?,
) {
    companion object {
        internal fun from(salesLead: SalesLead): AdminSalesLeadColleagueResult = AdminSalesLeadColleagueResult(
            id = salesLead.requiredId(),
            kind = salesLead.kind,
            name = salesLead.name,
            title = salesLead.title,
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

/** 목록 필터 칩 숫자. 칩 자체의 조건(회원 연결 상태·가입 여부·진행 중 딜)은 빼고 센다. */
data class AdminSalesLeadFilterCountResult(
    val total: Int,
    val joined: Int,
    val notJoined: Int,
    val activeDeal: Int,
    val candidate: Int,
    val companyCandidate: Int,
)

data class AdminSalesLeadStageCountResult(
    val total: Long,
    /** 지우지 않은 단계 옵션 전부를 옵션 순서대로 담고, 행이 없는 단계는 0이다. */
    val counts: List<AdminSalesLeadStageCount>,
)

data class AdminSalesLeadStageCount(
    val stageOptionId: Long,
    val name: String,
    val count: Long,
)

/** 사용자 속성 값을 합친 뒤의 값 전부. */
data class AdminSalesLeadCustomFieldsResult(
    val salesLeadId: Long,
    val customFields: Map<String, Any>,
)

/** 여러 건 삭제 결과. */
data class AdminSalesLeadBulkDeleteResult(
    val deletedCount: Int,
    /** 없거나 이미 지운 식별자 수. */
    val skippedCount: Int,
)

data class AdminSalesLeadCsvImportResult(
    val createdCount: Int,
    /** 같은 사람인 기존 행에 덮어쓴 파일 행 수. */
    val overwrittenCount: Int,
    /** 건너뛴 파일 행 수. 파일 앞 행과 같은 사람이거나, 기존 유지 정책에서 같은 사람인 행이 이미 있는 행이다. */
    val skippedCount: Int,
    /** 건너뛴 행의 번호(헤더를 1행으로 센 파일 행 번호). 파일 순서다. */
    val skippedRowNumbers: List<Int>,
)

internal fun SalesLead.requiredId(): Long = checkNotNull(id) { "리드 식별자가 없습니다." }
