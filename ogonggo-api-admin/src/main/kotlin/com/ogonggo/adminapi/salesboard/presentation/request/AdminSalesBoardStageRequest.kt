package com.ogonggo.adminapi.salesboard.presentation.request

import com.ogonggo.core.customer.domain.CustomerStage
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Size

/** 카드를 옮길 칸과 상태변경 메모에 남길 한 줄. */
data class AdminSalesBoardStageRequest(
    @Schema(description = "옮길 칸(고객사 단계)")
    val stage: CustomerStage,
    @Schema(description = "상태변경 메모에 남길 내용. 비워도 됩니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun contentOrNull(): String? = content?.trim()?.takeIf { it.isNotEmpty() }
}
