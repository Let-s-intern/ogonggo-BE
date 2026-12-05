package com.ogonggo.adminapi.salestimelinenote.presentation

import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.adminapi.salestimelinenote.presentation.request.AdminSalesTimelineNoteRequest
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** 리드·고객사 세일즈 상세 모달의 타임라인 메모. 두 대상이 같은 규칙을 써서 한 곳에 둔다. */
@Validated
@RestController
@RequestMapping("/api/v1/admin")
class AdminSalesTimelineNoteController(
    private val adminSalesTimelineNoteService: AdminSalesTimelineNoteService,
) : AdminSalesTimelineNoteApi {

    @PostMapping("/sales-leads/{salesLeadId}/timeline-notes")
    override fun createSalesLeadNote(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.created(
        AdminSalesTimelineNoteResponse.from(
            adminSalesTimelineNoteService.createNote(SalesTimelineNoteTargetType.SALES_LEAD, salesLeadId, adminUserId, request.toCommand()),
        ),
    )

    @PutMapping("/sales-leads/{salesLeadId}/timeline-notes/{noteId}")
    override fun replaceSalesLeadNote(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @PathVariable("noteId") noteId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.ok(
        AdminSalesTimelineNoteResponse.from(
            adminSalesTimelineNoteService.replaceNote(SalesTimelineNoteTargetType.SALES_LEAD, salesLeadId, noteId, request.toCommand()),
        ),
    )

    @DeleteMapping("/sales-leads/{salesLeadId}/timeline-notes/{noteId}")
    override fun deleteSalesLeadNote(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @PathVariable("noteId") noteId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesTimelineNoteService.deleteNote(SalesTimelineNoteTargetType.SALES_LEAD, salesLeadId, noteId)
        return SuccessResponse.ok()
    }

    @PostMapping("/customers/{customerId}/timeline-notes")
    override fun createCustomerNote(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("customerId") customerId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.created(
        AdminSalesTimelineNoteResponse.from(
            adminSalesTimelineNoteService.createNote(SalesTimelineNoteTargetType.CUSTOMER, customerId, adminUserId, request.toCommand()),
        ),
    )

    @PutMapping("/customers/{customerId}/timeline-notes/{noteId}")
    override fun replaceCustomerNote(
        @PathVariable("customerId") customerId: Long,
        @PathVariable("noteId") noteId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.ok(
        AdminSalesTimelineNoteResponse.from(
            adminSalesTimelineNoteService.replaceNote(SalesTimelineNoteTargetType.CUSTOMER, customerId, noteId, request.toCommand()),
        ),
    )

    @DeleteMapping("/customers/{customerId}/timeline-notes/{noteId}")
    override fun deleteCustomerNote(
        @PathVariable("customerId") customerId: Long,
        @PathVariable("noteId") noteId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesTimelineNoteService.deleteNote(SalesTimelineNoteTargetType.CUSTOMER, customerId, noteId)
        return SuccessResponse.ok()
    }
}
