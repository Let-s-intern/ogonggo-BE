package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesLeadManager internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
) {

    fun replace(salesLead: SalesLead, dto: SalesLeadFieldsDto) {
        salesLead.replace(
            companyName = dto.companyName,
            name = dto.name,
            title = dto.title,
            contactChannel = dto.contactChannel,
            contact = dto.contact,
            source = dto.source,
            category = dto.category,
            websiteUrl = dto.websiteUrl,
            businessNumber = dto.businessNumber,
            managerUserId = dto.managerUserId,
            memo = dto.memo,
        )
        salesLeadRepository.save(salesLead)
    }

    /** 단계를 바꾸고 이전 단계를 돌려준다. */
    fun changeStage(salesLead: SalesLead, stage: SalesLeadStage): SalesLeadStage {
        val previous = salesLead.changeStage(stage)
        salesLeadRepository.save(salesLead)
        return previous
    }

    /** 리드가 보낸 고객사를 가리키게 한다. 그 뒤로 리드 목록·조회에서 빠진다. */
    fun convert(salesLead: SalesLead, customerId: Long) {
        salesLead.convertTo(customerId)
        salesLeadRepository.save(salesLead)
    }

    /** 리드를 지운다. 타임라인 메모는 리드 없이 보이지 않으므로 따로 지우지 않는다. */
    fun delete(salesLead: SalesLead, now: LocalDateTime) {
        salesLead.delete(now)
        salesLeadRepository.save(salesLead)
    }
}
