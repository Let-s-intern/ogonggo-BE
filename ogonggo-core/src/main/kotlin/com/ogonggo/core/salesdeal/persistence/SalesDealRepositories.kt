package com.ogonggo.core.salesdeal.persistence

import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.domain.SalesDealTable
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

internal interface SalesDealJpaRepository : JpaRepository<SalesDeal, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): SalesDeal?

    fun findAllByDeletedAtIsNullOrderByIdAsc(): List<SalesDeal>

    fun findAllByAdvertisementContractIdAndDeletedAtIsNull(advertisementContractId: Long): List<SalesDeal>

    fun findAllByLegacyIdInAndDeletedAtIsNull(legacyIds: Collection<String>): List<SalesDeal>

    /** 단계 id마다 그 단계인 삭제되지 않은 딜 수. 딜이 없는 단계는 빠진다. */
    @Query(
        "select salesDeal.stageId as stageId, count(salesDeal) as dealCount from SalesDeal salesDeal " +
            "where salesDeal.deletedAt is null and salesDeal.stageId in :stageIds group by salesDeal.stageId",
    )
    fun countByStageIds(@Param("stageIds") stageIds: Collection<String>): List<SalesDealStageCount>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesDeal from SalesDeal salesDeal where salesDeal.id = :salesDealId and salesDeal.deletedAt is null")
    fun findByIdForUpdate(@Param("salesDealId") salesDealId: Long): SalesDeal?

    /** 삭제는 반복해도 성공해야 하므로 이미 삭제된 딜도 잠가 찾는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesDeal from SalesDeal salesDeal where salesDeal.id = :salesDealId")
    fun findIncludingDeletedByIdForUpdate(@Param("salesDealId") salesDealId: Long): SalesDeal?
}

internal interface SalesDealStageCount {
    val stageId: String
    val dealCount: Long
}

internal interface SalesDealOptionJpaRepository : JpaRepository<SalesDealOption, Long>

internal interface SalesDealTableJpaRepository : JpaRepository<SalesDealTable, Long>
