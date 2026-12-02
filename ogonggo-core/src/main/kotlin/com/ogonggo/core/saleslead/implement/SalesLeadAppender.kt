package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadActivity
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.persistence.SalesLeadActivityJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesLeadAppender internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadActivityRepository: SalesLeadActivityJpaRepository,
) {

    fun append(dto: SalesLeadFieldsDto): SalesLead = salesLeadRepository.save(dto.toSalesLead())

    fun appendActivity(salesLeadId: Long, dto: SalesLeadActivityAppendDto): SalesLeadActivity =
        salesLeadActivityRepository.save(SalesLeadActivity(salesLeadId, dto.contactedDate, dto.content))

    /** CSV 행들을 리드로 만들고, 행에 기록이 있으면 그 리드의 기록도 만든다. 호출한 트랜잭션 안에서 한꺼번에 넣는다. */
    fun appendAll(dtos: List<SalesLeadImportDto>): List<SalesLead> {
        val salesLeads = salesLeadRepository.saveAll(dtos.map { it.fields.toSalesLead() })
        val activities = salesLeads.zip(dtos).mapNotNull { (salesLead, dto) ->
            dto.activity?.let { SalesLeadActivity(checkNotNull(salesLead.id), it.contactedDate, it.content) }
        }
        salesLeadActivityRepository.saveAll(activities)
        return salesLeads
    }
}

private fun SalesLeadFieldsDto.toSalesLead(): SalesLead = SalesLead(
    companyName = companyName,
    name = name,
    title = title,
    contactChannel = contactChannel,
    contact = contact,
    email = email,
    phone = phone,
    source = source,
    category = category,
    websiteUrl = websiteUrl,
    businessNumber = businessNumber,
    stage = stage,
    nextActionDate = nextActionDate,
    nextAction = nextAction,
    memo = memo,
)
