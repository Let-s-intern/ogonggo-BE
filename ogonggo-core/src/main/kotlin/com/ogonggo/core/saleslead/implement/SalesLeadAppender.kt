package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesLeadAppender internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
) {

    fun append(fields: SalesLeadFieldsDto, stage: SalesLeadStage): SalesLead =
        salesLeadRepository.save(fields.toSalesLead(stage))

    /** CSV 행들을 리드로 한꺼번에 만든다. 넘긴 순서대로 돌려준다. 호출한 트랜잭션 안에서 넣는다. */
    fun appendAll(rows: List<Pair<SalesLeadFieldsDto, SalesLeadStage>>): List<SalesLead> =
        salesLeadRepository.saveAll(rows.map { (fields, stage) -> fields.toSalesLead(stage) })
}

private fun SalesLeadFieldsDto.toSalesLead(stage: SalesLeadStage): SalesLead = SalesLead(
    companyName = companyName,
    name = name,
    title = title,
    contactChannel = contactChannel,
    contact = contact,
    source = source,
    category = category,
    websiteUrl = websiteUrl,
    businessNumber = businessNumber,
    stage = stage,
    managerUserId = managerUserId,
    memo = memo,
)
