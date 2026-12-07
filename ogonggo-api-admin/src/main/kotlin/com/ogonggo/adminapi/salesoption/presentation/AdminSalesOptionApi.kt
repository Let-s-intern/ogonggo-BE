package com.ogonggo.adminapi.salesoption.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesoption.presentation.request.CreateAdminSalesOptionRequest
import com.ogonggo.adminapi.salesoption.presentation.request.ReplaceAdminSalesOptionOrderRequest
import com.ogonggo.adminapi.salesoption.presentation.request.UpdateAdminSalesOptionRequest
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionListResponse
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionResponse
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import org.springframework.http.ResponseEntity

private const val SALES_OPTION_NOT_FOUND_DESCRIPTION = "SALES_OPTION_NOT_FOUND: 옵션을 찾을 수 없습니다. 지운 옵션도 같습니다."
private const val SALES_OPTION_NAME_DUPLICATED_DESCRIPTION =
    "SALES_OPTION_NAME_DUPLICATED: 같은 종류에 같은 이름(앞뒤 공백을 지운 값)의 옵션이 있습니다. 지운 옵션의 이름은 다시 쓸 수 있습니다."

@Tag(name = "관리자 세일즈 옵션")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesOptionApi {

    @Operation(
        operationId = "listSalesOptions",
        summary = "세일즈 옵션 목록 조회",
        description = """
            세일즈의 단계(STAGE)·첫 연락 수단(SOURCE)·메모 채널(NOTE_CHANNEL)·추가 연락수단(CONTACT_CHANNEL)·카테고리(CATEGORY) 선택지를 반환합니다. 지운 옵션은 없습니다.
            kind를 주면 그 종류만, 빼면 모든 종류를 줍니다. 순서는 종류 정의 순서, 그 안에서 sortOrder 순입니다.
            usageCount는 그 옵션을 고른 리드·고객사 행, 타임라인 메모 또는 추가 연락수단 줄의 수이며 0보다 크면 지울 수 없습니다.
            fixedFirst는 고정 첫 단계(시작 전)로, 이름은 바꿀 수 있지만 지우거나 다른 자리로 옮길 수 없습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: kind가 정의된 값이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getSalesOptions(
        @Parameter(description = "옵션 종류. 빼면 모든 종류") kind: SalesOptionKind?,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionListResponse>>

    @Operation(
        operationId = "createSalesOption",
        summary = "세일즈 옵션 추가",
        description = "그 종류의 맨 뒤에 옵션을 더하고 추가한 옵션을 반환합니다. 새 옵션의 usageCount는 0입니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "추가 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: kind가 없거나 이름이 비었거나 30자를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = SALES_OPTION_NAME_DUPLICATED_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createSalesOption(
        @Valid request: CreateAdminSalesOptionRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionResponse>>

    @Operation(
        operationId = "updateSalesOption",
        summary = "세일즈 옵션 이름 수정",
        description = "이름만 바꾸고 바뀐 옵션을 반환합니다. 고정 첫 단계(시작 전)도 이름은 바꿀 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 이름이 비었거나 30자를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_OPTION_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = SALES_OPTION_NAME_DUPLICATED_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun updateSalesOption(
        @Positive salesOptionId: Long,
        @Valid request: UpdateAdminSalesOptionRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionResponse>>

    @Operation(
        operationId = "replaceSalesOptionOrder",
        summary = "세일즈 옵션 순서 변경",
        description = """
            한 종류의 순서를 통째로 바꿉니다. salesOptionIds에 그 종류의 지우지 않은 옵션 전부를 새 순서대로 한 번씩 담습니다.
            고정 첫 단계(시작 전)는 늘 맨 앞이어야 합니다. 같은 요청을 반복해도 결과가 같습니다. 그 종류의 옵션을 새 순서로 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = """
                    BAD_REQUEST: kind가 없거나 salesOptionIds가 비었거나 양수가 아닌 값이 있습니다.
                    SALES_OPTION_ORDER_MISMATCH: 그 종류의 옵션 중 빠지거나, 다른 종류이거나, 겹치는 식별자가 있습니다.
                    SALES_OPTION_FIXED_FIRST: 고정 첫 단계가 맨 앞이 아닙니다.
                """,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_OPTION_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceSalesOptionOrder(
        @Valid request: ReplaceAdminSalesOptionOrderRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionListResponse>>

    @Operation(
        operationId = "deleteSalesOption",
        summary = "세일즈 옵션 삭제",
        description = """
            소프트 삭제합니다. 이미 지운 옵션을 다시 지워도 성공합니다. 지운 옵션의 이름은 같은 종류에서 다시 쓸 수 있습니다.
            usageCount가 0보다 크면 지우지 않습니다. 고정 첫 단계(시작 전)는 지울 수 없습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "SALES_OPTION_FIXED_FIRST: 고정 첫 단계는 지울 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "SALES_OPTION_NOT_FOUND: 옵션을 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "SALES_OPTION_IN_USE: 이 옵션을 고른 리드·고객사 행이나 타임라인 메모, 추가 연락수단 줄이 있습니다. 쓰는 수는 목록의 usageCount로 봅니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesOption(
        @Positive salesOptionId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>
}
