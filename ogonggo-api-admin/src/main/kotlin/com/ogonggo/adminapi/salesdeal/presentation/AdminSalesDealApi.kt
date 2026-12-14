package com.ogonggo.adminapi.salesdeal.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardTableRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardTableResponse
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealBulkDeleteRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealContractLinkRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealCustomFieldsRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealImportRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealOptionsRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.CreateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.UpdateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealBulkDeleteResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealCustomFieldsResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealImportResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealListResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealOptionsResponse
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

private const val CONTRACT_NOTE_DESCRIPTION = """
    연결·해제는 바뀐 칸을 적은 딜 변경 메모(`광고 계약: 없음 → #12 회사명 · 계약 이름`)로 남깁니다. 작성자는 로그인한 관리자입니다.
"""

@Tag(name = "관리자 세일즈 딜")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesDealApi {

    @Operation(
        operationId = "listSalesDeals",
        summary = "딜 목록 조회",
        description = """
            지우지 않은 딜 전부를 등록 순으로 반환합니다. 쪽을 나누지 않고 거르기·정렬·매출 집계는 화면이 합니다.
            지운 리드·고객사에 붙은 딜은 빠집니다. 딜마다 붙은 리드·고객사의 요약(salesLead)과 연결한 광고 계약의 요약(advertisementContract)을 싣습니다.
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
        operationId = "replaceSalesDealAdvertisementContract",
        summary = "딜에 광고 계약 연결",
        description = """
            딜에 기존 광고 계약을 연결하고 연결한 딜을 반환합니다. 딜 하나에 계약 하나이고, 계약 하나는 지우지 않은 딜 하나에만 붙습니다.
            같은 계약을 다시 연결하면 바꾸지 않고 성공합니다. 다른 계약이 붙은 딜은 연결을 먼저 해제해야 합니다(409).
            지운 딜에 붙었던 계약은 다시 연결할 수 있습니다.
            $CONTRACT_NOTE_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "연결 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: advertisementContractId가 없거나 양수가 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$SALES_DEAL_NOT_FOUND_DESCRIPTION SALES_LEAD_NOT_FOUND: 딜이 붙은 리드·고객사를 지웠습니다. " +
                    "ADVERTISEMENT_CONTRACT_NOT_FOUND: 광고 계약을 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL: 다른 딜에 연결된 광고 계약입니다. " +
                    "SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED: 이미 다른 광고 계약이 연결된 딜입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun linkAdvertisementContract(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesDealId: Long,
        @Valid request: AdminSalesDealContractLinkRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>>

    @Operation(
        operationId = "deleteSalesDealAdvertisementContract",
        summary = "딜의 광고 계약 연결 해제",
        description = """
            딜의 광고 계약 연결을 풉니다. 계약은 그대로 남고 다른 딜에 연결할 수 있습니다. 연결이 없어도 메모 없이 성공합니다.
            $CONTRACT_NOTE_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "해제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "$SALES_DEAL_NOT_FOUND_DESCRIPTION SALES_LEAD_NOT_FOUND: 딜이 붙은 리드·고객사를 지웠습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun unlinkAdvertisementContract(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesDealId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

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

    @Operation(
        operationId = "getSalesDealOptions",
        summary = "딜 단계 선택지 조회",
        description = """
            딜 단계 선택지 목록을 보이는 순서로 반환합니다. 맨 앞 단계가 새 딜의 기본 단계입니다.
            excludeFromUnpaid는 미결제 금액에서 뺄 단계(Drop·Fail처럼 매출이 되지 않을 딜)입니다. 저장한 적이 없으면 시작 값 8개입니다.
        """,
    )
    @ApiResponses(value = [ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true)])
    fun getOptions(): ResponseEntity<SuccessResponse<AdminSalesDealOptionsResponse>>

    @Operation(
        operationId = "replaceSalesDealOptions",
        summary = "딜 단계 선택지 저장",
        description = """
            단계 목록 전체를 받아 통째로 바꾸고 저장한 목록을 반환합니다. 순서가 곧 보이는 순서입니다.
            id는 화면이 정하는 1~40자 글자이고 겹치지 않으며, 이름은 앞뒤 공백을 지운 1~30자로 겹치지 않습니다. 비울 수 없고 50개까지입니다.
            지우지 않은 딜이 쓰는 단계를 빼면 아무것도 바꾸지 않고 400 SALES_DEAL_STAGE_IN_USE입니다. 이름을 바꿔도 딜은 그대로입니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "저장 성공. 저장한 목록", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 목록이 비었거나 id·이름이 규칙에 맞지 않습니다. message가 [stages[0].name]처럼 칸을 알립니다. " +
                    "SALES_DEAL_STAGE_IN_USE: 쓰는 딜이 있는 단계를 뺐습니다. 그 딜의 단계를 먼저 바꿔야 합니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceOptions(
        @Valid request: AdminSalesDealOptionsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealOptionsResponse>>

    @Operation(
        operationId = "getSalesDealTable",
        summary = "딜 표 문서 조회",
        description = """
            딜 표(노션식)의 팀 공용 표 문서입니다. 운영자가 만든 속성 정의와 뷰 설정을 반환합니다. 저장한 적이 없으면 빈 문서입니다.
            모양과 규칙은 세일즈 보드 목록 표 문서(GET /sales-board/table)와 같고, 속성 값은 딜의 customFields에 있습니다.
        """,
    )
    @ApiResponses(value = [ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true)])
    fun getTable(): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>>

    @Operation(
        operationId = "replaceSalesDealTable",
        summary = "딜 표 문서 저장",
        description = """
            딜 표 문서를 통째로 바꾸고 저장한 문서를 반환합니다. 마지막 저장이 이깁니다. 규칙은 세일즈 보드 목록 표 문서와 같습니다.
            속성을 지우거나 타입을 바꿔도 딜에 남은 값은 지우지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "저장 성공. 저장한 문서", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 속성·선택지·뷰 설정이 규칙에 맞지 않습니다. message가 [properties[0].name]처럼 칸을 알립니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceTable(
        @Valid request: AdminSalesBoardTableRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>>

    @Operation(
        operationId = "importSalesDeals",
        summary = "딜 CSV 가져오기",
        description = """
            옛 세일즈 대시보드의 딜을 한꺼번에 넣습니다. 화면이 CSV를 읽어 행마다 만들기 본문과 같은 모양으로 보냅니다. 2,000행까지입니다.
            행마다 만들기와 같은 검사를 하고, 한 행이라도 틀리면 아무것도 만들지 않고 400으로 알립니다. 없거나 지운 리드도 그 행의 문제입니다.
            단계·담당자·기간·리드·사용자 속성 문제는 message에 행 순서대로 [rows[3].stageId] 처럼 한 줄씩(줄바꿈) 모두 담습니다.
            길이·필수 칸 같은 형식 문제는 다른 400처럼 칸 이름 순으로 쉼표로 잇습니다.
            legacyId가 지우지 않은 딜에 이미 있거나 앞 행과 겹치는 행은 건너뛰고 skippedLegacyIds에 담습니다. 딜 변경 메모는 남기지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "가져오기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 행이 없거나 2,000행을 넘었거나 잘못된 행이 있습니다. message가 [rows[0].salesLeadId] 처럼 행과 칸을 알립니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun importDeals(
        @Valid request: AdminSalesDealImportRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealImportResponse>>
}
