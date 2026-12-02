package com.ogonggo.core.saleslead.implement.dto

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchTarget
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDate

/** 리드 등록과 전체 교체에 넣는 값이다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다. */
data class SalesLeadFieldsDto(
    val companyName: String,
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    val contact: String?,
    val email: String? = null,
    val phone: String? = null,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    val memo: String?,
)

data class SalesLeadActivityAppendDto(
    val contactedDate: LocalDate,
    val content: String,
)

/** CSV 한 행으로 만드는 리드와, 있으면 그 행의 컨택 기록이다. */
data class SalesLeadImportDto(
    val fields: SalesLeadFieldsDto,
    val activity: SalesLeadActivityAppendDto?,
)

/**
 * 목록 한 쪽. 리드마다 마지막 컨택일(컨택 기록의 가장 늦은 날)과 회원 연결 상태를 함께 준다.
 * 기록이 없는 리드는 마지막 컨택일 맵에 없다. 회원 연결 상태는 쪽의 모든 리드가 맵에 있다.
 */
data class SalesLeadPageDto(
    val salesLeads: List<SalesLead>,
    val lastContactedDates: Map<Long, LocalDate>,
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
