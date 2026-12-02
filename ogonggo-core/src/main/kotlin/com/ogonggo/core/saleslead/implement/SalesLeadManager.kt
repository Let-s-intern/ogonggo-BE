package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadActivity
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.persistence.SalesLeadActivityJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesLeadManager internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadActivityRepository: SalesLeadActivityJpaRepository,
) {

    fun replace(salesLead: SalesLead, dto: SalesLeadFieldsDto) {
        salesLead.replace(
            companyName = dto.companyName,
            name = dto.name,
            title = dto.title,
            contactChannel = dto.contactChannel,
            contact = dto.contact,
            email = dto.email,
            phone = dto.phone,
            source = dto.source,
            category = dto.category,
            websiteUrl = dto.websiteUrl,
            businessNumber = dto.businessNumber,
            stage = dto.stage,
            nextActionDate = dto.nextActionDate,
            nextAction = dto.nextAction,
            memo = dto.memo,
        )
        salesLeadRepository.save(salesLead)
    }

    /** 리드를 지운다. 기록은 리드 없이 보이지 않으므로 따로 지우지 않는다. */
    fun delete(salesLead: SalesLead, now: LocalDateTime) {
        salesLead.delete(now)
        salesLeadRepository.save(salesLead)
    }

    fun replaceActivity(activity: SalesLeadActivity, dto: SalesLeadActivityAppendDto) {
        activity.replace(dto.contactedDate, dto.content)
        salesLeadActivityRepository.save(activity)
    }

    fun deleteActivity(activity: SalesLeadActivity, now: LocalDateTime) {
        activity.delete(now)
        salesLeadActivityRepository.save(activity)
    }
}
