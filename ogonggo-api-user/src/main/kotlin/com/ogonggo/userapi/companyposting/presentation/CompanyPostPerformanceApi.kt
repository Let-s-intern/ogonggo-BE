package com.ogonggo.userapi.companyposting.presentation

import com.ogonggo.userapi.companyposting.presentation.response.CompanyPostPerformanceResponse
import com.ogonggo.userapi.config.USER_BEARER_AUTH_SCHEME
import com.ogonggo.userapi.response.ErrorResponse
import com.ogonggo.userapi.response.SuccessResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.constraints.Size
import org.springframework.http.ResponseEntity
import java.time.LocalDate

private const val PERFORMANCE_DESCRIPTION = """
    기업회원이 자기 채용공고와 부트캠프의 성과(노출, 조회, 지원하기 클릭)를 봅니다. 대시보드가 보여 주는 공고 몇 건의 번호를 jobIds, bootcampIds에 담아 보냅니다.
    각각 20개까지 받습니다. 본인이 올렸고 삭제하지 않은 공고만 읽으며, 남의 공고와 삭제한 공고와 없는 번호는 오류 없이 결과에서 빠집니다.
    숫자는 등록 경로와 광고 여부와 상관없이 그 공고가 받은 전체입니다. 노출은 이 공고를 대상으로 한 광고 노출과 광고가 아닌 자리의 공고 카드 노출의 합입니다.
    지원 전환율은 지원하기 클릭 나누기 조회로 클라이언트가 계산합니다.
    from·to(yyyy-MM-dd, 포함)를 비우면 공고 카드 노출을 모으기 시작한 날(impressionCollectedSince)부터 오늘까지입니다. 최근 7일은 from을 오늘에서 6일 뺀 날로 보냅니다.
    읽는 기간은 31일까지입니다. from을 비웠을 때 수집 시작일부터 오늘까지가 그보다 길면 오늘에서 거슬러 31일만 읽고, from을 직접 보냈는데 to(없으면 오늘)까지가 31일을 넘으면 400입니다. 응답의 from·to로 실제로 읽은 기간을 확인합니다.
    공고마다 daily에 읽은 기간의 모든 날짜를 오래된 날부터 줍니다(날짜, 노출, 조회, 지원하기 클릭). 이벤트가 없는 날도 0으로 있고, 노출은 impressionCollectedSince보다 앞 날짜가 null입니다. views와 ctaClicks는 daily의 합이고 impressions는 null이 아닐 때 daily 노출의 합입니다.
    from이 impressionCollectedSince보다 앞이면 그 앞날의 노출을 센 적이 없어 impressions는 null입니다(0과 다릅니다). 조회와 지원하기 클릭은 값을 줍니다.
    전날까지는 일별 집계, 오늘은 원본에서 셉니다. 응답의 from·to는 실제로 읽은 기간입니다(to는 오늘을 넘지 않습니다).
"""

@Tag(name = "기업회원 공고 성과")
@SecurityRequirement(name = USER_BEARER_AUTH_SCHEME)
interface CompanyPostPerformanceApi {

    @Operation(operationId = "getMyPostingPerformance", summary = "내 공고 성과 조회", description = PERFORMANCE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 번호가 각각 20개를 넘었거나 날짜 형식이 올바르지 않거나 from이 to나 오늘보다 늦거나 읽는 기간이 31일을 넘습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "403",
                description = "COMPANY_ROLE_REQUIRED, USER_SUSPENDED 또는 USER_WITHDRAWN",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getPerformance(
        @Parameter(hidden = true) userId: Long,
        @Parameter(description = "채용공고 번호(쉼표로 구분, 20개까지). 비우면 채용공고는 읽지 않는다") @Size(max = 20) jobIds: List<Long>,
        @Parameter(description = "부트캠프 번호(쉼표로 구분, 20개까지). 비우면 부트캠프는 읽지 않는다") @Size(max = 20) bootcampIds: List<Long>,
        @Parameter(description = "조회 시작일(포함). 비우면 공고 카드 노출 수집 시작일(기간이 31일을 넘으면 오늘에서 거슬러 31일). 직접 보낸 기간은 31일까지") from: LocalDate?,
        @Parameter(description = "조회 종료일(포함). 비우거나 오늘보다 뒤이면 오늘") to: LocalDate?,
    ): ResponseEntity<SuccessResponse<CompanyPostPerformanceResponse>>
}
