package com.ogonggo.core.salesoption.implement

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import org.springframework.stereotype.Component

@Component
class SalesOptionAppender internal constructor(
    private val salesOptionRepository: SalesOptionJpaRepository,
) {

    /**
     * 그 종류의 맨 뒤에 옵션을 더한다. 같은 종류의 지우지 않은 옵션과 이름(앞뒤 공백을 지운 값)이 같으면 막는다.
     * 고정 첫 단계는 시작 값 SQL로만 만들므로 여기서 만드는 옵션은 고정이 아니다.
     */
    fun append(kind: SalesOptionKind, name: String): SalesOption {
        val normalized = SalesOption.normalizeName(name)
        val options = salesOptionRepository.findAllByKindAndDeletedAtIsNullOrderBySortOrderAscIdAsc(kind)
        if (options.any { it.name == normalized }) {
            throw ConflictException(SalesOptionErrorCode.SALES_OPTION_NAME_DUPLICATED)
        }
        val sortOrder = options.maxOfOrNull { it.sortOrder }?.plus(1) ?: 0
        return salesOptionRepository.save(SalesOption(kind, normalized, sortOrder, fixedFirst = false))
    }
}
