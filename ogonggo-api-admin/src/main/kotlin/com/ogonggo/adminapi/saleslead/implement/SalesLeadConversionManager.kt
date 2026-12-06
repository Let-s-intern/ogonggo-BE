package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.customer.implement.CustomerAppender
import com.ogonggo.core.customer.implement.CustomerManager
import com.ogonggo.core.saleslead.implement.SalesLeadManager
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteManager
import org.springframework.stereotype.Component

/** 리드를 고객사로 보낸다. 리드 상세와 세일즈 보드가 같이 쓴다. */
@Component
class SalesLeadConversionManager(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadManager: SalesLeadManager,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val salesTimelineNoteManager: SalesTimelineNoteManager,
    private val customerAppender: CustomerAppender,
    private val customerManager: CustomerManager,
) {

    /**
     * 고객사를 새로 만들고 타임라인 메모와 회원 연결을 옮긴 뒤 새 고객사 식별자를 돌려준다(2026-12-05, LC-3704).
     * 리드는 그 뒤로 리드 목록·조회에서 빠진다. 같은 사람이 이미 고객사에 있어도 합치지 않는다. 트랜잭션 안에서 부른다.
     */
    fun convert(salesLeadId: Long): Long {
        val salesLead = salesLeadReader.readForUpdate(salesLeadId)
        val customerId = checkNotNull(customerAppender.append(SalesLeadCustomerFields.of(salesLead)).id)
        salesLeadManager.convert(salesLead, customerId)
        salesTimelineNoteManager.moveAll(
            SalesTimelineNoteTargetType.SALES_LEAD,
            salesLeadId,
            SalesTimelineNoteTargetType.CUSTOMER,
            customerId,
        )
        salesLeadMemberReader.readLinkedUserId(salesLeadId)?.let { customerManager.linkMember(customerId, it) }
        return customerId
    }
}
