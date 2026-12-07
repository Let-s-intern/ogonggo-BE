package com.ogonggo.adminapi.salesoption.presentation.response

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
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

/** 리드·고객사 행이나 메모가 고른 세일즈 옵션. 단계·출처·연락 수단·메모 채널이 같은 모양이다. */
data class AdminSalesOptionRefResponse(
    @Schema(description = "세일즈 옵션 식별자(sales_option.id)")
    val id: Long,
    @Schema(description = "옵션의 지금 이름")
    val name: String,
) {
    companion object {
        fun from(result: AdminSalesOptionRefResult): AdminSalesOptionRefResponse =
            AdminSalesOptionRefResponse(id = result.id, name = result.name)
    }
}
