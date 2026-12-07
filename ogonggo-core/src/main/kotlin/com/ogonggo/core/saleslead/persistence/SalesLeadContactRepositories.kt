package com.ogonggo.core.saleslead.persistence

import com.ogonggo.core.saleslead.domain.SalesLeadContact
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

internal interface SalesLeadContactJpaRepository : JpaRepository<SalesLeadContact, Long> {

    fun findAllBySalesLeadIdAndDeletedAtIsNullOrderBySortOrderAscIdAsc(salesLeadId: Long): List<SalesLeadContact>

    fun findAllBySalesLeadIdInAndDeletedAtIsNullOrderBySortOrderAscIdAsc(salesLeadIds: Collection<Long>): List<SalesLeadContact>

    /** 넘긴 값(소문자) 중 지우지 않은 리드·고객사 행의 지우지 않은 줄이 이미 가진 것을 소문자로 준다. */
    @Query(
        "select distinct lower(c.value) from SalesLeadContact c, SalesLead l " +
            "where l.id = c.salesLeadId and c.deletedAt is null and l.deletedAt is null " +
            "and lower(c.value) in :lowercaseValues",
    )
    fun findExistingValues(@Param("lowercaseValues") lowercaseValues: Collection<String>): List<String>
}
