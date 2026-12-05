package com.ogonggo.adminapi.customer.presentation

import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerMemberRequest
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerRequest
import com.ogonggo.adminapi.customer.presentation.request.AdminCustomerStageRequest
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerDetailResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerFilterCountResponse
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerSummaryResponse
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerStage
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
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
@RequestMapping("/api/v1/admin/customers")
class AdminCustomerController(
    private val adminCustomerService: AdminCustomerService,
) : AdminCustomerApi {

    @GetMapping
    override fun getCustomers(
        @RequestParam(name = "page", defaultValue = "1") page: Int,
        @RequestParam(name = "size", defaultValue = "20") size: Int,
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "joined", required = false) joined: Boolean?,
        @RequestParam(name = "hasActiveDeal", required = false) hasActiveDeal: Boolean?,
        @RequestParam(name = "stage", required = false) stage: CustomerStage?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminCustomerSummaryResponse>>> {
        val result = adminCustomerService.getCustomers(
            condition = CustomerManagementSearchCondition(
                keyword = keyword?.takeIf { it.isNotBlank() },
                managerUserId = managerUserId,
                joined = joined,
                hasActiveDeal = hasActiveDeal,
                stage = stage,
            ),
            page = page - 1,
            size = size,
        )
        return SuccessResponse.ok(
            PageResponse.fromZeroBased(
                items = result.items.map(AdminCustomerSummaryResponse::from),
                page = result.page,
                size = result.size,
                totalElements = result.totalElements,
                totalPages = result.totalPages,
            ),
        )
    }

    @GetMapping("/filter-counts")
    override fun getFilterCounts(
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
    ): ResponseEntity<SuccessResponse<AdminCustomerFilterCountResponse>> {
        val condition = CustomerManagementSearchCondition(keyword = keyword?.takeIf { it.isNotBlank() }, managerUserId = managerUserId)
        return SuccessResponse.ok(AdminCustomerFilterCountResponse.from(adminCustomerService.getFilterCounts(condition)))
    }

    @GetMapping("/{customerId}")
    override fun getCustomer(
        @PathVariable("customerId") customerId: Long,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> =
        SuccessResponse.ok(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))

    /** 등록이 커밋된 뒤의 고객사를 다시 읽어 응답한다. */
    @PostMapping
    override fun createCustomer(
        @RequestBody request: AdminCustomerRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> {
        val customerId = adminCustomerService.createCustomer(request.toFields())
        return SuccessResponse.created(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))
    }

    /** 수정이 커밋된 뒤의 고객사를 다시 읽어 응답한다. */
    @PutMapping("/{customerId}")
    override fun replaceCustomer(
        @PathVariable("customerId") customerId: Long,
        @RequestBody request: AdminCustomerRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> {
        adminCustomerService.replaceCustomer(customerId, request.toFields())
        return SuccessResponse.ok(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))
    }

    /** 단계 변경이 커밋된 뒤의 고객사를 다시 읽어 응답한다. */
    @PatchMapping("/{customerId}/stage")
    override fun changeStage(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("customerId") customerId: Long,
        @RequestBody request: AdminCustomerStageRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> {
        adminCustomerService.changeStage(customerId, adminUserId, request.stage, request.contentOrNull())
        return SuccessResponse.ok(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))
    }

    @DeleteMapping("/{customerId}")
    override fun deleteCustomer(
        @PathVariable("customerId") customerId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminCustomerService.deleteCustomer(customerId)
        return SuccessResponse.ok()
    }

    /** 연결이 커밋된 뒤의 고객사를 다시 읽어 응답한다. */
    @PutMapping("/{customerId}/member-link")
    override fun linkMember(
        @PathVariable("customerId") customerId: Long,
        @RequestBody request: AdminCustomerMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> {
        adminCustomerService.linkMember(customerId, request.userId)
        return SuccessResponse.ok(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))
    }

    @DeleteMapping("/{customerId}/member-link")
    override fun unlinkMember(
        @PathVariable("customerId") customerId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminCustomerService.unlinkMember(customerId)
        return SuccessResponse.ok()
    }
}
