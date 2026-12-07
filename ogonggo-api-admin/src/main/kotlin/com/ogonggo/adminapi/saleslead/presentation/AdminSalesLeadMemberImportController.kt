package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberImportService
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberImportRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadMemberImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadUnlinkedMemberResponse
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-leads")
class AdminSalesLeadMemberImportController(
    private val adminSalesLeadMemberImportService: AdminSalesLeadMemberImportService,
) : AdminSalesLeadMemberImportApi {

    @GetMapping("/unlinked-company-members")
    override fun getUnlinkedMembers(
        @RequestParam(name = "page", defaultValue = "1") page: Int,
        @RequestParam(name = "size", defaultValue = "20") size: Int,
        @RequestParam(name = "keyword", required = false) keyword: String?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadUnlinkedMemberResponse>>> {
        val result = adminSalesLeadMemberImportService.getUnlinkedMembers(keyword?.takeIf { it.isNotBlank() }, page - 1, size)
        return SuccessResponse.ok(
            PageResponse.fromZeroBased(
                items = result.items.map(AdminSalesLeadUnlinkedMemberResponse::from),
                page = result.page,
                size = result.size,
                totalElements = result.totalElements,
                totalPages = result.totalPages,
            ),
        )
    }

    /** 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200으로 건수를 돌려준다. */
    @PostMapping("/member-imports")
    override fun importMembers(
        @RequestBody request: AdminSalesLeadMemberImportRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadMemberImportResponse>> =
        SuccessResponse.ok(AdminSalesLeadMemberImportResponse.from(adminSalesLeadMemberImportService.importMembers(request.toUserIds())))
}
