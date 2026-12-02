package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberRequest
import com.ogonggo.adminapi.saleslead.presentation.request.CreateAdminSalesLeadActivityRequest
import com.ogonggo.adminapi.saleslead.presentation.request.CreateAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.request.ReplaceAdminSalesLeadActivityRequest
import com.ogonggo.adminapi.saleslead.presentation.request.ReplaceAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadActivityResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCsvImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadDetailResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadMemberCandidateCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadStageCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadSummaryResponse
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.springframework.http.ResponseEntity
import org.springframework.web.multipart.MultipartFile

private const val SALES_LEAD_NOT_FOUND_DESCRIPTION = "SALES_LEAD_NOT_FOUND: 리드를 찾을 수 없습니다."

@Tag(name = "관리자 영업 리드")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesLeadApi {

    @Operation(
        operationId = "listSalesLeads",
        summary = "리드 목록 조회",
        description = """
            삭제되지 않은 리드를 등록 역순으로 반환합니다. 목록에는 메모와 컨택 기록을 싣지 않습니다.
            keyword는 회사명·담당자 이름·연락처·이메일·전화번호에서 대소문자를 가리지 않고 부분 일치로 찾습니다.
            lastContactedDate는 컨택 기록 중 가장 늦은 날입니다.
            memberStatus는 오공고 회원 연결 상태이고, 같은 이름의 필터로 배너를 눌렀을 때 후보가 있는 리드만 볼 수 있습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 페이지 범위나 필터 값이 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getSalesLeads(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        stage: SalesLeadStage?,
        @Size(max = 100) keyword: String?,
        memberStatus: SalesLeadMemberStatus?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadSummaryResponse>>>

    @Operation(operationId = "getSalesLeadStageCounts", summary = "리드 단계별 수 조회", description = "목록의 단계 탭에 보일 숫자입니다.")
    fun getStageCounts(): ResponseEntity<SuccessResponse<AdminSalesLeadStageCountResponse>>

    @Operation(
        operationId = "getSalesLeadMemberCandidateCounts",
        summary = "오공고 회원 후보 수 조회",
        description = "보드 상단 배너 숫자입니다. 연결하지 않은 리드 중 사람 후보가 있는 리드 수와, 회사 후보만 있는 리드 수입니다.",
    )
    fun getMemberCandidateCounts(): ResponseEntity<SuccessResponse<AdminSalesLeadMemberCandidateCountResponse>>

    @Operation(operationId = "getSalesLead", summary = "리드 상세 조회", description = "메모와 컨택 기록(연락한 날이 늦은 순)을 함께 반환합니다.")
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getSalesLead(
        @Positive salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "createSalesLead",
        summary = "리드 추가",
        description = "등록한 리드 전체를 반환합니다. 같은 연락처의 리드가 있어도 막지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "등록 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·담당자 이름·단계가 없거나 길이를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createSalesLead(
        @Valid request: CreateAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "replaceSalesLead",
        summary = "리드 수정",
        description = """
            리드 정보를 통째로 바꾸고 수정된 리드 전체를 반환합니다. 보내지 않거나 비운 선택 값은 지웁니다.
            단계 이동도 이 API로 합니다. 컨택 기록은 바뀌지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·단계가 없거나 길이를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceSalesLead(
        @Positive salesLeadId: Long,
        @Valid request: ReplaceAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "deleteSalesLead",
        summary = "리드 삭제",
        description = "소프트 삭제합니다. 이미 삭제한 리드를 다시 삭제해도 성공합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesLead(
        @Positive salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(operationId = "createSalesLeadActivity", summary = "컨택 기록 추가", description = "추가한 기록을 반환합니다.")
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "등록 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 날짜나 내용이 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createActivity(
        @Positive salesLeadId: Long,
        @Valid request: CreateAdminSalesLeadActivityRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadActivityResponse>>

    @Operation(
        operationId = "replaceSalesLeadActivity",
        summary = "컨택 기록 수정",
        description = "연락한 날과 내용을 함께 바꾸고 바꾼 기록을 반환합니다. 목록의 마지막 컨택일도 바뀐 날짜로 다시 셉니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 날짜나 내용이 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 SALES_LEAD_ACTIVITY_NOT_FOUND: 리드나 그 리드의 기록이 없거나 삭제되었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceActivity(
        @Positive salesLeadId: Long,
        @Positive activityId: Long,
        @Valid request: ReplaceAdminSalesLeadActivityRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadActivityResponse>>

    @Operation(
        operationId = "deleteSalesLeadActivity",
        summary = "컨택 기록 삭제",
        description = "소프트 삭제합니다. 이미 삭제한 기록을 다시 삭제해도 성공합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 SALES_LEAD_ACTIVITY_NOT_FOUND: 리드나 그 리드의 기록이 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteActivity(
        @Positive salesLeadId: Long,
        @Positive activityId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "linkSalesLeadMember",
        summary = "오공고 회원 연결",
        description = """
            후보 카드에서 고르거나 기업 회원 목록(GET /api/v1/admin/company-members)에서 직접 찾은 회원과 리드를 잇습니다.
            다른 회원과 이어져 있으면 바꿉니다. 후보 아님으로 둔 회원도 연결할 수 있습니다. 연결한 리드 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "연결 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 USER_NOT_FOUND: 리드가 없거나 회원이 없거나 기업 회원이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun linkMember(
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesLeadMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "unlinkSalesLeadMember",
        summary = "오공고 회원 연결 끊기",
        description = "연결이 없어도 성공합니다. 끊은 뒤에는 다시 후보로 보일 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "끊기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun unlinkMember(
        @Positive salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "dismissSalesLeadMemberCandidate",
        summary = "오공고 회원 후보 아님",
        description = """
            후보 카드의 "아님"입니다. 이 리드의 후보와 배너 숫자에서 회원을 뺍니다. 연결한 회원이면 연결도 끊깁니다.
            반복해도 같은 결과입니다. 리드 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "처리 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 USER_NOT_FOUND: 리드가 없거나 회원이 없거나 기업 회원이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun dismissMemberCandidate(
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesLeadMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "importSalesLeadCsv",
        summary = "리드 CSV 업로드",
        description = """
            정해진 양식의 CSV로 리드를 한꺼번에 넣습니다. 한 행이 리드 한 명입니다.
            열(순서 자유, 회사명만 필수): 회사명, 이름, 직함, 연락 채널, 연락처, 이메일, 전화, 출처, 카테고리, 웹사이트, 사업자등록번호, 단계, 다음 액션일, 다음 액션, 메모, 컨택일, 컨택 기록.
            선택지 열은 enum의 desc(화면 라벨) 또는 name을 받습니다. 단계를 비우면 시작 전입니다.
            날짜는 2025-11-14, 2025.11.14, 2025/11/14를 받습니다. 컨택 기록이 있으면 기록 하나를 만들고, 컨택일이 비면 올린 날로 둡니다.
            UTF-8(BOM 포함)과 엑셀 기본 저장(EUC-KR)을 읽습니다. 행은 2,000개까지입니다.
            한 행이라도 잘못되면 아무것도 넣지 않고 400으로 모든 문제(헤더를 1행으로 센 행 번호와 열)를 message에 담습니다.
            연락처·이메일(대소문자 무시)이나 전화(숫자만 견줌)가 이미 있는 리드나 파일 앞 행과 같으면 그 행은 건너뜁니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "업로드 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 파일이 없거나 양식과 다르거나 잘못된 행이 있습니다. message가 `[file] 3행 연락 채널: ...` 형식입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun importCsv(
        @Parameter(description = "리드 CSV 파일", required = true) file: MultipartFile,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCsvImportResponse>>
}
