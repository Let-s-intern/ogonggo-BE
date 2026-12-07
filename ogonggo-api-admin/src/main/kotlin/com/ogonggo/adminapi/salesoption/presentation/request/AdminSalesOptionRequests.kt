package com.ogonggo.adminapi.salesoption.presentation.request

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/** 한 종류의 옵션은 몇 개뿐이라 순서 변경 목록의 상한은 넉넉히 둔다. */
private const val MAX_REORDER_IDS = 100

data class CreateAdminSalesOptionRequest(
    @field:NotNull
    val kind: SalesOptionKind?,
    @Schema(description = "옵션 이름. 앞뒤 공백을 지워 저장합니다.")
    @field:NotBlank
    @field:Size(max = SalesOption.MAX_NAME_LENGTH)
    val name: String,
)

data class UpdateAdminSalesOptionRequest(
    @Schema(description = "새 이름. 앞뒤 공백을 지워 저장합니다.")
    @field:NotBlank
    @field:Size(max = SalesOption.MAX_NAME_LENGTH)
    val name: String,
)

data class ReplaceAdminSalesOptionOrderRequest(
    @field:NotNull
    val kind: SalesOptionKind?,
    @Schema(description = "그 종류의 지우지 않은 옵션 식별자 전부를 새 순서대로 한 번씩 담습니다. 고정 첫 단계가 있으면 맨 앞이어야 합니다.")
    @field:Size(min = 1, max = MAX_REORDER_IDS)
    val salesOptionIds: List<Long?>,
) {
    /** 배열 요소의 제약은 Bean Validation으로 선언할 수 없어 여기서 확인한다. 요소에 null이 와도 500이 되지 않게 한다. */
    fun toSalesOptionIds(): List<Long> = salesOptionIds.map { id ->
        id?.takeIf { it > 0 } ?: throw InvalidRequestFieldException("salesOptionIds", "옵션 식별자는 양수여야 합니다.")
    }
}
