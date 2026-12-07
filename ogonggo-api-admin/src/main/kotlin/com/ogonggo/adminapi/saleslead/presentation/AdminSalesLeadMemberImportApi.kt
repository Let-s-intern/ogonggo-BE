package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberImportRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadMemberImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadUnlinkedMemberResponse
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
import jakarta.validation.constraints.Size
import org.springframework.http.ResponseEntity

@Tag(name = "관리자 영업 리드")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesLeadMemberImportApi {

    @Operation(
        operationId = "listUnlinkedCompanyMembers",
        summary = "리드에 없는 비즈니스 회원 목록 조회",
        description = """
            지우지 않은 리드·고객사 행과 연결되지 않은, 탈퇴하지 않은 비즈니스(기업) 회원을 가입 역순으로 반환합니다.
            keyword는 기업명·담당자 이름·로그인 이메일·수신 이메일에서 대소문자를 가리지 않고 부분 일치로 찾습니다.
            similarSalesLeadId는 회원과 연결되지 않은 행 중 같은 사람(이메일이 같거나, 법인 표기를 뺀 회사명과 이름이 같음)인 가장 먼저 등록된 행입니다.
            pageInfo.totalElements가 화면의 '리드에 없는 비즈니스 회원 N'입니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: 페이지 범위나 검색어 길이가 올바르지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun getUnlinkedMembers(
        @Min(1) page: Int,
        @Min(1) @Max(100) size: Int,
        @Parameter(description = "검색어") @Size(max = 100) keyword: String?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadUnlinkedMemberResponse>>>

    @Operation(
        operationId = "importCompanyMembersAsSalesLeads",
        summary = "비즈니스 회원을 리드로 옮기기",
        description = """
            고른 비즈니스 회원을 리드로 옮기고 회원과 연결합니다. 한 트랜잭션이며 같은 식별자는 한 번만 옮깁니다.
            회원과 연결되지 않은 행 중 같은 사람(이메일이 같거나, 법인 표기를 뺀 회사명과 이름이 같음)이 있으면 새로 만들지 않고 그 행에 연결만 합니다(linkedCount).
            없으면 회원 값으로 리드를 만들어 연결합니다(createdCount): 회사명=기업명, 이름=담당자 이름, 직함=담당자 직책, 이메일=수신 이메일(없으면 로그인 이메일),
            전화=담당자 연락처, 웹사이트=홈페이지, 사업자등록번호. 구분은 리드, 단계는 시작 전이고 첫 연락 수단·카테고리는 비웁니다.
            이미 연결된 회원, 없거나 기업 회원이 아니거나 탈퇴한 회원, 기업명이 없는 회원은 건너뜁니다(skippedCount).
            여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200으로 건수를 돌려줍니다.
        """,
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "옮기기 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "400",
                description = "BAD_REQUEST: userIds가 비었거나 500개를 넘었거나 양수가 아닌 값이 있습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun importMembers(
        @Valid request: AdminSalesLeadMemberImportRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadMemberImportResponse>>
}
