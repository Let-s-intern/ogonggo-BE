package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardQuarter
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardSearchCondition
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardService
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardStageRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCalendarResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardResponse
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import java.time.LocalDate
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-board")
class AdminSalesBoardController(
    private val adminSalesBoardService: AdminSalesBoardService,
) : AdminSalesBoardApi {

    @GetMapping("/cards")
    override fun getBoard(
        @RequestParam(name = "stage", required = false) stage: CustomerStage?,
        @RequestParam(name = "targetType", required = false) targetType: SalesTimelineNoteTargetType?,
        @RequestParam(name = "source", required = false) source: CustomerSource?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "quarter", required = false) quarter: String?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardResponse>> {
        val condition = conditionOf(stage, targetType, source, managerUserId, quarter, keyword)
        return SuccessResponse.ok(AdminSalesBoardResponse.from(adminSalesBoardService.getBoard(condition)))
    }

    /** 옮긴 것이 커밋된 뒤의 카드를 다시 읽어 응답한다. */
    @PatchMapping("/cards/{targetType}/{targetId}/stage")
    override fun moveCard(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("targetType") targetType: SalesTimelineNoteTargetType,
        @PathVariable("targetId") targetId: Long,
        @RequestBody request: AdminSalesBoardStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCardResponse>> {
        val moved = adminSalesBoardService.moveCard(targetType, targetId, adminUserId, request.stage, request.contentOrNull())
        return SuccessResponse.ok(AdminSalesBoardCardResponse.from(adminSalesBoardService.getCard(moved.targetType, moved.id)))
    }

    @GetMapping("/calendar")
    override fun getCalendar(
        @RequestParam(name = "from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate,
        @RequestParam(name = "to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate,
        @RequestParam(name = "stage", required = false) stage: CustomerStage?,
        @RequestParam(name = "targetType", required = false) targetType: SalesTimelineNoteTargetType?,
        @RequestParam(name = "source", required = false) source: CustomerSource?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "quarter", required = false) quarter: String?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCalendarResponse>> {
        val condition = conditionOf(stage, targetType, source, managerUserId, quarter, keyword)
        return SuccessResponse.ok(AdminSalesBoardCalendarResponse.from(adminSalesBoardService.getCalendar(from, to, condition)))
    }

    private fun conditionOf(
        stage: CustomerStage?,
        targetType: SalesTimelineNoteTargetType?,
        source: CustomerSource?,
        managerUserId: Long?,
        quarter: String?,
        keyword: String?,
    ) = AdminSalesBoardSearchCondition(
        stage = stage,
        targetType = targetType,
        source = source,
        managerUserId = managerUserId,
        quarter = quarter?.takeIf { it.isNotBlank() }?.let {
            AdminSalesBoardQuarter.parse(it) ?: throw InvalidRequestFieldException("quarter", "'2026-Q4' 모양이어야 합니다.")
        },
        keyword = keyword?.takeIf { it.isNotBlank() },
    )
}
