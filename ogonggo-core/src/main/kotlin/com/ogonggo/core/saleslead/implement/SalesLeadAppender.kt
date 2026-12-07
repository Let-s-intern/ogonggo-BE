package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import org.springframework.stereotype.Component

/** 리드·고객사를 만든다. 단계를 넘기지 않으면 고정 첫 단계(시작 전)로 둔다. */
@Component
class SalesLeadAppender internal constructor(
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesOptionReader: SalesOptionReader,
) {

    fun append(fields: SalesLeadFieldsDto, kind: SalesLeadKind, stageOptionId: Long? = null): SalesLead =
        salesLeadRepository.save(fields.toSalesLead(kind, stageOptionId ?: fixedFirstStageId()))

    /** CSV 행들을 리드로 한꺼번에 만든다. 넘긴 순서대로 돌려준다. 호출한 트랜잭션 안에서 넣는다. */
    fun appendAll(rows: List<SalesLeadImportDto>): List<SalesLead> {
        if (rows.isEmpty()) return emptyList()
        val defaultStageOptionId by lazy(::fixedFirstStageId)
        return salesLeadRepository.saveAll(
            rows.map { it.fields.toSalesLead(it.kind, it.stageOptionId ?: defaultStageOptionId) },
        )
    }

    private fun fixedFirstStageId(): Long = checkNotNull(salesOptionReader.readFixedFirstStage().id)
}

private fun SalesLeadFieldsDto.toSalesLead(kind: SalesLeadKind, stageOptionId: Long): SalesLead = SalesLead(
    companyName = companyName,
    name = name,
    title = title,
    // 연락 수단은 더 받지 않는다(LC-3706). 컬럼만 남아 있다.
    contactChannelOptionId = null,
    contact = contact,
    email = email,
    phone = phone,
    sourceOptionId = sourceOptionId,
    category = category,
    websiteUrl = websiteUrl,
    businessNumber = businessNumber,
    kind = kind,
    stageOptionId = stageOptionId,
    managerUserId = managerUserId,
    memo = memo,
)
