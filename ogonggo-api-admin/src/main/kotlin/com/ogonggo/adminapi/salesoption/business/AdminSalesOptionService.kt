package com.ogonggo.adminapi.salesoption.business

import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionAppender
import com.ogonggo.core.salesoption.implement.SalesOptionManager
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import java.time.Clock
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminSalesOptionService(
    private val salesOptionReader: SalesOptionReader,
    private val salesOptionAppender: SalesOptionAppender,
    private val salesOptionManager: SalesOptionManager,
    private val clock: Clock,
) {

    /** 지우지 않은 옵션을 종류 정의 순서, 그 안에서 정렬 순서로 준다. [kind]를 주면 그 종류만 준다. */
    fun getSalesOptions(kind: SalesOptionKind?): List<AdminSalesOptionResult> =
        withUsageCounts(if (kind == null) salesOptionReader.readAll() else salesOptionReader.readAll(kind))

    /** 그 종류의 맨 뒤에 옵션을 더한다. 새 옵션은 아무도 고르지 않았으므로 쓰는 수가 0이다. */
    @Transactional
    fun createSalesOption(kind: SalesOptionKind, name: String): AdminSalesOptionResult =
        AdminSalesOptionResult.from(salesOptionAppender.append(kind, name), usageCount = 0L)

    @Transactional
    fun renameSalesOption(salesOptionId: Long, name: String): AdminSalesOptionResult {
        val salesOption = salesOptionReader.read(salesOptionId)
        salesOptionManager.rename(salesOption, name)
        return withUsageCounts(listOf(salesOption)).single()
    }

    /** 없거나 지운 옵션이 섞여 있으면 404다. 그 밖에 그 종류의 옵션 전부가 아니면 순서 불일치다. */
    @Transactional
    fun replaceSalesOptionOrder(kind: SalesOptionKind, salesOptionIds: List<Long>): List<AdminSalesOptionResult> {
        salesOptionIds.forEach(salesOptionReader::read)
        return withUsageCounts(salesOptionManager.reorder(kind, salesOptionIds))
    }

    /** 이미 지운 옵션이어도 성공한다. 처음부터 없던 옵션만 404다. */
    @Transactional
    fun deleteSalesOption(salesOptionId: Long) {
        salesOptionManager.delete(salesOptionReader.readForDelete(salesOptionId), LocalDateTime.now(clock))
    }

    private fun withUsageCounts(salesOptions: List<SalesOption>): List<AdminSalesOptionResult> {
        val usageCounts = salesOptions.groupBy { it.kind }
            .flatMap { (kind, options) -> salesOptionReader.countUsages(kind, options.map { checkNotNull(it.id) }).entries }
            .associate { it.key to it.value }
        return salesOptions.map { AdminSalesOptionResult.from(it, usageCounts.getValue(checkNotNull(it.id))) }
    }
}
