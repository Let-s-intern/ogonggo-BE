package com.ogonggo.adminapi.customer.implement

import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.CustomerManager
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import java.time.Clock
import java.time.LocalDate
import org.springframework.stereotype.Component

/** 고객사 단계를 바꾸고 상태변경 메모를 남긴다. 고객사 상세와 세일즈 보드가 같이 쓴다. */
@Component
class CustomerStageManager(
    private val customerReader: CustomerReader,
    private val customerManager: CustomerManager,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val clock: Clock,
) {

    /** 오늘 날짜의 상태변경 메모를 남긴다. 같은 단계면 아무것도 하지 않는다. 트랜잭션 안에서 부른다. */
    fun change(customerId: Long, adminUserId: Long, stage: CustomerStage, content: String?) {
        val customer = customerReader.readForUpdate(customerId)
        if (customer.stage == stage) return
        val previous = customerManager.changeStage(customer, stage)
        salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetType = SalesTimelineNoteTargetType.CUSTOMER,
                targetId = customerId,
                noteType = SalesTimelineNoteType.STAGE_CHANGE,
                noteDate = LocalDate.now(clock),
                channels = emptySet(),
                content = content,
                authorUserId = adminUserId,
                fromStage = previous.name,
                toStage = stage.name,
            ),
        )
    }
}
