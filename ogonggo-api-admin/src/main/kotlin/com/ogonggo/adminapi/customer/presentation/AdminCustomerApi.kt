package com.ogonggo.adminapi.customer.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerMemberRequest
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerRequest
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerCompanyFilterCountResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerCompanySummaryResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerCsvImportResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerDetailResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerFilterCountResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerSummaryResponse
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.core.customer.domain.CustomerCompanySortType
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

private const val CUSTOMER_NOT_FOUND_DESCRIPTION = "CUSTOMER_NOT_FOUND: 고객사를 찾을 수 없습니다."

@Tag(name = "관리자 고객사")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminCustomerApi {

    @Operation(
        operationId = "listCustomers",
        summary = "고객사 목록 조회",
        description = """
            삭제되지 않은 고객사 담당자를 등록 역순으로 반환합니다. 한 항목이 담당자 한 명입니다.
            keyword는 회사명·이름·이메일에서 대소문자를 가리지 않고 부분 일치로 찾고, 숫자·하이픈·공백만인 검색어는 전화번호도 숫자만 견줍니다.
            joined·hasActiveDeal은 조회할 때 센 오공고 가입·진행 중 딜로 거릅니다.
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
    fun getCustomers(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
        joined: Boolean?,
        hasActiveDeal: Boolean?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminCustomerSummaryResponse>>>

    @Operation(
        operationId = "getCustomerFilterCounts",
        summary = "고객사 필터 칩 숫자 조회",
        description = "전체·오공고 가입·미가입·진행 중 딜 있음 칩의 숫자입니다. 목록과 같은 keyword·managerUserId를 받습니다.",
    )
    fun getFilterCounts(
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
    ): ResponseEntity<SuccessResponse<AdminCustomerFilterCountResponse>>

    @Operation(
        operationId = "listCustomerCompanies",
        summary = "고객사 회사 단위 목록 조회",
        description = """
            담당자 목록을 법인 표기·공백을 뺀 회사명으로 묶어 회사 한 줄씩 반환합니다. 기본 정렬은 회사명순(COMPANY_NAME)이고 총 결제액 높은 순(TOTAL_PAYMENT_DESC)도 고를 수 있습니다.
            keyword·managerUserId는 담당자에 걸어, 맞는 담당자가 한 명이라도 있는 회사를 돌려주고 contacts에는 맞는 담당자만 싣습니다.
            joined·hasActiveDeal은 회사에 겁니다. 담당자 중 한 명이라도 가입했으면 가입 회사이고, 진행 중 딜은 회사 담당자들의 계약을 중복 없이 센 값이 0보다 크면 있는 회사입니다.
            총 결제액(totalPaymentAmount)은 같은 계약을 한 번만 더한 값이라 담당자 목록의 금액을 FE가 더한 값과 다를 수 있습니다.
            keyword와 담당자 조건은 가입·딜·총 결제액의 계산 범위를 바꾸지 않고, 항상 회사의 모든 담당자로 셉니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 페이지 범위나 필터·정렬 값이 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getCompanies(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
        joined: Boolean?,
        hasActiveDeal: Boolean?,
        sort: CustomerCompanySortType,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminCustomerCompanySummaryResponse>>>

    @Operation(
        operationId = "getCustomerCompanyFilterCounts",
        summary = "고객사 회사 단위 필터 칩 숫자 조회",
        description = "전체·오공고 가입·미가입·진행 중 딜 있음 칩의 회사 수입니다. 회사 단위 목록과 같은 keyword·managerUserId를 받습니다.",
    )
    fun getCompanyFilterCounts(
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
    ): ResponseEntity<SuccessResponse<AdminCustomerCompanyFilterCountResponse>>

    @Operation(
        operationId = "getCustomer",
        summary = "고객사 상세 조회",
        description = "고정 메모, 진행 중 딜, 오공고 회원 연결·후보, 같은 회사 담당자를 함께 반환합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = CUSTOMER_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getCustomer(
        @Positive customerId: Long,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>>

    @Operation(
        operationId = "createCustomer",
        summary = "고객사 추가",
        description = "등록한 고객사 상세를 반환합니다. 같은 회사 사람 추가도 회사명을 채워 이 API로 합니다. 중복은 막지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "등록 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·이름이 없거나 길이를 넘었거나, 이메일 형식이 아니거나, 담당자가 관리자 회원이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createCustomer(
        @Valid request: AdminCustomerRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>>

    @Operation(
        operationId = "replaceCustomer",
        summary = "고객사 수정",
        description = "고객사 정보를 통째로 바꾸고 상세를 반환합니다. 보내지 않거나 비운 선택 값은 지웁니다. 고정 메모 수정도 이 API로 합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·이름이 없거나 길이를 넘었거나, 이메일 형식이 아니거나, 담당자가 관리자 회원이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = CUSTOMER_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceCustomer(
        @Positive customerId: Long,
        @Valid request: AdminCustomerRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>>

    @Operation(
        operationId = "deleteCustomer",
        summary = "고객사 삭제",
        description = "소프트 삭제하고 회원 연결도 끊습니다. 이미 삭제한 고객사를 다시 삭제해도 성공합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = CUSTOMER_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteCustomer(
        @Positive customerId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "linkCustomerMember",
        summary = "오공고 회원 연결",
        description = """
            후보에서 고르거나 기업 회원 목록(GET /api/v1/admin/company-members)에서 직접 찾은 회원과 담당자를 잇습니다.
            다른 회원과 이어져 있으면 바꿉니다. 연결한 고객사 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "연결 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "CUSTOMER_NOT_FOUND 또는 USER_NOT_FOUND: 고객사가 없거나 회원이 없거나 기업 회원이 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun linkMember(
        @Positive customerId: Long,
        @Valid request: AdminCustomerMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>>

    @Operation(
        operationId = "unlinkCustomerMember",
        summary = "오공고 회원 연결 끊기",
        description = "연결이 없어도 성공합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "끊기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = CUSTOMER_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun unlinkMember(
        @Positive customerId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "importCustomerCsv",
        summary = "고객사 CSV 업로드",
        description = """
            정해진 양식의 CSV로 고객사를 한꺼번에 넣습니다. 한 행이 담당자 한 명입니다.
            열(순서 자유, 회사명과 이름 필수): 회사명, 이름, 직함, 이메일, 전화, 유입 경로, 카테고리, 메모. 담당 관리자는 CSV로 받지 않습니다.
            유입 경로와 카테고리는 enum의 desc(화면 라벨) 또는 name을 받습니다.
            UTF-8(BOM 포함)과 엑셀 기본 저장(EUC-KR)을 읽습니다. 행은 2,000개까지이고 파일은 1MB까지입니다.
            한 행이라도 잘못되면 아무것도 넣지 않고 400으로 모든 문제(헤더를 1행으로 센 행 번호와 열)를 message에 담습니다.
            법인 표기·공백을 뺀 회사명과 이메일(대소문자 무시)이 모두 같은 고객사가 이미 있거나 파일 앞 행과 같으면 그 행은 건너뜁니다.
            이메일이 없는 행은 중복으로 보지 않습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "업로드 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 파일이 없거나 양식과 다르거나 잘못된 행이 있습니다. message가 `[file] 3행 이메일: ...` 형식입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun importCustomerCsv(
        @Parameter(description = "고객사 CSV 파일", required = true) file: MultipartFile,
    ): ResponseEntity<SuccessResponse<AdminCustomerCsvImportResponse>>
}
