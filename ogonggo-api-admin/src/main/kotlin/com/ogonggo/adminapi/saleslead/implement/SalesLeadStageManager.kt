package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import java.time.Clock
import java.time.LocalDate
import org.springframework.stereotype.Component

/** 리드·고객사 단계를 바꾸고 상태변경 메모를 남긴다. 리드 상세와 세일즈 보드가 같이 쓴다. */
@Component
class SalesLeadStageManager(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadManager: SalesLeadManager,
    private val salesOptionReader: SalesOptionReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val clock: Clock,
) {

    /**
     * 단계 옵션으로 바꾸고 오늘 날짜의 상태변경 메모를 남긴다. 메모의 이전·이후 단계는 그때 옵션 이름 글자다.
     * 없거나 지웠거나 단계가 아닌 옵션이면 400 `SALES_OPTION_UNAVAILABLE`이다. 같은 단계면 아무것도 하지 않는다. 트랜잭션 안에서 부른다.
     */
    fun change(salesLeadId: Long, adminUserId: Long, stageOptionId: Long, content: String?) {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        val stage = salesOptionReader.readForSelection(SalesOptionKind.STAGE, stageOptionId)
        if (salesLead.stageOptionId == stageOptionId) return
        val previousId = salesLeadManager.changeStage(salesLead, stageOptionId)
        // 쓰는 단계 옵션은 지울 수 없어 이전 옵션은 늘 있다. 그래도 찾지 못하면 상태변경 메모가 깨지지 않게 정해 둔 이름으로 남긴다.
        val previousName = AdminSalesOptionNames(salesOptionReader.readAll(SalesOptionKind.STAGE))
            .ref(SalesOptionKind.STAGE, previousId)
            .name
        salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = salesLeadId,
                noteType = SalesTimelineNoteType.STAGE_CHANGE,
                noteDate = LocalDate.now(clock),
                channelOptionIds = emptySet(),
                content = content,
                authorUserId = adminUserId,
                fromStage = previousName,
                toStage = stage.name,
            ),
        )
    }
}
