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
