package com.ogonggo.adminapi.customer.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerMemberRequest
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerRequest
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerStageRequest
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerDetailResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerFilterCountResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerSummaryResponse
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.core.customer.domain.CustomerStage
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
            joined·hasActiveDeal은 조회할 때 센 오공고 가입·진행 중 딜로 거릅니다. stage는 고객사 단계로 거릅니다.
            lastContactedDate는 타임라인 메모 중 가장 늦은 날짜이고, nextScheduledNote는 오늘 이후 가장 이른 예정 메모입니다.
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
        stage: CustomerStage?,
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
        operationId = "getCustomer",
        summary = "고객사 상세 조회",
        description = "세일즈 상세 모달입니다. 고정 메모, 타임라인 메모(날짜가 늦은 순), 광고 계약 전부와 진행 중 딜, 오공고 회원 연결·후보, 같은 회사 담당자를 함께 반환합니다.",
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
        description = "등록한 고객사 상세를 반환합니다. 단계는 컨택 시작(CONTACT_STARTED)입니다. 같은 회사 사람 추가도 회사명을 채워 이 API로 합니다. 중복은 막지 않습니다.",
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
        operationId = "changeCustomerStage",
        summary = "고객사 단계 변경",
        description = """
            단계를 바꾸고 오늘 날짜의 상태변경 메모(STAGE_CHANGE, 이전·이후 단계)를 타임라인에 남깁니다. 작성자는 로그인한 관리자입니다.
            content는 그 메모에 남길 한 줄이며 비워도 됩니다. 단계 사이에 정해진 순서는 없습니다.
            이미 그 단계면 아무것도 바꾸지 않고 메모도 남기지 않습니다. 고객사 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 단계가 없거나 내용이 길이를 넘었습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = CUSTOMER_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun changeStage(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive customerId: Long,
        @Valid request: AdminCustomerStageRequest,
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
}
