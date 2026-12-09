package com.ogonggo.adminapi.salesdeal.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealBulkDeleteRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealCustomFieldsRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.CreateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.UpdateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealBulkDeleteResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealCustomFieldsResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealListResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealResponse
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

private const val SALES_DEAL_NOT_FOUND_DESCRIPTION = "SALES_DEAL_NOT_FOUND: 딜을 찾을 수 없습니다. 삭제한 딜도 같습니다."
private const val SALES_LEAD_NOT_FOUND_DESCRIPTION =
    "SALES_LEAD_NOT_FOUND: 붙일(고칠 때는 바꾼 뒤의) 리드·고객사가 없거나 지웠습니다."
private const val DEAL_CHANGE_NOTE_DESCRIPTION = """
    그 딜의 리드 타임라인에 오늘 날짜의 딜 변경 메모(DEAL_CHANGE)를 남깁니다. 작성자는 로그인한 관리자이고, 메모에는 그 딜(salesDealId)과 딜 이름(salesDealName)이 붙습니다.
"""
private const val FIELD_RULES_DESCRIPTION = """
    stageId는 딜 단계 선택지(GET /sales-deals/options)의 id여야 하고(아니면 [stageId]), managerUserId는 관리자 회원이어야 하며(아니면 [managerUserId]),
    기간 종료일은 시작일보다 앞일 수 없습니다([periodEndDate]).
"""

@Tag(name = "관리자 세일즈 딜")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesDealApi {

    @Operation(
        operationId = "listSalesDeals",
        summary = "딜 목록 조회",
        description = """
            지우지 않은 딜 전부를 등록 순으로 반환합니다. 쪽을 나누지 않고 거르기·정렬·매출 집계는 화면이 합니다.
            지운 리드·고객사에 붙은 딜은 빠집니다. 딜마다 붙은 리드·고객사의 요약(salesLead)을 싣습니다.
        """,
    )
    @ApiResponses(value = [ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true)])
    fun getSalesDeals(): ResponseEntity<SuccessResponse<AdminSalesDealListResponse>>

    @Operation(
        operationId = "createSalesDeal",
        summary = "딜 만들기",
        description = """
            리드·고객사 행에 딜을 만들고 만든 딜을 반환합니다. salesLeadId와 name이 필수입니다. stageId를 보내지 않으면 맨 앞 단계입니다.
            payment를 보내지 않으면 금액 없음, 결제 완료 아님입니다. customFields는 딜 표 문서의 속성 정의에 맞아야 합니다([customFields.c_type]).
            $FIELD_RULES_DESCRIPTION
            내용이 `딜 '<이름>' 만듦`인 메모를 남깁니다. $DEAL_CHANGE_NOTE_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "만들기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 리드·이름이 없거나 길이를 넘었거나 단계·담당자·기간·결제·사용자 속성 값이 맞지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createSalesDeal(
        @Parameter(hidden = true) adminUserId: Long,
        @Valid request: CreateAdminSalesDealRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>>

    @Operation(
        operationId = "updateSalesDeal",
        summary = "딜 고치기",
        description = """
            보낸 칸만 바꾸고 바꾼 딜을 반환합니다. null을 보낸 칸은 비웁니다. salesLeadId·name·stageId는 비울 수 없습니다.
            payment는 보낸 칸끼리 합칩니다(금액만 보내면 결제 완료·결제일은 그대로). payment.paid는 비울 수 없습니다.
            $FIELD_RULES_DESCRIPTION
            바뀐 칸이 있으면 바뀐 칸을 한 줄씩(`단계: 시작 전 → 완료`) 적은 메모를 남기고, 리드를 바꿨으면 옛 리드와 새 리드 둘 다에 남깁니다.
            $DEAL_CHANGE_NOTE_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "고치기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 비울 수 없는 칸을 비웠거나 길이를 넘었거나 단계·담당자·기간·결제 값이 맞지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$SALES_DEAL_NOT_FOUND_DESCRIPTION $SALES_LEAD_NOT_FOUND_DESCRIPTION",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun updateSalesDeal(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesDealId: Long,
        @Valid request: UpdateAdminSalesDealRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>>

    @Operation(
        operationId = "deleteSalesDeal",
        summary = "딜 지우기",
        description = """
            소프트 삭제하고 내용이 `딜 '<이름>' 지움`인 메모를 남깁니다. $DEAL_CHANGE_NOTE_DESCRIPTION
            이미 지운 딜을 다시 지우면 메모 없이 성공합니다. 딜을 붙인 타임라인 메모는 지우지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "지우기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_DEAL_NOT_FOUND: 처음부터 없던 딜입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesDeal(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesDealId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "deleteSalesDeals",
        summary = "딜 여러 건 지우기",
        description = """
            고른 딜을 한 트랜잭션에서 한 건 지우기와 같이 지우고 딜마다 메모를 남깁니다.
            없거나 이미 지운 식별자는 거절하지 않고 건너뛰어 skippedCount에 셉니다. 같은 식별자는 한 번만 셉니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "지우기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: salesDealIds가 비었거나 500개를 넘었거나 양수가 아닌 값이 있습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesDeals(
        @Parameter(hidden = true) adminUserId: Long,
        @Valid request: AdminSalesDealBulkDeleteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealBulkDeleteResponse>>

    @Operation(
        operationId = "updateSalesDealCustomFields",
        summary = "딜 사용자 속성 값 합치기",
        description = """
            딜 표에서 운영자가 만든 속성의 값을 바꿉니다. 보낸 키만 합치고, null은 그 키를 지우며, 보내지 않은 키는 그대로입니다.
            값은 딜 표 문서(GET /sales-deals/table)의 속성 정의에 맞아야 합니다. 하나라도 맞지 않으면 아무것도 바꾸지 않습니다.
            바뀐 값이 있으면 딜 변경 메모를 남깁니다. 합친 뒤의 값 전부를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "합치기 성공. 합친 뒤의 값 전부", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: values가 없거나, 표 문서에 없는 속성이거나, 값이 속성 타입에 맞지 않습니다. " +
                    "message가 [values.c_type]처럼 키를 알립니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$SALES_DEAL_NOT_FOUND_DESCRIPTION SALES_LEAD_NOT_FOUND: 딜이 붙은 리드·고객사를 지웠습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun updateCustomFields(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesDealId: Long,
        @Valid request: AdminSalesDealCustomFieldsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealCustomFieldsResponse>>
}
