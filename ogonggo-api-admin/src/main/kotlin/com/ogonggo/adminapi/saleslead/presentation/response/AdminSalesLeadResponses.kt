package com.ogonggo.adminapi.saleslead.presentation.response

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadActivityResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadStageCountResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadSummary
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesLeadSummaryResponse(
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    @Schema(description = "컨택 기록 중 가장 늦은 날. 기록이 없으면 null입니다.")
    val lastContactedDate: LocalDate?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadSummary): AdminSalesLeadSummaryResponse = AdminSalesLeadSummaryResponse(
            id = result.id,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            contactChannel = result.contactChannel,
            contact = result.contact,
            source = result.source,
            category = result.category,
            websiteUrl = result.websiteUrl,
            businessNumber = result.businessNumber,
            stage = result.stage,
            nextActionDate = result.nextActionDate,
            nextAction = result.nextAction,
            lastContactedDate = result.lastContactedDate,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

data class AdminSalesLeadDetailResponse(
    val id: Long,
    val companyName: String,
    @Schema(description = "담당자 이름. 회사만 있는 리드면 null입니다.")
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    @Schema(description = "연락처 또는 프로필 URL")
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    @Schema(description = "컨택 기록 중 가장 늦은 날. 기록이 없으면 null입니다.")
    val lastContactedDate: LocalDate?,
    val memo: String?,
    @Schema(description = "컨택 기록. 연락한 날이 늦은 순입니다.")
    val activities: List<AdminSalesLeadActivityResponse>,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadResult): AdminSalesLeadDetailResponse {
            val summary = result.summary
            return AdminSalesLeadDetailResponse(
                id = summary.id,
                companyName = summary.companyName,
                name = summary.name,
                title = summary.title,
                contactChannel = summary.contactChannel,
                contact = summary.contact,
                source = summary.source,
                category = summary.category,
                websiteUrl = summary.websiteUrl,
                businessNumber = summary.businessNumber,
                stage = summary.stage,
                nextActionDate = summary.nextActionDate,
                nextAction = summary.nextAction,
                lastContactedDate = summary.lastContactedDate,
                memo = result.memo,
                activities = result.activities.map(AdminSalesLeadActivityResponse::from),
                registeredAt = summary.registeredAt,
                updatedAt = summary.updatedAt,
            )
        }
    }
}

data class AdminSalesLeadActivityResponse(
    val id: Long,
    val contactedDate: LocalDate,
    val content: String,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(result: AdminSalesLeadActivityResult): AdminSalesLeadActivityResponse = AdminSalesLeadActivityResponse(
            id = result.id,
            contactedDate = result.contactedDate,
            content = result.content,
            registeredAt = result.registeredAt,
        )
    }
}

data class AdminSalesLeadStageCountResponse(
    @Schema(description = "삭제되지 않은 리드 전체 수")
    val total: Long,
    @Schema(description = "단계별 리드 수. 모든 단계를 정의 순서대로 담고, 리드가 없는 단계는 0입니다.")
    val counts: Map<SalesLeadStage, Long>,
) {
    companion object {
        internal fun from(result: AdminSalesLeadStageCountResult): AdminSalesLeadStageCountResponse =
            AdminSalesLeadStageCountResponse(total = result.total, counts = result.counts)
    }
}

data class AdminSalesLeadCsvImportResponse(
    @Schema(description = "새로 만든 리드 수")
    val createdCount: Int,
    @Schema(description = "같은 연락처의 리드가 이미 있거나 파일 앞 행과 연락처가 같아 건너뛴 행 수")
    val skippedCount: Int,
) {
    companion object {
        internal fun from(result: AdminSalesLeadCsvImportResult): AdminSalesLeadCsvImportResponse =
            AdminSalesLeadCsvImportResponse(createdCount = result.createdCount, skippedCount = result.skippedCount)
    }
}
