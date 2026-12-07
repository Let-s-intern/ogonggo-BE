package com.ogonggo.core.saleslead.implement.dto

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchTarget
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate
import java.time.LocalDateTime

/** 리드 등록과 전체 교체에 넣는 값이다. 구분과 단계는 따로 받는다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다. */
data class SalesLeadFieldsDto(
    val companyName: String,
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    val contact: String?,
    val email: String?,
    val phone: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val managerUserId: Long?,
    val memo: String?,
)

/** CSV 한 행에서 타임라인 메모로 옮길 값(날짜·내용)이다. */
data class SalesLeadImportNoteDto(
    val date: LocalDate,
    val content: String,
)

/** CSV 한 행으로 만드는 리드와, 있으면 그 행의 기록·예정 메모다. */
data class SalesLeadImportDto(
    val fields: SalesLeadFieldsDto,
    val kind: SalesLeadKind,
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

/** 광고 계약을 찾을 사람. 계약 담당자 이메일이 같거나 연결 회원이 신청한 계약이 그 사람의 계약이다. */
data class SalesLeadContractOwnerDto(
    val email: String?,
    val linkedUserId: Long?,
)

/** 목록 한 쪽. 리드마다 회원 연결 상태를 함께 준다. 쪽의 모든 리드가 맵에 있다. */
data class SalesLeadPageDto(
    val salesLeads: List<SalesLead>,
    val memberStatuses: Map<Long, SalesLeadMemberStatus>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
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
