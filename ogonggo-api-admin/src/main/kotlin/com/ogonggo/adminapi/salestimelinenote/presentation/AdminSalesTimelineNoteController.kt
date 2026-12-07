package com.ogonggo.adminapi.salestimelinenote.presentation

import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.adminapi.salestimelinenote.presentation.request.AdminSalesTimelineNoteRequest
import com.ogonggo.adminapi.salestimelinenote.presentation.response.AdminSalesTimelineNoteResponse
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

/** 리드·고객사 세일즈 상세 모달의 타임라인 메모. 리드와 고객사가 한 테이블의 행이라 리드 경로 하나로 다룬다. */
@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-leads/{salesLeadId}/timeline-notes")
class AdminSalesTimelineNoteController(
    private val adminSalesTimelineNoteService: AdminSalesTimelineNoteService,
) : AdminSalesTimelineNoteApi {

    @PostMapping
    override fun createSalesLeadNote(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.created(
        AdminSalesTimelineNoteResponse.from(adminSalesTimelineNoteService.createNote(salesLeadId, adminUserId, request.toCommand())),
    )

    @PutMapping("/{noteId}")
    override fun replaceSalesLeadNote(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @PathVariable("noteId") noteId: Long,
        @RequestBody request: AdminSalesTimelineNoteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesTimelineNoteResponse>> = SuccessResponse.ok(
        AdminSalesTimelineNoteResponse.from(adminSalesTimelineNoteService.replaceNote(salesLeadId, noteId, request.toCommand())),
    )

    @DeleteMapping("/{noteId}")
    override fun deleteSalesLeadNote(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @PathVariable("noteId") noteId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesTimelineNoteService.deleteNote(salesLeadId, noteId)
        return SuccessResponse.ok()
    }
}
