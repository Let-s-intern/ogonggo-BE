package com.ogonggo.adminapi.salesboard.presentation.request

import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/**
 * 세일즈 보드 목록 표의 팀 공용 표 문서. 통째로 바꾼다.
 * 이름 길이(앞뒤 공백 제외)·겹침과 뷰 설정 크기는 core가 본다([SalesBoardTable.validate]).
 */
data class AdminSalesBoardTableRequest(
    @Schema(description = "운영자가 만든 속성(컬럼) 정의. 화면 순서대로이며 50개까지입니다.")
    @field:Size(max = SalesBoardTable.MAX_PROPERTY_COUNT)
    @field:Valid
    val properties: List<AdminSalesBoardTablePropertyRequest>,
    @Schema(
        description = "팀 공용 뷰 설정(컬럼 순서·숨김·정렬·필터·폭). 서버는 모양을 정하지 않고 JSON 객체인지와 " +
            "직렬화한 크기(64KB 이하)만 봅니다.",
    )
    val view: Map<String, Any?>,
) {
    fun toProperties(): List<SalesBoardTableProperty> = properties.map(AdminSalesBoardTablePropertyRequest::toProperty)
}

data class AdminSalesBoardTablePropertyRequest(
    @Schema(description = "속성 id. 화면이 정합니다. c_로 시작하는 42자 이하의 영문·숫자·_·-이고 문서 안에서 겹치지 않습니다.")
    @field:Pattern(regexp = SalesBoardTable.PROPERTY_ID_REGEXP)
    val id: String,
    @Schema(description = "속성 이름. 앞뒤 공백을 빼고 1~50자이며 앞뒤 공백을 지워 저장합니다.")
    val name: String,
    val type: SalesBoardTablePropertyType,
    @Schema(description = "선택지. SELECT·MULTI_SELECT에서만 쓰지만 다른 타입이어도 그대로 저장합니다. 100개까지입니다.")
    @field:Size(max = SalesBoardTable.MAX_OPTION_COUNT)
    @field:Valid
    val options: List<AdminSalesBoardTablePropertyOptionRequest> = emptyList(),
) {
    fun toProperty() = SalesBoardTableProperty(id, name, type, options.map { SalesBoardTablePropertyOption(it.id, it.name) })
}

data class AdminSalesBoardTablePropertyOptionRequest(
    @Schema(description = "선택지 id. 화면이 정합니다. o_로 시작하는 42자 이하의 영문·숫자·_·-이고 그 속성 안에서 겹치지 않습니다.")
    @field:Pattern(regexp = SalesBoardTable.OPTION_ID_REGEXP)
    val id: String,
    @Schema(description = "선택지 이름. 앞뒤 공백을 빼고 1~30자이고 그 속성 안에서 겹치지 않습니다.")
    val name: String,
)
