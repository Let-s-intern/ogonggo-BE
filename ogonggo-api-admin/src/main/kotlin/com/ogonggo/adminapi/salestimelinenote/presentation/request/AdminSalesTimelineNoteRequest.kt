package com.ogonggo.adminapi.salestimelinenote.presentation.request

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Size
import java.time.LocalDate

/** 메모 채널 옵션은 몇 개뿐이라 상한은 옵션 순서 변경 목록과 같게 넉넉히 둔다. */
private const val MAX_CHANNEL_OPTION_IDS = 100

/** 타임라인 메모 추가·수정 폼. 수정은 날짜·채널·내용을 통째로 바꾸며 구분은 원래 값을 그대로 보낸다. */
data class AdminSalesTimelineNoteRequest(
    @Schema(description = "추가는 RECORD(기록)·SCHEDULED(예정)만 받습니다. 상태변경(STAGE_CHANGE) 메모는 단계를 바꾸면 만들어지고, 고칠 때만 이 값을 보냅니다.")
    val type: SalesTimelineNoteType,
    @Schema(description = "메모 날짜. 기록은 비우면 오늘이고, 예정은 필수입니다.")
    val date: LocalDate? = null,
    @Schema(description = "메모 채널 옵션(sales_option.id, 종류 NOTE_CHANNEL) 식별자. 여러 개를 고르며 같은 식별자는 하나로 칩니다.")
    @field:Size(max = MAX_CHANNEL_OPTION_IDS)
    val channelOptionIds: List<Long?> = emptyList(),
    @Schema(description = "내용. 기록·예정은 필수이고 상태변경은 비울 수 있습니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun toCommand(): AdminSalesTimelineNoteCommand = AdminSalesTimelineNoteCommand(
        type = type,
        date = date,
        channelOptionIds = toChannelOptionIds(),
        content = content?.trim()?.takeIf { it.isNotEmpty() },
    )

    /** 배열 요소의 제약은 Bean Validation으로 선언할 수 없어 여기서 확인한다. 요소에 null이 와도 500이 되지 않게 한다. */
    private fun toChannelOptionIds(): Set<Long> = channelOptionIds.map { id ->
        id?.takeIf { it > 0 } ?: throw InvalidRequestFieldException("channelOptionIds", "옵션 식별자는 양수여야 합니다.")
    }.toSet()
}
