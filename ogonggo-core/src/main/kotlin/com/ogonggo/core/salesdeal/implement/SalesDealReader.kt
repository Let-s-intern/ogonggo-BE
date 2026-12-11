package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.salesdeal.persistence.SalesDealJpaRepository
import org.springframework.stereotype.Component

/** 딜을 읽는다. 딜이 수백 건(2026-12 기준)이라 목록은 쪽을 나누지 않고 한 번에 읽고 거르기는 화면이 한다. */
@Component
class SalesDealReader internal constructor(
    private val salesDealRepository: SalesDealJpaRepository,
) {

    /** 삭제한 딜이면 없는 딜과 같다. */
    fun read(salesDealId: Long): SalesDeal =
        salesDealRepository.findByIdAndDeletedAtIsNull(salesDealId)
            ?: throw EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND)

    /** 없거나 삭제한 딜이면 null이다. 타임라인 메모에 붙일 딜처럼 없는 딜을 404가 아닌 요청 칸 오류로 알릴 때 쓴다. */
    fun readOrNull(salesDealId: Long): SalesDeal? = salesDealRepository.findByIdAndDeletedAtIsNull(salesDealId)

    fun readForUpdate(salesDealId: Long): SalesDeal =
        salesDealRepository.findByIdForUpdate(salesDealId)
            ?: throw EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 딜도 잠가 찾는다. 처음부터 없던 딜만 찾을 수 없다. */
    fun readForDelete(salesDealId: Long): SalesDeal =
        salesDealRepository.findIncludingDeletedByIdForUpdate(salesDealId)
            ?: throw EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND)

    /**
     * 여러 건 삭제용. 넘긴 딜을 식별자 순으로 잠가 찾는다. 이미 삭제한 딜도 찾고, 처음부터 없던 식별자는 빠진다.
     * 여러 요청이 같은 딜을 잠글 때 교착되지 않게 식별자 순으로 잠근다.
     */
    fun readAllForDelete(salesDealIds: Collection<Long>): List<SalesDeal> =
        salesDealIds.distinct().sorted().mapNotNull(salesDealRepository::findIncludingDeletedByIdForUpdate)

    /** 이 광고 계약을 연결한 지우지 않은 딜. 지운 딜의 연결은 풀린 것으로 본다. 없으면 null이다. */
    fun readLinkedTo(advertisementContractId: Long): SalesDeal? =
        salesDealRepository.findAllByAdvertisementContractIdAndDeletedAtIsNull(advertisementContractId).minByOrNull { checkNotNull(it.id) }

    /** 삭제되지 않은 딜 전부를 등록 순으로 준다. */
    fun readAll(): List<SalesDeal> = salesDealRepository.findAllByDeletedAtIsNullOrderByIdAsc()

    /** 넘긴 옛 딜 id 중 삭제되지 않은 딜이 이미 가진 것. */
    fun readExistingLegacyIds(legacyIds: Collection<String>): Set<String> =
        legacyIds.distinct().chunked(CHUNK_SIZE)
            .flatMap { salesDealRepository.findAllByLegacyIdInAndDeletedAtIsNull(it) }
            .mapNotNull { it.legacyId }
            .toSet()

    /** 넘긴 단계 id마다 그 단계인 삭제되지 않은 딜 수. 넘긴 id가 모두 맵에 있고 딜이 없으면 0이다. */
    fun countByStage(stageIds: Collection<String>): Map<String, Long> {
        val counts = stageIds.distinct().chunked(CHUNK_SIZE)
            .flatMap { salesDealRepository.countByStageIds(it) }
            .associate { it.stageId to it.dealCount }
        return stageIds.associateWith { counts[it] ?: 0L }
    }

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
