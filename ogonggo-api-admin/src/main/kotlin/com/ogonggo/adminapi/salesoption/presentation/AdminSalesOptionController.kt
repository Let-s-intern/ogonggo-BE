package com.ogonggo.adminapi.salesoption.presentation

import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionService
import com.ogonggo.adminapi.salesoption.presentation.request.CreateAdminSalesOptionRequest
import com.ogonggo.adminapi.salesoption.presentation.request.ReplaceAdminSalesOptionOrderRequest
import com.ogonggo.adminapi.salesoption.presentation.request.UpdateAdminSalesOptionRequest
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionListResponse
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionResponse
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-options")
class AdminSalesOptionController(
    private val adminSalesOptionService: AdminSalesOptionService,
) : AdminSalesOptionApi {

    @GetMapping
    override fun getSalesOptions(
        @RequestParam(name = "kind", required = false) kind: SalesOptionKind?,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionListResponse>> =
        SuccessResponse.ok(AdminSalesOptionListResponse.from(adminSalesOptionService.getSalesOptions(kind)))

    @PostMapping
    override fun createSalesOption(
        @RequestBody request: CreateAdminSalesOptionRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionResponse>> =
        SuccessResponse.created(
            AdminSalesOptionResponse.from(adminSalesOptionService.createSalesOption(checkNotNull(request.kind), request.name)),
        )

    @PatchMapping("/{salesOptionId}")
    override fun updateSalesOption(
        @PathVariable("salesOptionId") salesOptionId: Long,
        @RequestBody request: UpdateAdminSalesOptionRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionResponse>> =
        SuccessResponse.ok(AdminSalesOptionResponse.from(adminSalesOptionService.renameSalesOption(salesOptionId, request.name)))

    @PutMapping("/order")
    override fun replaceSalesOptionOrder(
        @RequestBody request: ReplaceAdminSalesOptionOrderRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesOptionListResponse>> =
        SuccessResponse.ok(
            AdminSalesOptionListResponse.from(
                adminSalesOptionService.replaceSalesOptionOrder(checkNotNull(request.kind), request.toSalesOptionIds()),
            ),
        )

    @DeleteMapping("/{salesOptionId}")
    override fun deleteSalesOption(
        @PathVariable("salesOptionId") salesOptionId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesOptionService.deleteSalesOption(salesOptionId)
        return SuccessResponse.ok()
    }
}
