package com.ogonggo.adminapi.salesoption.business

import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind

data class AdminSalesOptionResult(
    val id: Long,
    val kind: SalesOptionKind,
    val name: String,
    val sortOrder: Int,
    val fixedFirst: Boolean,
    val usageCount: Long,
) {
    companion object {
        internal fun from(salesOption: SalesOption, usageCount: Long): AdminSalesOptionResult = AdminSalesOptionResult(
            id = checkNotNull(salesOption.id),
            kind = salesOption.kind,
            name = salesOption.name,
            sortOrder = salesOption.sortOrder,
            fixedFirst = salesOption.fixedFirst,
            usageCount = usageCount,
        )
    }
}

/** 리드·고객사 행이나 메모가 고른 세일즈 옵션의 식별자와 지금 이름. 리드 목록·상세, 타임라인 메모, 세일즈 보드가 같이 쓴다. */
data class AdminSalesOptionRefResult(
    val id: Long,
    val name: String,
)

/**
 * 지우지 않은 세일즈 옵션을 식별자로 찾는 표. 요청마다 [com.ogonggo.core.salesoption.implement.SalesOptionReader.readAll]로
 * 한 번 읽어 만들고, 단계·출처·연락 수단·메모 채널 식별자를 { id, name }으로 바꾼다.
 * 쓰는 옵션은 지울 수 없어 늘 있다. 그래도 찾지 못하면 이름 자리에 `알 수 없는 <종류>`(예: 알 수 없는 단계)를 둔다.
 */
class AdminSalesOptionNames(options: List<SalesOption>) {
    private val optionsById = options.associateBy { checkNotNull(it.id) }

    fun ref(kind: SalesOptionKind, salesOptionId: Long): AdminSalesOptionRefResult =
        AdminSalesOptionRefResult(salesOptionId, optionsById[salesOptionId]?.name ?: unknownName(kind))

    fun refOrNull(kind: SalesOptionKind, salesOptionId: Long?): AdminSalesOptionRefResult? =
        salesOptionId?.let { ref(kind, it) }

    /** 옵션 순서대로 준다. 찾지 못한 식별자는 뒤에 식별자 순으로 둔다. */
    fun refs(kind: SalesOptionKind, salesOptionIds: Collection<Long>): List<AdminSalesOptionRefResult> =
        salesOptionIds.distinct()
            .sortedWith(compareBy({ optionsById[it]?.sortOrder ?: Int.MAX_VALUE }, { it }))
            .map { ref(kind, it) }

    companion object {
        fun unknownName(kind: SalesOptionKind): String = "알 수 없는 ${kind.desc}"
    }
}
