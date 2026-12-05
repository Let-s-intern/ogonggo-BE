package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardStageRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCalendarResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardResponse
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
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
    필터: stage(칸), targetType(SALES_LEAD 리드·CUSTOMER 고객사), source(화면의 컨택 채널, 리드·고객사 출처),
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
            카드 하나가 리드나 고객사 담당자 한 명입니다. 지우지 않고 고객사로 보내지 않은 리드와 지우지 않은 고객사를 모두 줍니다.
            칸은 고객사 단계 6개이고 리드는 늘 컨택 시작 칸입니다. 쪽을 나누지 않고 필터에 맞는 카드를 모두 주며, 칸별 건수와 금액 합을 함께 줍니다.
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
        stage: CustomerStage?,
        targetType: SalesTimelineNoteTargetType?,
        source: CustomerSource?,
        @Positive managerUserId: Long?,
        @Parameter(description = "분기. 예: 2026-Q4") quarter: String?,
        @Size(max = 100) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardResponse>>

    @Operation(
        operationId = "moveSalesBoardCard",
        summary = "세일즈 보드 카드 옮기기",
        description = """
            카드를 다른 칸으로 옮깁니다. 고객사는 단계를 바꾸고 오늘 날짜의 상태변경 메모를 남깁니다. 이미 그 칸이면 아무것도 바꾸지 않습니다.
            리드를 컨택 시작이 아닌 칸으로 옮기면 리드를 고객사로 보낸 뒤(타임라인 메모·회원 연결 이동) 그 단계로 바꿉니다. 이때 응답은 새 고객사 카드입니다.
            리드를 컨택 시작 칸으로 옮기면 아무것도 바꾸지 않습니다. content는 상태변경 메모에 남길 한 줄이며 비워도 됩니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "옮기기 성공. 옮긴 뒤의 카드", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 칸이 없거나 내용이 길이를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND / CUSTOMER_NOT_FOUND: 리드(고객사로 보낸 리드 포함)나 고객사를 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun moveCard(
        @Parameter(hidden = true) adminUserId: Long,
        targetType: SalesTimelineNoteTargetType,
        @Positive targetId: Long,
        @Valid request: AdminSalesBoardStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCardResponse>>

    @Operation(
        operationId = "getSalesBoardCalendar",
        summary = "세일즈 보드 캘린더 조회",
        description = """
            from부터 to까지(당일 포함, 62일까지)의 예정·상태변경 메모와, 그 기간과 겹치는 광고 기간(카드 사람의 광고 계약 상품)을 줍니다.
            예정 메모는 날짜가 오늘보다 앞이면 overdue=true입니다. 칸반과 같은 필터를 받습니다.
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
        stage: CustomerStage?,
        targetType: SalesTimelineNoteTargetType?,
        source: CustomerSource?,
        @Positive managerUserId: Long?,
        @Parameter(description = "분기. 예: 2026-Q4") quarter: String?,
        @Size(max = 100) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCalendarResponse>>
}
