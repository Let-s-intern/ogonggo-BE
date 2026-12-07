package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.core.saleslead.implement.dto.SalesLeadCompanyMemberDto
import java.time.LocalDateTime

/** 리드에 없는 비즈니스 회원 한 명. 비슷한 리드가 있으면 그 행 식별자를 함께 준다. */
data class AdminSalesLeadUnlinkedMemberResult(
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
    /** 같은 사람 규칙으로 맞는, 회원과 연결되지 않은 지우지 않은 행. 없으면 null이다. */
    val similarSalesLeadId: Long?,
) {
    companion object {
        internal fun from(member: SalesLeadCompanyMemberDto, similarSalesLeadId: Long?) = AdminSalesLeadUnlinkedMemberResult(
            userId = member.userId,
            email = member.email,
            organizationName = member.organizationName,
            managerName = member.managerName,
            managerTitle = member.managerTitle,
            managerPhone = member.managerPhone,
            notificationEmail = member.notificationEmail,
            homepageUrl = member.homepageUrl,
            businessNumber = member.businessNumber,
            joinedAt = member.joinedAt,
            similarSalesLeadId = similarSalesLeadId,
        )
    }
}

/** 회원을 리드로 옮긴 결과. */
data class AdminSalesLeadMemberImportResult(
    /** 새 리드를 만들고 연결한 회원 수. */
    val createdCount: Int,
    /** 비슷한 기존 행에 연결만 한 회원 수. */
    val linkedCount: Int,
    /** 이미 연결됐거나, 없거나 탈퇴했거나, 기업명이 없어 건너뛴 회원 수. */
    val skippedCount: Int,
)

data class AdminSalesLeadUnlinkedMemberPageResult(
    val items: List<AdminSalesLeadUnlinkedMemberResult>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)
