package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardStageRequest
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardTableRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCalendarResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardTableResponse
import com.ogonggo.core.saleslead.domain.SalesLeadKind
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
import jakarta.validation.constraints.Size
import java.time.LocalDate
import org.springframework.http.ResponseEntity

private const val FILTER_DESCRIPTION = """
    필터: stageOptionId(칸, 단계 옵션), kind(LEAD 리드·CUSTOMER 고객사), sourceOptionId(리드·고객사의 첫 연락 수단 옵션, 종류 SOURCE), categoryOptionId(카테고리 옵션, 종류 CATEGORY),
    managerUserId(담당 관리자), quarter(`2026-Q4` 모양. 그 분기에 등록됐거나 그 분기 날짜의 메모가 있는 카드),
    keyword(회사명·이름 부분 일치, 대소문자 무시. @ 사람 검색에도 씁니다).
"""

@Tag(name = "관리자 세일즈 보드")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesBoardApi {

    @Operation(
        operationId = "getSalesBoard",
        summary = "세일즈 보드 카드 조회(칸반·목록)",
        description = """
            카드 하나가 리드나 고객사 담당자 한 명입니다. 지우지 않은 리드·고객사를 모두 줍니다.
            칸은 지우지 않은 단계 옵션 전부(옵션 순서, 고정 첫 단계가 맨 앞)이고 리드·고객사 모두 자기 단계 칸에 놓입니다. kind로 구분합니다.
            쪽을 나누지 않고 필터에 맞는 카드를 모두 주며, 칸별 건수와 금액 합을 함께 줍니다.
            $FILTER_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 필터 값이 올바르지 않습니다(quarter 모양 포함).",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getBoard(
        @Positive stageOptionId: Long?,
        kind: SalesLeadKind?,
        @Positive sourceOptionId: Long?,
        @Positive categoryOptionId: Long?,
        @Positive managerUserId: Long?,
        @Parameter(description = "분기. 예: 2026-Q4") quarter: String?,
        @Size(max = 100) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardResponse>>

    @Operation(
        operationId = "moveSalesBoardCard",
        summary = "세일즈 보드 카드 옮기기",
        description = """
            카드를 다른 칸(단계 옵션)으로 옮기고 오늘 날짜의 상태변경 메모를 남깁니다. 리드 단계 변경(PATCH /sales-leads/{salesLeadId}/stage)과 같습니다.
            리드·고객사 모두 같고 구분은 바뀌지 않습니다. 이미 그 칸이면 아무것도 바꾸지 않습니다.
            content는 상태변경 메모에 남길 한 줄이며 비워도 됩니다. 옮긴 뒤의 카드를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "옮기기 성공. 옮긴 뒤의 카드", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 단계 옵션 식별자가 없거나 내용이 길이를 넘었습니다. " +
                    "SALES_OPTION_UNAVAILABLE: 단계 옵션이 없거나 지웠거나 단계(STAGE)가 아닌 옵션입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND: 리드·고객사를 찾을 수 없습니다. 삭제한 행도 같습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun moveCard(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesBoardStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCardResponse>>

    @Operation(
        operationId = "getSalesBoardCalendar",
        summary = "세일즈 보드 캘린더 조회",
        description = """
            from부터 to까지(당일 포함, 62일까지)의 메모(기록·예정·상태변경·딜 변경, type으로 구분)와, 그 기간과 겹치는 광고 기간
            (카드 사람의 광고 계약 상품)을 줍니다. 어느 종류를 보일지는 화면이 정합니다. 예정 메모는 날짜가 오늘보다 앞이면 overdue=true입니다. 칸반과 같은 필터를 받습니다.
            $FILTER_DESCRIPTION
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 날짜가 없거나 to가 from보다 앞이거나 기간이 62일을 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getCalendar(
        from: LocalDate,
        to: LocalDate,
        @Positive stageOptionId: Long?,
        kind: SalesLeadKind?,
        @Positive sourceOptionId: Long?,
        @Positive categoryOptionId: Long?,
        @Positive managerUserId: Long?,
        @Parameter(description = "분기. 예: 2026-Q4") quarter: String?,
        @Size(max = 100) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCalendarResponse>>

    @Operation(
        operationId = "getSalesBoardTable",
        summary = "세일즈 보드 목록 표 문서 조회",
        description = """
            목록 표(노션식)의 팀 공용 표 문서입니다. 운영자가 만든 속성(컬럼) 정의와 뷰 설정(순서·숨김·정렬·필터·폭)을 줍니다.
            저장한 적이 없으면 properties는 빈 배열, view는 빈 객체입니다. 리드·고객사의 값은 카드와 상세의 customFields에 있습니다.
        """,
    )
    fun getTable(): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>>

    @Operation(
        operationId = "replaceSalesBoardTable",
        summary = "세일즈 보드 목록 표 문서 저장",
        description = """
            표 문서를 통째로 바꾸고 저장한 문서를 반환합니다. 마지막 저장이 이깁니다.
            속성을 지우거나 타입을 바꿔도 리드·고객사에 남은 값은 지우지 않습니다. 화면은 정의에 없거나 타입이 맞지 않는 값을 빈 값으로 봅니다.
            속성: id는 c_로 시작하는 42자 이하의 영문·숫자·_·-이고 겹치지 않음, name은 앞뒤 공백을 빼고 1~50자, 50개까지.
            선택지: id는 o_로 시작하는 42자 이하의 영문·숫자·_·-, name은 1~30자, 둘 다 그 속성 안에서 겹치지 않음, 100개까지.
            view는 JSON 객체이고 직렬화한 크기가 64KB 이하여야 합니다.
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
}
