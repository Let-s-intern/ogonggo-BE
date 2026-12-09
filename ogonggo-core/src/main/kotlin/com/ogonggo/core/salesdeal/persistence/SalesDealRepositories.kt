package com.ogonggo.core.salesdeal.persistence

import com.ogonggo.core.salesdeal.domain.SalesDeal
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

internal interface SalesDealJpaRepository : JpaRepository<SalesDeal, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): SalesDeal?

    fun findAllByDeletedAtIsNullOrderByIdAsc(): List<SalesDeal>

    fun findAllByLegacyIdInAndDeletedAtIsNull(legacyIds: Collection<String>): List<SalesDeal>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesDeal from SalesDeal salesDeal where salesDeal.id = :salesDealId and salesDeal.deletedAt is null")
    fun findByIdForUpdate(@Param("salesDealId") salesDealId: Long): SalesDeal?

    /** 삭제는 반복해도 성공해야 하므로 이미 삭제된 딜도 잠가 찾는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesDeal from SalesDeal salesDeal where salesDeal.id = :salesDealId")
    fun findIncludingDeletedByIdForUpdate(@Param("salesDealId") salesDealId: Long): SalesDeal?
}
