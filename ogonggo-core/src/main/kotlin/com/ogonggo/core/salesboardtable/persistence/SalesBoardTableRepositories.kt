package com.ogonggo.core.salesboardtable.persistence

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import org.springframework.data.jpa.repository.JpaRepository

internal interface SalesBoardTableJpaRepository : JpaRepository<SalesBoardTable, Long>
