package com.ogonggo.adminapi.salesboard.presentation.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

/** 카드를 옮길 칸(단계 옵션)과 상태변경 메모에 남길 한 줄. */
data class AdminSalesBoardStageRequest(
    @Schema(description = "옮길 칸의 단계 옵션 식별자(sales_option.id, 종류 STAGE)")
    @field:NotNull
    @field:Positive
    val stageOptionId: Long?,
    @Schema(description = "상태변경 메모에 남길 내용. 비워도 됩니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun contentOrNull(): String? = content?.trim()?.takeIf { it.isNotEmpty() }

    fun requiredStageOptionId(): Long = checkNotNull(stageOptionId) { "검증을 거친 단계 옵션 식별자가 없습니다." }
}
