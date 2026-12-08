package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardQuarter
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardSearchCondition
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardService
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardStageRequest
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardTableRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCalendarResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardCardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardResponse
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardTableResponse
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import java.time.LocalDate
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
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
        @RequestParam(name = "stageOptionId", required = false) stageOptionId: Long?,
        @RequestParam(name = "kind", required = false) kind: SalesLeadKind?,
        @RequestParam(name = "sourceOptionId", required = false) sourceOptionId: Long?,
        @RequestParam(name = "categoryOptionId", required = false) categoryOptionId: Long?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "quarter", required = false) quarter: String?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardResponse>> {
        val condition = conditionOf(stageOptionId, kind, sourceOptionId, categoryOptionId, managerUserId, quarter, keyword)
        return SuccessResponse.ok(AdminSalesBoardResponse.from(adminSalesBoardService.getBoard(condition)))
    }

    /** 옮긴 것이 커밋된 뒤의 카드를 다시 읽어 응답한다. */
    @PatchMapping("/cards/{salesLeadId}/stage")
    override fun moveCard(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesBoardStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCardResponse>> {
        adminSalesBoardService.moveCard(salesLeadId, adminUserId, request.requiredStageOptionId(), request.contentOrNull())
        return SuccessResponse.ok(AdminSalesBoardCardResponse.from(adminSalesBoardService.getCard(salesLeadId)))
    }

    @GetMapping("/calendar")
    override fun getCalendar(
        @RequestParam(name = "from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate,
        @RequestParam(name = "to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate,
        @RequestParam(name = "stageOptionId", required = false) stageOptionId: Long?,
        @RequestParam(name = "kind", required = false) kind: SalesLeadKind?,
        @RequestParam(name = "sourceOptionId", required = false) sourceOptionId: Long?,
        @RequestParam(name = "categoryOptionId", required = false) categoryOptionId: Long?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "quarter", required = false) quarter: String?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardCalendarResponse>> {
        val condition = conditionOf(stageOptionId, kind, sourceOptionId, categoryOptionId, managerUserId, quarter, keyword)
        return SuccessResponse.ok(AdminSalesBoardCalendarResponse.from(adminSalesBoardService.getCalendar(from, to, condition)))
    }

    @GetMapping("/table")
    override fun getTable(): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>> =
        SuccessResponse.ok(AdminSalesBoardTableResponse.from(adminSalesBoardService.getTable()))

    /** 저장한 것이 커밋된 뒤의 문서를 다시 읽어 응답한다. */
    @PutMapping("/table")
    override fun replaceTable(
        @RequestBody request: AdminSalesBoardTableRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>> {
        adminSalesBoardService.replaceTable(request.toProperties(), request.view)
        return SuccessResponse.ok(AdminSalesBoardTableResponse.from(adminSalesBoardService.getTable()))
    }

    private fun conditionOf(
        stageOptionId: Long?,
        kind: SalesLeadKind?,
        sourceOptionId: Long?,
        categoryOptionId: Long?,
        managerUserId: Long?,
        quarter: String?,
        keyword: String?,
    ) = AdminSalesBoardSearchCondition(
        stageOptionId = stageOptionId,
        kind = kind,
        sourceOptionId = sourceOptionId,
        categoryOptionId = categoryOptionId,
        managerUserId = managerUserId,
        quarter = quarter?.takeIf { it.isNotBlank() }?.let {
            AdminSalesBoardQuarter.parse(it) ?: throw InvalidRequestFieldException("quarter", "'2026-Q4' 모양이어야 합니다.")
        },
        keyword = keyword?.takeIf { it.isNotBlank() },
    )
}
