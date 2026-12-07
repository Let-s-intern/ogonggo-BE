package com.ogonggo.core.salesoption.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import com.ogonggo.core.salesoption.persistence.SalesOptionUsageRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class SalesOptionReader internal constructor(
    private val salesOptionRepository: SalesOptionJpaRepository,
    private val salesOptionUsageRepository: SalesOptionUsageRepository,
) {

    /** 지운 옵션이면 없는 옵션과 같다. */
    fun read(salesOptionId: Long): SalesOption =
        salesOptionRepository.findByIdAndDeletedAtIsNull(salesOptionId)
            ?: throw EntityNotFoundException(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND)

    /** 삭제는 반복해도 성공해야 하므로 지운 옵션도 찾는다. 처음부터 없던 옵션만 찾을 수 없다. */
    fun readForDelete(salesOptionId: Long): SalesOption =
        salesOptionRepository.findByIdOrNull(salesOptionId)
            ?: throw EntityNotFoundException(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND)

    /** 그 종류의 지우지 않은 옵션을 정렬 순서대로 준다. */
    fun readAll(kind: SalesOptionKind): List<SalesOption> =
        salesOptionRepository.findAllByKindAndDeletedAtIsNullOrderBySortOrderAscIdAsc(kind)

    /** 지우지 않은 모든 옵션을 종류 정의 순서, 그 안에서 정렬 순서대로 준다. */
    fun readAll(): List<SalesOption> =
        salesOptionRepository.findAllByDeletedAtIsNull()
            .sortedWith(compareBy({ it.kind.ordinal }, { it.sortOrder }, { it.id }))

    /** 리드·메모가 고른 옵션. 없거나 지웠거나 다른 종류면 고를 수 없는 옵션이다. */
    fun readForSelection(kind: SalesOptionKind, salesOptionId: Long): SalesOption =
        salesOptionRepository.findByIdAndDeletedAtIsNull(salesOptionId)
            ?.takeIf { it.kind == kind }
            ?: throw InvalidValueException(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE)

    /** 고정 첫 단계. 시작 값 SQL이 넣고 지울 수 없으므로 늘 있다. */
    fun readFixedFirstStage(): SalesOption =
        checkNotNull(readAll(SalesOptionKind.STAGE).firstOrNull { it.fixedFirst }) { "고정 첫 단계가 없습니다." }

    /**
     * 넘긴 옵션마다 그 옵션을 고른 카드·메모 수. 넘긴 옵션이 모두 맵에 있고 쓰는 곳이 없으면 0이다.
     *
     * 단계(`STAGE`)는 그 단계인 지우지 않은 리드·고객사 행을 센다. 지운 행은 세지 않는다.
     * 출처·연락 수단·메모 채널은 아직 옵션 id 를 가리키는 행이 없어 0 이다.
     */
    fun countUsages(kind: SalesOptionKind, salesOptionIds: Collection<Long>): Map<Long, Long> {
        val counts = when (kind) {
            SalesOptionKind.STAGE -> countStageUsages(salesOptionIds.distinct())
            SalesOptionKind.SOURCE, SalesOptionKind.CONTACT_CHANNEL, SalesOptionKind.NOTE_CHANNEL -> emptyMap()
        }
        return salesOptionIds.associateWith { counts[it] ?: 0L }
    }

    private fun countStageUsages(stageOptionIds: List<Long>): Map<Long, Long> =
        stageOptionIds.chunked(CHUNK_SIZE)
            .flatMap { salesOptionUsageRepository.countStageUsages(it) }
            .associate { it.salesOptionId to it.usageCount }

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
