package com.ogonggo.adminapi.salestimelinenote.presentation.request

import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteChannel
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Size
import java.time.LocalDate

/** 타임라인 메모 추가·수정 폼. 수정은 날짜·채널·내용을 통째로 바꾸며 구분은 원래 값을 그대로 보낸다. */
data class AdminSalesTimelineNoteRequest(
    @Schema(description = "추가는 RECORD(기록)·SCHEDULED(예정)만 받습니다. 상태변경(STAGE_CHANGE) 메모는 단계를 바꾸면 만들어지고, 고칠 때만 이 값을 보냅니다.")
    val type: SalesTimelineNoteType,
    @Schema(description = "메모 날짜. 기록은 비우면 오늘이고, 예정은 필수입니다.")
    val date: LocalDate? = null,
    @Schema(description = "연락 채널. 여러 개를 고릅니다(예: PHONE, EMAIL).")
    val channels: Set<SalesTimelineNoteChannel> = emptySet(),
    @Schema(description = "내용. 기록·예정은 필수이고 상태변경은 비울 수 있습니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun toCommand(): AdminSalesTimelineNoteCommand = AdminSalesTimelineNoteCommand(
        type = type,
        date = date,
        channels = channels,
        content = content?.trim()?.takeIf { it.isNotEmpty() },
    )
}
