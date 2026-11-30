package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadActivity
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesLeadPageResult(
    val items: List<AdminSalesLeadSummary>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    companion object {
        internal fun from(result: SalesLeadPageDto): AdminSalesLeadPageResult = AdminSalesLeadPageResult(
            items = result.salesLeads.map { AdminSalesLeadSummary.from(it, result.lastContactedDates[it.requiredId()]) },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }
}

/** 목록 항목. 메모와 컨택 기록은 상세에만 싣는다. */
data class AdminSalesLeadSummary(
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    /** 삭제되지 않은 컨택 기록 중 가장 늦은 날. 기록이 없으면 null이다. */
    val lastContactedDate: LocalDate?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        internal fun from(salesLead: SalesLead, lastContactedDate: LocalDate?): AdminSalesLeadSummary = AdminSalesLeadSummary(
            id = salesLead.requiredId(),
            companyName = salesLead.companyName,
            name = salesLead.name,
            title = salesLead.title,
            contactChannel = salesLead.contactChannel,
            contact = salesLead.contact,
            source = salesLead.source,
            category = salesLead.category,
            websiteUrl = salesLead.websiteUrl,
            businessNumber = salesLead.businessNumber,
            stage = salesLead.stage,
            nextActionDate = salesLead.nextActionDate,
            nextAction = salesLead.nextAction,
            lastContactedDate = lastContactedDate,
            registeredAt = salesLead.createdAt,
            updatedAt = salesLead.updatedAt,
        )
    }
}

data class AdminSalesLeadResult(
    val summary: AdminSalesLeadSummary,
    val memo: String?,
    /** 연락한 날이 늦은 순이다. */
    val activities: List<AdminSalesLeadActivityResult>,
) {
    companion object {
        internal fun from(salesLead: SalesLead, activities: List<SalesLeadActivity>): AdminSalesLeadResult = AdminSalesLeadResult(
            summary = AdminSalesLeadSummary.from(salesLead, activities.maxOfOrNull { it.contactedDate }),
            memo = salesLead.memo,
            activities = activities.map(AdminSalesLeadActivityResult::from),
        )
    }
}

data class AdminSalesLeadActivityResult(
    val id: Long,
    val contactedDate: LocalDate,
    val content: String,
    val registeredAt: LocalDateTime,
) {
    companion object {
        internal fun from(activity: SalesLeadActivity): AdminSalesLeadActivityResult = AdminSalesLeadActivityResult(
            id = checkNotNull(activity.id) { "컨택 기록 식별자가 없습니다." },
            contactedDate = activity.contactedDate,
            content = activity.content,
            registeredAt = activity.createdAt,
        )
    }
}

data class AdminSalesLeadStageCountResult(
    val total: Long,
    /** 모든 단계를 정의 순서대로 담고, 리드가 없는 단계는 0이다. */
    val counts: Map<SalesLeadStage, Long>,
)

data class AdminSalesLeadCsvImportResult(
    val createdCount: Int,
    /** 같은 연락처의 리드가 이미 있거나 파일 앞 행과 연락처가 같아 건너뛴 행 수. */
    val skippedCount: Int,
)

internal fun SalesLead.requiredId(): Long = checkNotNull(id) { "리드 식별자가 없습니다." }
