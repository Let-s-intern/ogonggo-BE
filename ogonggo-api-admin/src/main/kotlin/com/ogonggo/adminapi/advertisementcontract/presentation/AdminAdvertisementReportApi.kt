package com.ogonggo.adminapi.advertisementcontract.presentation

import com.ogonggo.adminapi.advertisementcontract.presentation.request.ChangeAdminAdvertisementReportSettingsRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.ReplaceAdminAdvertisementReportInsightsRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementReportInsightResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementReportResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementReportSettingsResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementReportTotalResponse
import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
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
import java.time.LocalDate

private const val NOT_FOUND =
    "ADVERTISEMENT_CONTRACT_NOT_FOUND: 광고 계약을 찾을 수 없습니다. ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND: 계약에 붙은 상품이 아닙니다."
private const val BAD_REQUEST = "BAD_REQUEST: Path ID나 날짜 형식이 올바르지 않습니다. REPORT_PERIOD_INVALID: 조회 기간이 집계 기간 밖이거나 from이 to보다 늦습니다."
private const val NOT_AVAILABLE = "REPORT_NOT_AVAILABLE: 기간이 없거나 오공고 화면에 노출하지 않는 채널 상품이라 리포트가 없습니다."

@Tag(name = "관리자 광고 성과 리포트")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminAdvertisementReportApi {

    @Operation(
        operationId = "getAdvertisementContractProductReport",
        summary = "광고 상품 리포트 조회",
        description = """
            계약에 붙은 상품 하나의 성과 리포트입니다. 기업 회원이 보는 리포트와 같은 숫자입니다.
            summary·daily·exposures는 이 상품의 노출로 들어온 이벤트만 센 상품 몫이고, targets는 계약 대상 공고의 전체 숫자입니다.
            from·to(yyyy-MM-dd, 포함)는 집계 기간 안으로 자르며 비우면 집계 기간 전체(오늘이 그 안이면 오늘까지)입니다. 집계 기간은 운영자가 정한 기간(settings.reportStartDate~reportEndDate)이고 없으면 상품 기간입니다. 광고 구좌 숫자(summary, daily, exposures, audience, CSV)는 그중 상품 기간 안의 날만 세고, 공고 전체(targets)는 from~to 전체를 셉니다. 배너 상품은 스크롤 깊이·체류 시간이 null입니다.
            daily의 reach는 그날 광고를 본 서로 다른 사람 수이고 원본 보관 기간(365일)보다 앞날은 null입니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "404", description = NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "409", description = NOT_AVAILABLE, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun getReport(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
        @Parameter(description = "조회 시작일(포함). 비우면 상품 시작일") from: LocalDate?,
        @Parameter(description = "조회 종료일(포함). 비우면 상품 종료일과 오늘 중 이른 날") to: LocalDate?,
    ): ResponseEntity<SuccessResponse<AdminAdvertisementReportResponse>>

    @Operation(
        operationId = "replaceAdvertisementReportInsights",
        summary = "광고 상품 리포트 인사이트 저장",
        description = """
            계약 상품 하나의 인사이트(제목·본문)를 통째로 바꿉니다. 목록 순서가 보이는 순서이고 빈 목록이면 모두 걷어냅니다.
            published가 true이면 기업 회원의 리포트에 보내고, false이면 운영자만 보는 임시 저장입니다(이미 보낸 것도 숨겨집니다).
            인사이트는 최대 6개, 제목 60자·본문 500자까지입니다. 운영자는 리포트 조회 응답의 insights로 임시 저장까지 읽습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "저장 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: Path ID가 양수가 아니거나 인사이트가 6개를 넘고 제목·본문이 비었거나 너무 깁니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "404", description = NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun replaceInsights(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
        @Valid request: ReplaceAdminAdvertisementReportInsightsRequest,
    ): ResponseEntity<SuccessResponse<List<AdminAdvertisementReportInsightResponse>>>

    @Operation(
        operationId = "changeAdvertisementReportSettings",
        summary = "광고 상품 리포트 노출 설정·집계 기간 저장",
        description = """
            계약 상품 하나의 비즈니스 리포트, CSV로 내려받기, PDF로 저장하기 노출과 리포트 집계 기간을 정합니다. 노출은 기본이 모두 켜짐입니다.
            businessReportVisible이 false이면 csvDownloadVisible, pdfDownloadVisible을 무엇으로 보내든 서버가 둘 다 false로 저장하고 응답도 false입니다.
            다시 켜도 끄기 전의 CSV, PDF 값을 기억하지 않고 보낸 값을 따릅니다.
            비즈니스 리포트가 꺼진 상품은 사용자 API가 리포트·합계·진행 중 광고·CSV에서 거릅니다. CSV, PDF 설정은 버튼 노출 설정이고 서버의 CSV 접근을 막지 않습니다.
            어드민의 리포트, CSV는 이 노출 설정과 무관하게 열립니다.
            집계 기간(reportStartDate~reportEndDate)은 어드민과 기업 회원의 상품 리포트, 진행 중 광고, 계약 전체 합계가 세는 기간입니다.
            둘 다 비우면 상품 기간입니다. 상품 기간 밖이어도 되고, 오늘 뒤는 오늘까지만 셉니다. 광고 노출은 상품 기간과 겹치는 것만 셉니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "저장 성공. 규칙이 적용된 저장 값", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: Path ID가 양수가 아니거나 세 노출 값 중 비어 있는 것이 있습니다. " +
                    "REPORT_AGGREGATION_PERIOD_INVALID: 집계 시작일과 종료일 중 하나만 보냈거나 시작일이 종료일보다 늦습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "404", description = NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun changeReportSettings(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
        @Valid request: ChangeAdminAdvertisementReportSettingsRequest,
    ): ResponseEntity<SuccessResponse<AdminAdvertisementReportSettingsResponse>>

    @Operation(
        operationId = "getAdvertisementContractReportSummary",
        summary = "광고 계약 전체 합계 조회",
        description = """
            계약에 붙은 상품 중 리포트를 열 수 있는 상품의 상품 몫을 더합니다. 각 상품은 집계 기간 전체(오늘이 그 안이면 오늘까지)이고,
            집계 기간이 아직 시작하지 않은 상품은 0입니다. 집계 기간은 운영자가 정하지 않으면 상품 기간입니다. 기간이 없거나 채널 상품은 products에 넣지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = "BAD_REQUEST: contractId는 양수여야 합니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "404",
                description = "ADVERTISEMENT_CONTRACT_NOT_FOUND: 광고 계약을 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getReportSummary(@Positive contractId: Long): ResponseEntity<SuccessResponse<AdminAdvertisementReportTotalResponse>>

    @Operation(
        operationId = "downloadAdvertisementContractProductReportCsv",
        summary = "광고 상품 리포트 CSV 다운로드",
        description = """
            리포트와 같은 기간·숫자를 날짜별·소재별 한 줄로 내려받습니다. UTF-8(BOM 포함) CSV이며 열은
            date,exposureId,exposureName,impressions,adClicks,views,uniqueVisitors,memberViews,ctaClicks,ctaUniqueVisitors,avgScrollPercent,avgDurationSeconds
            입니다. 값이 없는 평균은 빈 칸입니다. uniqueVisitors·ctaUniqueVisitors는 그 날짜·소재 단위로 센 값이라 소재별 줄을 더하면
            한 사람이 두 소재로 들어온 만큼 날짜 합보다 큽니다(기간이 원본 보관 기간보다 앞이면 칸 합). 오류는 JSON 오류 응답입니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "CSV 본문", content = [Content(mediaType = "text/csv", schema = Schema(type = "string"))]),
            ApiResponse(responseCode = "400", description = BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "404", description = NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "409", description = NOT_AVAILABLE, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun getReportCsv(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
        @Parameter(description = "조회 시작일(포함)") from: LocalDate?,
        @Parameter(description = "조회 종료일(포함)") to: LocalDate?,
    ): ResponseEntity<String>
}
