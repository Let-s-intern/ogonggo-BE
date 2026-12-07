package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContactJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

/**
 * 리드·고객사의 추가 연락수단 목록을 통째로 바꾼다. 옵션이 고를 수 있는 것인지는 부르는 쪽이 먼저 본다.
 * 같은 자리의 줄은 고쳐 쓰고, 넘친 기존 줄은 지우고, 모자란 줄은 새로 넣는다. 수정할 때마다 행이 쌓이지 않게 하려는 것이다.
 */
@Component
class SalesLeadContactManager internal constructor(
    private val salesLeadContactRepository: SalesLeadContactJpaRepository,
) {

    fun replaceAll(salesLeadId: Long, contacts: List<SalesLeadContactDto>, now: LocalDateTime) {
        require(contacts.size <= SalesLeadContact.MAX_PER_SALES_LEAD) {
            "추가 연락수단은 ${SalesLeadContact.MAX_PER_SALES_LEAD}줄까지입니다."
        }
        val current = salesLeadContactRepository.findAllBySalesLeadIdAndDeletedAtIsNullOrderBySortOrderAscIdAsc(salesLeadId)
        val changed = contacts.mapIndexed { index, contact ->
            current.getOrNull(index)
                ?.apply { replace(contact.channelOptionId, contact.value, index) }
                ?: SalesLeadContact(salesLeadId, contact.channelOptionId, contact.value, index)
        }
        val removed = current.drop(contacts.size).onEach { it.delete(now) }
        salesLeadContactRepository.saveAll(changed + removed)
    }

    /** CSV처럼 방금 만든 행들에 줄을 한꺼번에 넣는다. 키는 리드·고객사 식별자, 값은 그 행의 줄 목록이다. */
    fun appendAll(contactsBySalesLeadId: Map<Long, List<SalesLeadContactDto>>) {
        val contacts = contactsBySalesLeadId.flatMap { (salesLeadId, contacts) ->
            require(contacts.size <= SalesLeadContact.MAX_PER_SALES_LEAD) {
                "추가 연락수단은 ${SalesLeadContact.MAX_PER_SALES_LEAD}줄까지입니다."
            }
            contacts.mapIndexed { index, contact -> SalesLeadContact(salesLeadId, contact.channelOptionId, contact.value, index) }
        }
        if (contacts.isNotEmpty()) salesLeadContactRepository.saveAll(contacts)
    }
}
