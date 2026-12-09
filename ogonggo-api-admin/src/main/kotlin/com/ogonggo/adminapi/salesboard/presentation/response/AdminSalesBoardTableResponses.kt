package com.ogonggo.adminapi.salesboard.presentation.response

import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardTableResult
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import io.swagger.v3.oas.annotations.media.Schema

data class AdminSalesBoardTableResponse(
    @Schema(description = "운영자가 만든 속성(컬럼) 정의. 화면 순서대로입니다. 저장한 적이 없으면 빈 배열입니다.")
    val properties: List<AdminSalesBoardTablePropertyResponse>,
    @Schema(description = "팀 공용 뷰 설정. 저장한 그대로 줍니다. 저장한 적이 없으면 빈 객체입니다.")
    val view: Map<String, Any?>,
) {
    companion object {
        fun from(result: AdminSalesBoardTableResult) = AdminSalesBoardTableResponse(
            properties = result.properties.map(AdminSalesBoardTablePropertyResponse::from),
            view = result.view,
        )
    }
}

data class AdminSalesBoardTablePropertyResponse(
    @Schema(description = "속성 id. 리드·고객사의 customFields 키입니다.")
    val id: String,
    val name: String,
    val type: SalesBoardTablePropertyType,
    @Schema(description = "선택지. SELECT·MULTI_SELECT 값은 선택지 id입니다.")
    val options: List<AdminSalesBoardTablePropertyOptionResponse>,
) {
    companion object {
        fun from(property: SalesBoardTableProperty) = AdminSalesBoardTablePropertyResponse(
            id = property.id,
            name = property.name,
            type = property.type,
            options = property.options.map(AdminSalesBoardTablePropertyOptionResponse::from),
        )
    }
}

data class AdminSalesBoardTablePropertyOptionResponse(
    val id: String,
    val name: String,
) {
    companion object {
        fun from(option: SalesBoardTablePropertyOption) = AdminSalesBoardTablePropertyOptionResponse(option.id, option.name)
    }
}
