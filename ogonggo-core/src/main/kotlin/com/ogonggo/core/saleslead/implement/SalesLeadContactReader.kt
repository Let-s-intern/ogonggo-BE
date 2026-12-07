package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.persistence.SalesLeadContactJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesLeadContactReader internal constructor(
    private val salesLeadContactRepository: SalesLeadContactJpaRepository,
) {

    /** 행마다 지우지 않은 추가 연락수단을 순서대로 준다. 넘긴 행이 모두 맵에 있고 줄이 없으면 빈 목록이다. */
    fun readAll(salesLeadIds: Collection<Long>): Map<Long, List<SalesLeadContact>> {
        val ids = salesLeadIds.distinct()
        val contacts = ids.chunked(CHUNK_SIZE)
            .flatMap(salesLeadContactRepository::findAllBySalesLeadIdInAndDeletedAtIsNullOrderBySortOrderAscIdAsc)
            .groupBy { it.salesLeadId }
        return ids.associateWith { contacts[it].orEmpty() }
    }

    /** 넘긴 값 중 지우지 않은 행의 추가 연락수단이 이미 가진 것. 대소문자를 가리지 않고 소문자로 돌려준다. */
    fun readExistingValues(values: Collection<String>): Set<String> =
        values.map { it.lowercase() }.distinct().chunked(CHUNK_SIZE)
            .flatMap(salesLeadContactRepository::findExistingValues)
            .toSet()

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
