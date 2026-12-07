package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadUnlinkedMemberResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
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
}
