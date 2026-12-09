package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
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
            email = dto.email,
            phone = dto.phone,
            sourceOptionId = dto.sourceOptionId,
            categoryOptionId = dto.categoryOptionId,
            websiteUrl = dto.websiteUrl,
            businessNumber = dto.businessNumber,
            managerUserId = dto.managerUserId,
            memo = dto.memo,
        )
        salesLeadRepository.save(salesLead)
    }

    /** 단계를 바꾸고 이전 단계 옵션 식별자를 돌려준다. */
    fun changeStage(salesLead: SalesLead, stageOptionId: Long): Long {
        val previous = salesLead.changeStage(stageOptionId)
        salesLeadRepository.save(salesLead)
        return previous
    }

    /** 구분(리드·고객사)을 바꾸고 이전 구분을 돌려준다. 단계는 그대로다. */
    fun changeKind(salesLead: SalesLead, kind: SalesLeadKind): SalesLeadKind {
        val previous = salesLead.changeKind(kind)
        salesLeadRepository.save(salesLead)
        return previous
    }

    /**
     * 사용자 속성 값을 합친다. 값이 `null`인 키는 지우고 넘기지 않은 키는 그대로 둔다.
     * 값은 표 문서의 속성 정의에 맞아야 하고, 맞지 않으면 아무것도 바꾸지 않고 [invalid]에 칸 이름과 이유를 넘긴다.
     */
    fun mergeCustomFields(
        salesLead: SalesLead,
        values: Map<String, Any?>,
        table: SalesBoardTable,
        invalid: (field: String, reason: String) -> Nothing,
    ) {
        table.validateCustomFieldValues(values, invalid)
        salesLead.mergeCustomFields(values)
        salesLeadRepository.save(salesLead)
    }

    /** 리드를 지운다. 타임라인 메모는 리드 없이 보이지 않으므로 따로 지우지 않는다. */
    fun delete(salesLead: SalesLead, now: LocalDateTime) {
        salesLead.delete(now)
        salesLeadRepository.save(salesLead)
    }
}
