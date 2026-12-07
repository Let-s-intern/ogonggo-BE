package com.ogonggo.adminapi.salesoption.presentation.response

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionResult
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import io.swagger.v3.oas.annotations.media.Schema

data class AdminSalesOptionListResponse(
    val items: List<AdminSalesOptionResponse>,
) {
    companion object {
        internal fun from(results: List<AdminSalesOptionResult>): AdminSalesOptionListResponse =
            AdminSalesOptionListResponse(items = results.map(AdminSalesOptionResponse::from))
    }
}

data class AdminSalesOptionResponse(
    val id: Long,
    val kind: SalesOptionKind,
    val name: String,
    @Schema(description = "같은 종류 안 정렬 순서. 작을수록 앞입니다.")
    val sortOrder: Int,
    @Schema(description = "고정 첫 단계(시작 전)면 true. 이름은 바꿀 수 있지만 지우거나 옮길 수 없습니다.")
    val fixedFirst: Boolean,
    @Schema(description = "이 옵션을 고른 리드·고객사 행 또는 타임라인 메모의 수. 0보다 크면 지울 수 없습니다.")
    val usageCount: Long,
) {
    companion object {
        internal fun from(result: AdminSalesOptionResult): AdminSalesOptionResponse = AdminSalesOptionResponse(
            id = result.id,
            kind = result.kind,
            name = result.name,
            sortOrder = result.sortOrder,
            fixedFirst = result.fixedFirst,
            usageCount = result.usageCount,
        )
    }
}
