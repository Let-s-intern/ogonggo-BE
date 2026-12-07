package com.ogonggo.core.salesoption.persistence

import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import org.springframework.data.jpa.repository.JpaRepository

/** 지운 옵션(deletedAt 있음)은 옵션으로 보지 않는다. */
internal interface SalesOptionJpaRepository : JpaRepository<SalesOption, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): SalesOption?

    fun findAllByKindAndDeletedAtIsNullOrderBySortOrderAscIdAsc(kind: SalesOptionKind): List<SalesOption>

    fun findAllByDeletedAtIsNull(): List<SalesOption>
}
