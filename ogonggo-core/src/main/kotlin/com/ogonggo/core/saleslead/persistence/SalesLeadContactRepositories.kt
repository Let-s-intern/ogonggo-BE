package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.saleslead.domain.SalesLeadContact
import org.springframework.data.jpa.repository.JpaRepository

internal interface SalesLeadContactJpaRepository : JpaRepository<SalesLeadContact, Long> {

    fun findAllBySalesLeadIdAndDeletedAtIsNullOrderBySortOrderAscIdAsc(salesLeadId: Long): List<SalesLeadContact>

    fun findAllBySalesLeadIdInAndDeletedAtIsNullOrderBySortOrderAscIdAsc(salesLeadIds: Collection<Long>): List<SalesLeadContact>
}
