package com.ogonggo.core.saleslead.implement.dto

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchTarget
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 리드 등록과 전체 교체에 넣는 값이다. 구분과 단계는 따로 받는다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다.
 * 추가 연락수단은 [SalesLeadContactDto] 목록으로 따로 받는다.
 */
data class SalesLeadFieldsDto(
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    /** 출처 옵션(sales_option.id). */
    val sourceOptionId: Long?,
    /** 카테고리 옵션(sales_option.id). */
    val categoryOptionId: Long?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val managerUserId: Long?,
    val memo: String?,
)

/** 추가 연락수단 한 줄. [channelOptionId]는 추가 연락수단 옵션(sales_option.id, CONTACT_CHANNEL)이다. 순서는 목록의 순서다. */
data class SalesLeadContactDto(
    val channelOptionId: Long,
    val value: String,
)

/** CSV 한 행에서 타임라인 메모로 옮길 값(날짜·내용)이다. */
data class SalesLeadImportNoteDto(
    val date: LocalDate,
    val content: String,
)

/**
 * CSV 한 행으로 만드는 리드와, 있으면 그 행의 추가 연락수단 한 줄과 기록·예정 메모다.
 * [rowNumber]는 헤더를 1행으로 센 파일의 행 번호다. 건너뛴 행을 알려 줄 때 쓴다.
 */
data class SalesLeadImportDto(
    val rowNumber: Int,
    val fields: SalesLeadFieldsDto,
    val contact: SalesLeadContactDto?,
    /** 구분. 파일에서 비었으면 null이고 새로 만들 때 리드다. */
    val kind: SalesLeadKind?,
    /** 단계 옵션(sales_option.id). null이면 고정 첫 단계(시작 전)다. */
    val stageOptionId: Long?,
    val record: SalesLeadImportNoteDto?,
    val scheduled: SalesLeadImportNoteDto?,
)

/** 리드 담당자의 광고 계약(딜)이다. 계약은 지우지 않는다. */
data class SalesLeadContractDto(
    val contractId: Long,
    val userId: Long?,
    val email: String?,
    val status: AdvertisementContractStatus,
    /** 계약이 생긴 경로(광고 신청 폼·비즈니스 공고 등). */
    val source: AdvertisementContractSource,
    val recruitmentTitle: String,
    /** 신청 때 적은 예정 예산. 없을 수 있다. */
    val budgetAmount: Int?,
    /** 협의로 정한 실제 결제 금액. 없을 수 있다. */
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
)

/**
 * 광고 계약을 찾을 사람. 계약 담당자 이메일이 같거나 연결 회원이 신청한 계약이 그 사람의 계약이다.
 * [email]은 행의 이메일 칸([SalesLead.email]) 값이다. 연락처 칸은 넘기지 않는다.
 */
data class SalesLeadContractOwnerDto(
    val email: String?,
    val linkedUserId: Long?,
)

/**
 * 리드·고객사 한 행과 조회할 때 센 값이다. 구분과 상관없이 같은 규칙으로 센다.
 *
 * - 가입 여부: 연결 회원이 탈퇴하지 않았거나, 정규화한 회사명이 같은 기업 회원(탈퇴 제외)이 있으면 가입이다.
 *   회원 연결 상태([SalesLeadMemberStatus])와는 뜻이 다르다.
 * - 계약: 이메일 칸이 같거나 연결 회원이 신청한 광고 계약 전부. 계약과 진행 중 딜은 등록 역순이다.
 * - 누적 거래액: 승인한 계약의 결제 금액 합.
 */
data class SalesLeadOverviewDto(
    val salesLead: SalesLead,
    val joined: Boolean,
    val linkedMember: SalesLeadMemberDto?,
    val contracts: List<SalesLeadContractDto>,
    val activeDeals: List<SalesLeadContractDto>,
    val totalPaymentAmount: Long,
)

/** 목록 한 쪽. 행마다 센 값과 회원 연결 상태를 함께 준다. 쪽의 모든 행이 맵에 있다. */
data class SalesLeadPageDto(
    val items: List<SalesLeadOverviewDto>,
    val memberStatuses: Map<Long, SalesLeadMemberStatus>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

/**
 * 목록 필터 칩 숫자다. 구분·단계·검색어·담당자 조건을 걸고, 칩 자체의 조건(회원 연결 상태·가입 여부·진행 중 딜)은 빼고 센다.
 * 후보와 회사 후보는 회원 연결 상태가 그 값인 행 수다.
 */
data class SalesLeadFilterCountDto(
    val total: Int,
    val joined: Int,
    val notJoined: Int,
    val activeDeal: Int,
    val candidate: Int,
    val companyCandidate: Int,
)

/** 리드와 견주거나 연결한 오공고 기업 회원이다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
data class SalesLeadMemberDto(
    val userId: Long,
    val email: String?,
    val status: UserStatus,
    val organizationName: String?,
    val managerName: String?,
    val notificationEmail: String?,
    val businessNumber: String?,
) {
    fun toMatchTarget(): SalesLeadMemberMatchTarget = SalesLeadMemberMatchTarget(
        userId = userId,
        email = email,
        notificationEmail = notificationEmail,
        organizationName = organizationName,
        managerName = managerName,
        businessNumber = businessNumber,
    )
}

/**
 * 리드에 넣을 수 있는 비즈니스 회원 한 명이다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다(2026-12-07, LC-3707).
 */
data class SalesLeadCompanyMemberDto(
    val userId: Long,
    val email: String?,
    val organizationName: String?,
    val managerName: String?,
    val managerTitle: String?,
    val managerPhone: String?,
    val notificationEmail: String?,
    val homepageUrl: String?,
    val businessNumber: String?,
    val joinedAt: LocalDateTime,
)

data class SalesLeadCompanyMemberPageDto(
    val items: List<SalesLeadCompanyMemberDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

data class SalesLeadMemberCandidateDto(
    val member: SalesLeadMemberDto,
    val reasons: Set<SalesLeadMemberMatchReason>,
)

/**
 * 리드 상세의 회원 연결. 연결이 있으면 후보는 비운다.
 * 사람 후보는 이메일·이름과 회사·이메일 도메인 중 하나가 맞는 회원, 회사 후보는 사업자등록번호만 맞는 회원이다.
 */
data class SalesLeadMemberMatchDto(
    val status: SalesLeadMemberStatus,
    val linkedMember: SalesLeadMemberDto?,
    val candidates: List<SalesLeadMemberCandidateDto>,
    val companyCandidates: List<SalesLeadMemberCandidateDto>,
)
