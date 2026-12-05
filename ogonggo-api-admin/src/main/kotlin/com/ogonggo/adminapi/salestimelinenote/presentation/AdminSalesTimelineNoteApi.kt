package com.ogonggo.adminapi.salestimelinenote.presentation

import com.ogonggo.adminapi.config.ADMIN_BEARER_AUTH_SCHEME
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salestimelinenote.presentation.request.AdminSalesTimelineNoteRequest
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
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

private const val CREATE_DESCRIPTION = """
    기록(RECORD)·예정(SCHEDULED) 메모를 추가하고 만든 메모를 반환합니다. 작성자는 로그인한 관리자입니다.
    기록은 날짜를 비우면 오늘이고, 예정은 날짜가 필수입니다. 상태변경 메모는 단계를 바꾸면 만들어지므로 여기서 만들 수 없습니다(400 [type]).
"""
private const val REPLACE_DESCRIPTION = """
    날짜·채널·내용을 통째로 바꾸고 고친 메모를 반환합니다. type은 원래 구분을 그대로 보내며 바꿀 수 없습니다(400 [type]).
    상태변경 메모는 내용을 비울 수 있고, 이전·이후 단계는 바뀌지 않습니다. 남이 쓴 메모도 고칠 수 있고 작성자는 그대로입니다.
"""
private const val DELETE_DESCRIPTION = "소프트 삭제합니다. 다시 삭제해도 성공합니다. 상태변경 메모를 지워도 단계는 그대로입니다."
private const val NOTE_BAD_REQUEST = "BAD_REQUEST: 기록·예정인데 내용이 없거나, 예정인데 날짜가 없거나, 구분이 맞지 않습니다."

@Tag(name = "관리자 세일즈 타임라인 메모")
@SecurityRequirement(name = ADMIN_BEARER_AUTH_SCHEME)
interface AdminSalesTimelineNoteApi {

    @Operation(operationId = "createSalesLeadTimelineNote", summary = "리드 타임라인 메모 추가", description = CREATE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "추가 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = NOTE_BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND: 리드가 없거나 고객사로 보냈습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createSalesLeadNote(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive salesLeadId: Long,
        @Valid request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>>

    @Operation(operationId = "replaceSalesLeadTimelineNote", summary = "리드 타임라인 메모 수정", description = REPLACE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = NOTE_BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 SALES_TIMELINE_NOTE_NOT_FOUND: 리드가 없거나, 삭제했거나 다른 대상의 메모입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceSalesLeadNote(
        @Positive salesLeadId: Long,
        @Positive noteId: Long,
        @Valid request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>>

    @Operation(operationId = "deleteSalesLeadTimelineNote", summary = "리드 타임라인 메모 삭제", description = DELETE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "SALES_LEAD_NOT_FOUND 또는 SALES_TIMELINE_NOTE_NOT_FOUND: 리드가 없거나 다른 대상의 메모입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteSalesLeadNote(
        @Positive salesLeadId: Long,
        @Positive noteId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>

    @Operation(operationId = "createCustomerTimelineNote", summary = "고객사 타임라인 메모 추가", description = CREATE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "추가 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = NOTE_BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "404",
                description = "CUSTOMER_NOT_FOUND: 고객사를 찾을 수 없습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun createCustomerNote(
        @Parameter(hidden = true) adminUserId: Long,
        @Positive customerId: Long,
        @Valid request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>>

    @Operation(operationId = "replaceCustomerTimelineNote", summary = "고객사 타임라인 메모 수정", description = REPLACE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "수정 성공", useReturnTypeSchema = true),
            ApiResponse(responseCode = "400", description = NOTE_BAD_REQUEST, content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
            ApiResponse(
                responseCode = "404",
                description = "CUSTOMER_NOT_FOUND 또는 SALES_TIMELINE_NOTE_NOT_FOUND: 고객사가 없거나, 삭제했거나 다른 대상의 메모입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun replaceCustomerNote(
        @Positive customerId: Long,
        @Positive noteId: Long,
        @Valid request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>>

    @Operation(operationId = "deleteCustomerTimelineNote", summary = "고객사 타임라인 메모 삭제", description = DELETE_DESCRIPTION)
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "삭제 성공", useReturnTypeSchema = true),
            ApiResponse(
                responseCode = "404",
                description = "CUSTOMER_NOT_FOUND 또는 SALES_TIMELINE_NOTE_NOT_FOUND: 고객사가 없거나 다른 대상의 메모입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    fun deleteCustomerNote(
        @Positive customerId: Long,
        @Positive noteId: Long,
    ): ResponseEntity<SuccessResponse<Unit>>
}
