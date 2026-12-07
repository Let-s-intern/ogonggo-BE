package com.ogonggo.adminapi.saleslead.presentation.response

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadUnlinkedMemberResult
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime

data class AdminSalesLeadUnlinkedMemberResponse(
    @Schema(description = "기업 회원 식별자(users.id)")
    val userId: Long,
    @Schema(description = "로그인 이메일")
    val email: String?,
    @Schema(description = "기업명. 기업 정보가 없는 계정이면 null입니다.")
    val organizationName: String?,
    @Schema(description = "담당자 이름")
    val managerName: String?,
    @Schema(description = "담당자 직책")
    val managerTitle: String?,
    @Schema(description = "담당자 연락처")
    val managerPhone: String?,
    @Schema(description = "정보 수신용 이메일. 리드로 옮기면 이 값이 있으면 이메일 칸에, 없으면 로그인 이메일이 들어갑니다.")
    val notificationEmail: String?,
    val homepageUrl: String?,
    val businessNumber: String?,
    @Schema(description = "가입 일시")
    val joinedAt: LocalDateTime,
    @Schema(description = "비슷한 리드. 회원과 연결되지 않은 행 중 이메일이 같거나 회사명·이름이 같은 가장 먼저 등록된 행입니다. 없으면 null입니다.")
    val similarSalesLeadId: Long?,
) {
    companion object {
        internal fun from(result: AdminSalesLeadUnlinkedMemberResult) = AdminSalesLeadUnlinkedMemberResponse(
            userId = result.userId,
            email = result.email,
            organizationName = result.organizationName,
            managerName = result.managerName,
            managerTitle = result.managerTitle,
            managerPhone = result.managerPhone,
            notificationEmail = result.notificationEmail,
            homepageUrl = result.homepageUrl,
            businessNumber = result.businessNumber,
            joinedAt = result.joinedAt,
            similarSalesLeadId = result.similarSalesLeadId,
        )
    }
}

data class AdminSalesLeadMemberImportResponse(
    @Schema(description = "새 리드를 만들고 연결한 회원 수")
    val createdCount: Int,
    @Schema(description = "비슷한 기존 리드·고객사 행에 연결만 한 회원 수")
    val linkedCount: Int,
    @Schema(description = "이미 연결됐거나, 없거나 탈퇴했거나, 기업명이 없어 건너뛴 회원 수")
    val skippedCount: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadMemberImportResult) = AdminSalesLeadMemberImportResponse(
            createdCount = result.createdCount,
            linkedCount = result.linkedCount,
            skippedCount = result.skippedCount,
        )
    }
}
