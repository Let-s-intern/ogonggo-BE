package com.ogonggo.adminapi.advertisementcontract.presentation

import com.ogonggo.adminapi.advertisementcontract.presentation.request.AddAdminAdvertisementContractProductRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.AddAdminAdvertisementContractTargetRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.ChangeAdminAdvertisementContractPaymentAmountRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.ChangeAdminAdvertisementContractProductEndDateRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.ChangeAdminAdvertisementContractStatusRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.request.CreateAdminAdvertisementContractRequest
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementContractDetailResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminAdvertisementContractSummaryResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.AdminBusinessAccountIssueResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.CreateAdminAdvertisementContractProductResponse
import com.ogonggo.adminapi.advertisementcontract.presentation.response.CreateAdminAdvertisementContractResponse
import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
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
import java.time.LocalDate

private const val CONTRACT_NOT_FOUND = "ADVERTISEMENT_CONTRACT_NOT_FOUND: 광고 계약을 찾을 수 없습니다."
private const val CONTRACT_PRODUCT_NOT_FOUND = "ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND: 계약에 붙인 광고 상품을 찾을 수 없습니다."
private const val CONTRACT_FOLLOWS_REVIEW = "ADVERTISEMENT_CONTRACT_FOLLOWS_REVIEW: 비즈니스 공고 계약의 상태는 공고 검수로 바뀝니다. 승인된 뒤에는 승인·진행 중·완료 사이에서만 바꿀 수 있습니다."
private const val BUSINESS_ACCOUNT_NOT_ISSUABLE =
    "BUSINESS_ACCOUNT_NOT_ISSUABLE: 비회원이 광고 신청 폼으로 낸 계약에만 비즈니스 계정을 발급할 수 있습니다."
private const val BUSINESS_ACCOUNT_MEMBER_NOT_ACTIVE =
    "BUSINESS_ACCOUNT_MEMBER_NOT_ACTIVE: 신청 이메일로 가입한 비즈니스 회원이 정지·탈퇴 상태라 연결할 수 없습니다."
private const val EMAIL_ALREADY_EXISTS = "EMAIL_ALREADY_EXISTS: 같은 이메일로 동시에 가입했습니다. 다시 요청하면 그 회원에 연결합니다."
private const val CONTRACT_TARGET_DUPLICATED = "ADVERTISEMENT_CONTRACT_TARGET_DUPLICATED: 이미 이 계약에 연결한 대상입니다."
private const val CONTRACT_TARGET_FIXED = "ADVERTISEMENT_CONTRACT_TARGET_FIXED: 비즈니스 공고 계약의 공고는 대상에서 뺄 수 없습니다."
private const val PRODUCT_NOT_FOUND = "ADVERTISEMENT_PRODUCT_NOT_FOUND: 광고 상품을 찾을 수 없습니다."
private const val SALES_DEAL_NOT_FOUND = "SALES_DEAL_NOT_FOUND: 딜을 찾을 수 없습니다. 삭제한 딜도 같습니다."
private const val SALES_LEAD_NOT_FOUND = "SALES_LEAD_NOT_FOUND: 딜이 붙은 리드·고객사를 지웠습니다."
private const val SALES_DEAL_CONTRACT_ALREADY_LINKED =
    "SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED: 이미 광고 계약이 연결된 딜입니다. 연결을 먼저 해제해야 합니다."

@Tag(name = "관리자 광고 계약")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminAdvertisementContractApi {

    @Operation(
        operationId = "listAdvertisementContracts",
        summary = "광고 계약 목록 조회",
        description = """
            광고 계약을 ID 내림차순으로 조회합니다. source, status, promotionTarget, category, companyName, createdFrom·createdTo 필터를 지원합니다.
            서로 다른 필터는 AND로 결합하고, source·status를 여러 번 보내면 그중 하나에 해당하는 계약을 찾습니다.
            source는 APPLICATION_FORM(광고 신청), COMPANY_POSTING(비즈니스 공고 등록), ADMIN(어드민 등록)이며 보내지 않으면 모든 경로입니다.
            companyName은 앞뒤 공백을 제거한 뒤 대소문자를 가리지 않는 부분 검색을 합니다.
            createdFrom과 createdTo는 생성일 기준이며 양 끝 날짜를 포함합니다. page는 1부터 시작하고 기본 1, size 기본 20·최대 100입니다.
            categories는 신청 희망 카테고리입니다. 연결 상품은 상세 조회에서 확인합니다.
            budgetAmount는 신청 폼에 적은 예정 예산(원)이며, 적지 않은 신청과 COMPANY_POSTING·ADMIN 계약은 null입니다.
            contractName은 화면이 공고명 대신 보이는 계약 이름이고, recruitmentTitle은 ADMIN 계약에서 null일 수 있습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 페이지 범위, 필터 값, 회사명 길이 또는 기간이 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN: 활성 상태의 관리자 계정이 아닙니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun getContracts(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        @Parameter(description = "여러 번 전달하면 해당 경로 중 하나로 생긴 계약을 조회합니다.")
        sources: List<AdvertisementContractSource>?,
        @Parameter(description = "여러 번 전달하면 해당 상태 중 하나인 계약을 조회합니다.")
        statuses: List<AdvertisementContractStatus>?,
        promotionTarget: AdvertisementContractPromotionTarget?,
        category: AdvertisementProductCategory?,
        @Parameter(description = "앞뒤 공백을 제거하는 대소문자 무시 부분 검색입니다.")
        @Size(max = 100) companyName: String?,
        @Parameter(description = "생성일 시작(포함)") createdFrom: LocalDate?,
        @Parameter(description = "생성일 끝(포함)") createdTo: LocalDate?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminAdvertisementContractSummaryResponse>>>

    @Operation(
        operationId = "createAdvertisementContract",
        summary = "광고 계약 만들기",
        description = """
            세일즈가 협의를 마친 계약을 어드민 등록(ADMIN) 경로로 만듭니다. 처음 상태는 APPROVED이고 상태는 상태 변경 API로 바꿉니다.
            companyName·contractName만 필수입니다. recruitmentTitle(공고명)은 선택이고 빈 글자는 없는 값(null)으로 저장합니다.
            promotionTarget을 보내지 않으면 JOB, paid를 보내지 않으면 false입니다. 선택 칸의 빈 글자는 없는 값으로 저장합니다.
            products는 상품 추가(POST .../products)와 같은 규칙이며 20개까지입니다. 노출 설정은 만들지 않습니다.
            salesDealId를 주면 만든 계약을 그 딜에 연결하고 그 딜의 리드 타임라인에 딜 변경 메모(`광고 계약: 없음 → #12 회사명 · 계약 이름`)를 남깁니다.
            이때 계약의 회원(userId)은 그 딜의 리드에 연결한 오공고 회원이고, 연결이 없으면 비웁니다. 실패하면 아무것도 만들지 않습니다.
            응답 data.id는 만든 계약 식별자입니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "만들기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·계약 이름이 없거나 길이·링크·이메일·금액·결제 완료·결제일·상품 형식이 맞지 않습니다. " +
                    "ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID: 게시 시작일은 종료일보다 늦을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$SALES_DEAL_NOT_FOUND $SALES_LEAD_NOT_FOUND $PRODUCT_NOT_FOUND",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = SALES_DEAL_CONTRACT_ALREADY_LINKED,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun createContract(
        @Parameter(hidden = true) adminUserId: Long,
        @Valid request: CreateAdminAdvertisementContractRequest,
    ): ResponseEntity<SuccessResponse<CreateAdminAdvertisementContractResponse>>

    @Operation(
        operationId = "getAdvertisementContract",
        summary = "광고 계약 상세 조회",
        description = "계약 신청 원문, 희망 카테고리와 제거되지 않은 연결 상품, 리포트 대상 공고(targets)를 반환합니다. " +
            "ADMIN 계약은 신청 폼에서만 받는 칸(모집 마감일, 광고 목적, 예산, 요청사항, 사업자 번호, 계산서·소재 방식, 폼 답변)이 null이고 categories는 빈 배열입니다. " +
            "상품명과 category는 조회 시점의 현재 상품 값이며 판매 당시 스냅샷이 아닙니다. 삭제된 상품도 연결과 현재 상품명, 삭제 여부를 표시합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId는 양수여야 하며 Path ID 형식이 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "ADVERTISEMENT_CONTRACT_NOT_FOUND: 광고 계약을 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN: 활성 상태의 관리자 계정이 아닙니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun getContract(
        @Positive contractId: Long,
    ): ResponseEntity<SuccessResponse<AdminAdvertisementContractDetailResponse>>

    @Operation(
        operationId = "updateAdvertisementContractStatus",
        summary = "광고 계약 상태 변경",
        description = "APPLICATION_FORM·ADMIN 계약의 상태를 변경합니다. COMPANY_POSTING 계약은 공고 검수 경로에서 상태가 바뀌고, " +
            "승인(APPROVED)·진행 중(IN_PROGRESS)·완료(COMPLETED)인 계약만 이 세 상태 사이에서 바꿀 수 있습니다. " +
            "진행 중·완료인 COMPANY_POSTING 계약은 공고를 다시 검수해도 상태가 바뀌지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: status 누락 또는 enum 값이 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = CONTRACT_NOT_FOUND,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = CONTRACT_FOLLOWS_REVIEW,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun changeStatus(
        @Positive contractId: Long,
        @Valid request: ChangeAdminAdvertisementContractStatusRequest,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "updateAdvertisementContractPaymentAmount",
        summary = "계약 결제 금액·결제 완료·결제일 입력",
        description = "결제 실행이나 입금 확인 없이 운영자가 적은 결제 금액, 결제 완료, 결제일을 함께 저장합니다. " +
            "paymentAmount, paid, paidDate 키는 모두 필수입니다. paymentAmount null은 금액 해제, 0은 0원이고 paidDate null은 결제일 해제입니다. " +
            "결제 완료가 아니어도 결제일을 둘 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: paymentAmount·paid·paidDate 키가 없거나, paymentAmount가 0 미만 또는 정수 범위 밖이거나, paid가 불리언이 아니거나 paidDate가 날짜가 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = CONTRACT_NOT_FOUND,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun changePaymentAmount(
        @Positive contractId: Long,
        @Valid request: ChangeAdminAdvertisementContractPaymentAmountRequest,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "createAdvertisementContractProduct",
        summary = "계약에 상품 추가",
        description = "미삭제 상품을 게시 기간(시작일~종료일, 하루 단위)과 함께 계약에 연결합니다. 같은 상품의 중복 연결을 허용하며 노출 설정은 만들지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "연결 생성", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId 또는 productId는 양수여야 하고 startDate·endDate가 필요합니다. " +
                    "ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID: 게시 시작일은 종료일보다 늦을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$CONTRACT_NOT_FOUND $PRODUCT_NOT_FOUND",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun addProduct(
        @Positive contractId: Long,
        @Valid request: AddAdminAdvertisementContractProductRequest,
    ): ResponseEntity<SuccessResponse<CreateAdminAdvertisementContractProductResponse>>

    @Operation(
        operationId = "updateAdvertisementContractProduct",
        summary = "계약 상품의 게시 종료일 수정",
        description = "계약 상품의 게시 종료일만 바꿉니다(계약 연장·단축). 시작일은 바꾸지 않습니다. " +
            "게시 기간(startDate~endDate)은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다. " +
            "노출 기간(광고 노출의 startAt~endAt)은 실제로 광고가 화면에 노출되는 기간이며 이 API는 바꾸지 않습니다. " +
            "노출 기간도 맞추려면 광고 노출 API로 따로 바꿉니다. 응답 data.id는 바꾼 계약 상품 식별자(contractProductId)입니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId·contractProductId는 양수여야 하고 endDate가 필요합니다. " +
                    "ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID: 기간이 없는 상품이거나 종료일이 시작일보다 앞입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$CONTRACT_NOT_FOUND $CONTRACT_PRODUCT_NOT_FOUND",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun changeProductEndDate(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
        @Valid request: ChangeAdminAdvertisementContractProductEndDateRequest,
    ): ResponseEntity<SuccessResponse<CreateAdminAdvertisementContractProductResponse>>

    @Operation(
        operationId = "deleteAdvertisementContractProduct",
        summary = "계약에서 상품 제거",
        description = "해당 계약에 속한 살아 있는 연결 행만 소프트 삭제합니다. 기존 광고 노출은 변경하지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "제거 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId와 contractProductId는 양수여야 합니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$CONTRACT_NOT_FOUND $CONTRACT_PRODUCT_NOT_FOUND",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun removeProduct(
        @Positive contractId: Long,
        @Positive contractProductId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "createAdvertisementContractTarget",
        summary = "계약에 리포트 대상 공고 연결",
        description = "광고 성과 리포트가 전체 숫자를 셀 채용공고·부트캠프를 계약에 연결합니다. 지워지지 않은 공고만 연결합니다. " +
            "이미 연결한 대상이나 비즈니스 공고 계약의 공고(자동 대상)는 409입니다. 연결을 풀었던 대상은 다시 연결할 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "연결 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId·targetId는 양수여야 하고 targetType은 JOB·BOOTCAMP 중 하나입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "$CONTRACT_NOT_FOUND JOB_NOT_FOUND·BOOTCAMP_NOT_FOUND: 연결할 공고가 없거나 지워졌습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "409", description = CONTRACT_TARGET_DUPLICATED, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun addTarget(
        @Positive contractId: Long,
        @Valid request: AddAdminAdvertisementContractTargetRequest,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "deleteAdvertisementContractTarget",
        summary = "계약의 리포트 대상 연결 해제",
        description = "연결한 대상을 소프트 삭제합니다. 연결하지 않은 대상이어도 200입니다. 비즈니스 공고 계약의 공고는 뺄 수 없어 409입니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "해제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId·targetId는 양수여야 하고 targetType은 JOB·BOOTCAMP 중 하나입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "404", description = CONTRACT_NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "409", description = CONTRACT_TARGET_FIXED, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun removeTarget(
        @Positive contractId: Long,
        targetType: AdvertisementContractPromotionTarget,
        @Positive targetId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(
        operationId = "issueAdvertisementContractBusinessAccount",
        summary = "비즈니스 계정 발급",
        description = "비회원 신청 폼 계약의 신청 이메일로 비즈니스 계정을 발급합니다. " +
            "그 이메일의 비즈니스 회원이 없으면 신청서의 기업명·담당자·연락처·사업자 번호로 만들고 임시 비밀번호 메일을 발송 대기열에 넣습니다(created=true). " +
            "운영자가 고객에게 전달할 수 있도록 로그인 이메일과 임시 비밀번호를 응답에 담습니다. 임시 비밀번호는 이 응답에서만 볼 수 있습니다. " +
            "있으면 새로 만들지 않고 비밀번호도 바꾸지 않습니다(created=false, temporaryPassword=null). " +
            "어느 쪽이든 그 이메일로 낸 비회원 신청을 모두 그 회원에 연결하고 연결한 수를 돌려줍니다. 응답은 메일 적재까지이며 실제 발송 결과가 아닙니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "발급 또는 연결 완료", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: contractId는 양수여야 합니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "404", description = CONTRACT_NOT_FOUND, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "409",
                description = "$BUSINESS_ACCOUNT_NOT_ISSUABLE $BUSINESS_ACCOUNT_MEMBER_NOT_ACTIVE $EMAIL_ALREADY_EXISTS",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(responseCode = "403", description = "FORBIDDEN", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ],
    )
    fun issueBusinessAccount(@Positive contractId: Long): ResponseEntity<SuccessResponse<AdminBusinessAccountIssueResponse>>
}
