package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvDuplicatePolicy
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadBulkDeleteRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadCustomFieldsRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadKindRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadStageRequest
import com.ogonggo.adminapi.saleslead.presentation.request.CreateAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.request.ReplaceAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadBulkDeleteResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCsvImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCustomFieldsResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadDetailResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadFilterCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadStageCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadSummaryResponse
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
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

private const val SALES_LEAD_NOT_FOUND_DESCRIPTION = "SALES_LEAD_NOT_FOUND: 리드·고객사를 찾을 수 없습니다. 삭제한 행도 같습니다."
private const val SALES_OPTION_UNAVAILABLE_DESCRIPTION =
    "SALES_OPTION_UNAVAILABLE: 단계 옵션이 없거나 지웠거나 단계(STAGE)가 아닌 옵션입니다."
private const val LEAD_FIELD_OPTION_UNAVAILABLE_DESCRIPTION =
    "SALES_OPTION_UNAVAILABLE: 첫 연락 수단(sourceOptionId)·카테고리(categoryOptionId)·추가 연락수단(additionalContacts[].channelOptionId) 옵션이 없거나 지웠거나 그 종류(SOURCE·CATEGORY·CONTACT_CHANNEL)가 아닌 옵션입니다."
private const val CONDITION_DESCRIPTION = """
    kind는 구분(LEAD 리드, CUSTOMER 고객사)이고 비우면 둘 다입니다. stageOptionId는 단계 옵션, categoryOptionId는 카테고리 옵션, managerUserId는 담당 관리자입니다.
    keyword는 회사명·담당자 이름·이메일·추가 연락수단 값에서 대소문자를 가리지 않고 부분 일치로 찾고, 숫자·하이픈·공백·+만인 검색어는 전화번호도 숫자만 견줍니다.
"""
private const val COMPUTED_CONDITION_DESCRIPTION = """
    memberStatus는 오공고 회원 연결 상태(사람 기준), joined는 오공고 가입(회사 기준), hasActiveDeal은 진행 중 딜(연결 회원의 신청·협의 중 유료 광고 신청)이 있는지로 거릅니다.
    세 값은 조회할 때 기업 회원·광고 계약과 견준 값입니다.
"""

@Tag(name = "관리자 영업 리드")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesLeadApi {

    @Operation(
        operationId = "listSalesLeads",
        summary = "리드·고객사 목록 조회",
        description = """
            삭제되지 않은 리드·고객사를 등록 역순으로 반환합니다. 한 항목이 담당자 한 명입니다. 목록에는 메모와 타임라인을 싣지 않습니다.
            $CONDITION_DESCRIPTION
            $COMPUTED_CONDITION_DESCRIPTION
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
    fun getSalesLeads(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        kind: SalesLeadKind?,
        @Positive stageOptionId: Long?,
        @Positive categoryOptionId: Long?,
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
        memberStatus: SalesLeadMemberStatus?,
        joined: Boolean?,
        hasActiveDeal: Boolean?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadSummaryResponse>>>

    @Operation(
        operationId = "getSalesLeadFilterCounts",
        summary = "리드·고객사 필터 칩 숫자 조회",
        description = """
            전체·오공고 가입·미가입·진행 중 딜 있음·회원 후보·회사 후보 칩의 숫자입니다.
            목록과 같은 kind·stageOptionId·categoryOptionId·keyword·managerUserId를 받고, 칩 자체의 조건(memberStatus·joined·hasActiveDeal)은 받지 않습니다.
            $CONDITION_DESCRIPTION
        """,
    )
    fun getFilterCounts(
        kind: SalesLeadKind?,
        @Positive stageOptionId: Long?,
        @Positive categoryOptionId: Long?,
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadFilterCountResponse>>

    @Operation(
        operationId = "getSalesLeadStageCounts",
        summary = "리드·고객사 단계별 수 조회",
        description = """
            목록의 단계 탭에 보일 숫자입니다. 목록과 같은 조건에서 단계 조건만 빼고 셉니다.
            counts는 지우지 않은 단계 옵션 전부를 옵션 순서대로 담고 행이 없는 단계는 0입니다.
            $CONDITION_DESCRIPTION
            $COMPUTED_CONDITION_DESCRIPTION
        """,
    )
    fun getStageCounts(
        kind: SalesLeadKind?,
        @Positive categoryOptionId: Long?,
        @Size(max = 100) keyword: String?,
        @Positive managerUserId: Long?,
        memberStatus: SalesLeadMemberStatus?,
        joined: Boolean?,
        hasActiveDeal: Boolean?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadStageCountResponse>>

    @Operation(
        operationId = "getSalesLead",
        summary = "리드·고객사 상세 조회",
        description = """
            세일즈 상세 모달입니다. 구분과 상관없이 같은 모양입니다. 목록 항목의 칸과 메모, 타임라인 메모(날짜가 늦은 순),
            광고 계약 전부와 진행 중 딜, 같은 회사 담당자, 오공고 회원 연결·후보를 함께 반환합니다.
            광고 계약은 연결한 회원이 신청한 것만이고 유료 광고 신청과 비즈니스 공고 등록을 source로 가릅니다. 진행 중 딜은 유료 광고 신청만입니다.
        """,
    )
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
        summary = "리드·고객사 추가",
        description = """
            등록한 행의 상세를 반환합니다. kind를 보내지 않으면 리드(LEAD), stageOptionId를 보내지 않으면 고정 첫 단계(시작 전)입니다.
            추가할 때의 단계는 상태변경 메모를 남기지 않습니다. 같은 연락처·이메일의 행이 있어도 막지 않습니다.
            additionalContacts는 추가 연락수단(종류 옵션 + 값)을 20줄까지 순서대로 받습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "등록 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명·담당자 이름이 없거나 길이를 넘었거나 이메일 형식이 아니거나 담당자가 관리자 회원이 아닙니다. " +
                    SALES_OPTION_UNAVAILABLE_DESCRIPTION + " " + LEAD_FIELD_OPTION_UNAVAILABLE_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createSalesLead(
        @Valid request: CreateAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "replaceSalesLead",
        summary = "리드·고객사 수정",
        description = """
            정보를 통째로 바꾸고 수정된 상세를 반환합니다. 보내지 않거나 비운 선택 값은 지웁니다.
            additionalContacts만 예외로, 보내면 목록을 통째로 바꾸고(빈 배열이면 모두 지움) 보내지 않거나 null이면 그대로 둡니다.
            구분과 단계는 바꾸지 않습니다. 구분은 PATCH /sales-leads/{salesLeadId}/kind, 단계는 PATCH /sales-leads/{salesLeadId}/stage로 바꿉니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 회사명이 없거나 길이를 넘었거나 이메일 형식이 아니거나 담당자가 관리자 회원이 아닙니다. " +
                    LEAD_FIELD_OPTION_UNAVAILABLE_DESCRIPTION,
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
        summary = "리드·고객사 삭제",
        description = "소프트 삭제합니다. 이미 삭제한 행을 다시 삭제해도 성공합니다.",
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

    @Operation(
        operationId = "deleteSalesLeads",
        summary = "리드·고객사 여러 건 삭제",
        description = """
            고른 행을 한 트랜잭션에서 한 건 삭제와 같은 방식(소프트 삭제)으로 지웁니다. 지운 행에 연결한 오공고 회원은 리드에 없는 회원으로 돌아가고,
            타임라인 메모와 추가 연락수단은 따로 지우지 않지만 행이 목록에서 사라져 보이지 않습니다.
            없거나 이미 지운 식별자는 거절하지 않고 건너뛰어 skippedCount에 셉니다. 같은 식별자는 한 번만 셉니다.
            지운 건수만 돌려주므로 목록은 다시 조회합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: salesLeadIds가 비었거나 500개를 넘었거나 양수가 아닌 값이 있습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesLeads(
        @Valid request: AdminSalesLeadBulkDeleteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadBulkDeleteResponse>>

    @Operation(
        operationId = "changeSalesLeadStage",
        summary = "리드·고객사 단계 변경",
        description = """
            단계 옵션으로 바꾸고 오늘 날짜의 상태변경 메모(STAGE_CHANGE)를 타임라인에 남깁니다. 메모의 이전·이후 단계는 그때 옵션 이름 글자입니다.
            작성자는 로그인한 관리자이고, content는 그 메모에 남길 한 줄이며 비워도 됩니다. 단계 사이에 정해진 순서는 없고 구분은 바뀌지 않습니다.
            이미 그 단계면 아무것도 바꾸지 않고 메모도 남기지 않습니다. 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 단계 옵션 식별자가 없거나 내용이 길이를 넘었습니다. " + SALES_OPTION_UNAVAILABLE_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun changeStage(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesLeadStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "changeSalesLeadKind",
        summary = "리드·고객사 구분 바꾸기",
        description = """
            구분을 바꿉니다. 리드를 고객사로, 고객사를 리드로 둘 다 바꿀 수 있습니다. 같은 행이라 id·단계·타임라인 메모·회원 연결은 그대로입니다.
            바뀌면 오늘 날짜의 기록(RECORD) 메모 한 줄을 남깁니다(고객사로 바꾸면 '고객사로 바꿈', 리드로 바꾸면 '리드로 되돌림'). 작성자는 로그인한 관리자입니다.
            이미 그 구분이면 아무것도 바꾸지 않고 메모도 남기지 않습니다. 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 구분이 없거나 LEAD·CUSTOMER가 아닙니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun changeKind(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesLeadKindRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>>

    @Operation(
        operationId = "updateSalesLeadCustomFields",
        summary = "리드·고객사 사용자 속성 값 합치기",
        description = """
            세일즈 보드 목록 표에서 운영자가 만든 속성의 값을 바꿉니다. 보낸 키만 합치고, null은 그 키를 지우며, 보내지 않은 키는 그대로입니다.
            값은 표 문서(GET /sales-board/table)의 속성 정의에 맞아야 합니다. 하나라도 맞지 않으면 아무것도 바꾸지 않습니다.
            합친 뒤의 값 전부를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "합치기 성공. 합친 뒤의 값 전부", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: values가 없거나, 표 문서에 없는 속성이거나, 값이 속성 타입에 맞지 않습니다. " +
                    "message가 [values.c_priority]처럼 키를 알립니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = SALES_LEAD_NOT_FOUND_DESCRIPTION,
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun updateCustomFields(
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesLeadCustomFieldsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCustomFieldsResponse>>

    @Operation(
        operationId = "linkSalesLeadMember",
        summary = "오공고 회원 연결",
        description = """
            후보 카드에서 고르거나 기업 회원 목록(GET /api/v1/admin/company-members)에서 직접 찾은 회원과 리드·고객사를 잇습니다.
            다른 회원과 이어져 있으면 바꿉니다. 후보 아님으로 둔 회원도 연결할 수 있습니다. 연결한 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "연결 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 USER_NOT_FOUND: 리드·고객사가 없거나 회원이 없거나 기업 회원이 아닙니다.",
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
            후보 카드의 "아님"입니다. 이 행의 후보와 필터 칩 숫자에서 회원을 뺍니다. 연결한 회원이면 연결도 끊깁니다.
            반복해도 같은 결과입니다. 상세를 반환합니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "처리 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 USER_NOT_FOUND: 리드·고객사가 없거나 회원이 없거나 기업 회원이 아닙니다.",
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
            정해진 양식의 CSV로 리드·고객사를 한꺼번에 넣습니다. 한 행이 담당자 한 명입니다.
            열(순서 자유, 회사명만 필수, 없는 열은 빈 값): 회사명, 이름, 직함, 추가 연락수단, 추가 연락처, 이메일, 전화, 첫 연락 수단, 카테고리, 웹사이트, 사업자등록번호, 구분, 단계, 다음 액션일, 다음 액션, 메모, 컨택일, 컨택 기록.
            구분 열은 enum의 desc(화면 라벨) 또는 name을 받습니다. 구분을 비우면 리드입니다.
            카테고리 열은 지우지 않은 카테고리(CATEGORY) 옵션 이름을 받고, 예전 enum 이름(EDUCATION_PLATFORM, ETC)도 받습니다.
            예전 양식의 출처·연락 채널·연락처 열은 첫 연락 수단·추가 연락수단·추가 연락처 열로 읽습니다. 같은 열의 두 이름이 함께 있으면 같은 열이 두 번 있는 것으로 거절합니다.
            단계·첫 연락 수단·추가 연락수단 열은 그 종류(STAGE·SOURCE·CONTACT_CHANNEL)의 지우지 않은 옵션 이름과 같아야 합니다(앞뒤 공백 무시). 예전 enum 이름(COLD_EMAIL 등)은 받지 않습니다.
            단계를 비우면 고정 첫 단계(시작 전)이고, 첫 연락 수단을 비우면 없는 값입니다.
            추가 연락수단·추가 연락처는 한 행에 한 줄입니다. 종류가 비고 값만 있으면 기타, 종류만 있고 값이 없으면 버립니다.
            날짜는 2025-11-14, 2025.11.14, 2025/11/14를 받습니다. 컨택 기록이 있으면 기록 메모를 만들고, 컨택일이 비면 올린 날로 둡니다.
            다음 액션일이 있으면 예정 메모를 만들고(내용이 없으면 '다음 액션'), 날짜 없이 다음 액션만 있으면 메모 끝에 붙입니다. 메모 작성자는 올린 관리자입니다.
            UTF-8(BOM 포함)과 엑셀 기본 저장(EUC-KR)을 읽습니다. 행은 2,000개까지입니다.
            한 행이라도 잘못되면 아무것도 넣지 않고 400으로 모든 문제(헤더를 1행으로 센 행 번호와 열)를 message에 담습니다.
            같은 사람은 이메일(대소문자 무시)이 같거나, 법인 표기·공백을 뺀 회사명과 이름(앞뒤 공백·대소문자 무시)이 같은 지우지 않은 행입니다(구분 무관). 이름이 비면 회사명만으로 같다고 보지 않습니다.
            파일 안에서 같은 사람인 행은 앞 행만 쓰고 뒤 행은 건너뜁니다. 이미 있는 행과 같은 사람이면 duplicatePolicy를 따릅니다.
            SKIP(기본): 건너뜁니다. OVERWRITE: 파일에서 값이 있는 칸만 기존 행에 덮어쓰고(구분·단계 포함, 바뀌면 기록 메모 'CSV 가져오기로 바꿈' 하나), 추가 연락처는 같은 값이 없을 때만 붙이며, 날짜·구분·내용이 같은 메모는 다시 넣지 않습니다. CREATE: 새 행을 만듭니다.
            여럿이 맞으면 가장 먼저 등록된 행이고, 한 기존 행에 두 파일 행이 맞으면 뒤 행은 건너뜁니다. 건너뛴 행 번호는 skippedRowNumbers에 담습니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "업로드 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 파일이 없거나 양식과 다르거나 잘못된 행이 있습니다. message가 `[file] 3행 단계: ...` 형식입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun importCsv(
        @Parameter(hidden = true) adminUserId: Long,
        @Parameter(description = "리드·고객사 CSV 파일", required = true) file: MultipartFile,
        @Parameter(description = "이미 있는 같은 사람 행 처리. SKIP 기존 유지(기본), OVERWRITE 파일 값으로 덮어쓰기, CREATE 그래도 새로 추가")
        duplicatePolicy: AdminSalesLeadCsvDuplicatePolicy?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCsvImportResponse>>
}
