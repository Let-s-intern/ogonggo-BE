package com.ogonggo.core.salesoption.implement

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SalesOptionManager internal constructor(
    private val salesOptionRepository: SalesOptionJpaRepository,
    private val salesOptionReader: SalesOptionReader,
) {

    /** 이름을 바꾼다. 같은 종류의 지우지 않은 다른 옵션과 이름(앞뒤 공백을 지운 값)이 같으면 막는다. */
    fun rename(salesOption: SalesOption, name: String) {
        val normalized = SalesOption.normalizeName(name)
        val duplicated = salesOptionReader.readAll(salesOption.kind)
            .any { it.id != salesOption.id && it.name == normalized }
        if (duplicated) {
            throw ConflictException(SalesOptionErrorCode.SALES_OPTION_NAME_DUPLICATED)
        }
        salesOption.rename(normalized)
        salesOptionRepository.save(salesOption)
    }

    /**
     * 그 종류의 순서를 넘긴 순서로 다시 매기고 새 순서의 목록을 준다.
     * [salesOptionIds]는 그 종류의 지우지 않은 옵션 전부를 한 번씩 담아야 하고, 고정 첫 단계가 있으면 맨 앞이어야 한다.
     */
    fun reorder(kind: SalesOptionKind, salesOptionIds: List<Long>): List<SalesOption> {
        val options = salesOptionReader.readAll(kind).associateBy { checkNotNull(it.id) }
        if (salesOptionIds.size != options.size || salesOptionIds.toSet() != options.keys) {
            throw InvalidValueException(SalesOptionErrorCode.SALES_OPTION_ORDER_MISMATCH)
        }
        val fixedFirst = options.values.firstOrNull { it.fixedFirst }
        if (fixedFirst != null && salesOptionIds.first() != fixedFirst.id) {
            throw InvalidValueException(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST)
        }
        val reordered = salesOptionIds.mapIndexed { index, id ->
            options.getValue(id).apply { changeSortOrder(index) }
        }
        return salesOptionRepository.saveAll(reordered)
    }

    /** 옵션을 지운다. 이미 지운 옵션이면 아무것도 하지 않는다. 고른 카드나 메모가 있으면 막는다. 고정 첫 단계는 도메인이 막는다. */
    fun delete(salesOption: SalesOption, now: LocalDateTime) {
        if (salesOption.deletedAt != null) {
            return
        }
        val salesOptionId = checkNotNull(salesOption.id)
        if ((salesOptionReader.countUsages(salesOption.kind, listOf(salesOptionId))[salesOptionId] ?: 0L) > 0L) {
            throw ConflictException(SalesOptionErrorCode.SALES_OPTION_IN_USE)
        }
        salesOption.delete(now)
        salesOptionRepository.save(salesOption)
    }
}
