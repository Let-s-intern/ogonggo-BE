package com.ogonggo.adminapi.salestimelinenote.presentation.response

import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionRefResponse
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteAuthorResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesTimelineNoteResponse(
    val id: Long,
    @Schema(description = "RECORD 기록, SCHEDULED 예정, STAGE_CHANGE 상태변경, DEAL_CHANGE 딜 변경")
    val type: SalesTimelineNoteType,
    @Schema(description = "메모 날짜. 기록은 한 날, 예정은 할 날, 상태변경은 바꾼 날입니다.")
    val date: LocalDate,
    @Schema(description = "메모 채널 옵션. 옵션 순서입니다.")
    val channels: List<AdminSalesOptionRefResponse>,
    @Schema(description = "내용. 상태변경 메모는 null일 수 있습니다.")
    val content: String?,
    @Schema(description = "상태변경 메모의 이전 단계 이름. 바꿀 때 단계 옵션의 이름 글자이며, 옵션 이름을 바꿔도 옛 메모는 그대로입니다. 옛 메모에는 예전 단계 enum 이름이 남아 있을 수 있습니다.")
    val fromStage: String?,
    @Schema(description = "상태변경 메모의 바뀐 단계 이름")
    val toStage: String?,
    @Schema(description = "작성한 관리자. 컨택 기록에서 옮긴 메모는 null입니다.")
    val author: AdminSalesTimelineNoteAuthorResponse?,
    @Schema(description = "붙은 딜(sales_deal.id). 없으면 null입니다. 딜을 지워도 남습니다.")
    val salesDealId: Long?,
    @Schema(description = "붙일 때(딜 변경 메모는 남길 때)의 딜 이름. 딜이 없으면 null입니다.")
    val salesDealName: String?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun from(result: AdminSalesTimelineNoteResult): AdminSalesTimelineNoteResponse = AdminSalesTimelineNoteResponse(
            id = result.id,
            type = result.type,
            date = result.date,
            channels = result.channels.map(AdminSalesOptionRefResponse::from),
            content = result.content,
            fromStage = result.fromStage,
            toStage = result.toStage,
            author = result.author?.let(AdminSalesTimelineNoteAuthorResponse::from),
            salesDealId = result.salesDealId,
            salesDealName = result.salesDealName,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

data class AdminSalesTimelineNoteAuthorResponse(
    val userId: Long,
    @Schema(description = "프로필 이름, 없으면 닉네임. 프로필이 없으면 null입니다.")
    val name: String?,
) {
    companion object {
        fun from(result: AdminSalesTimelineNoteAuthorResult): AdminSalesTimelineNoteAuthorResponse =
            AdminSalesTimelineNoteAuthorResponse(userId = result.userId, name = result.name)
    }
}

data class AdminSalesScheduledNoteResponse(
    @Schema(description = "타임라인 메모 식별자")
    val id: Long,
    val date: LocalDate,
    val content: String?,
) {
    companion object {
        fun from(result: AdminSalesScheduledNoteResult): AdminSalesScheduledNoteResponse =
            AdminSalesScheduledNoteResponse(id = result.id, date = result.date, content = result.content)
    }
}
