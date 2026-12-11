package com.ogonggo.adminapi.salesdeal.presentation

import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.salesboard.presentation.request.AdminSalesBoardTableRequest
import com.ogonggo.adminapi.salesboard.presentation.response.AdminSalesBoardTableResponse
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealService
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealBulkDeleteRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealContractLinkRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealCustomFieldsRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealImportRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.AdminSalesDealOptionsRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.CreateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.request.UpdateAdminSalesDealRequest
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealBulkDeleteResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealCustomFieldsResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealImportResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealListResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealOptionsResponse
import com.ogonggo.adminapi.salesdeal.presentation.response.AdminSalesDealResponse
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
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-deals")
class AdminSalesDealController(
    private val adminSalesDealService: AdminSalesDealService,
) : AdminSalesDealApi {

    @GetMapping
    override fun getSalesDeals(): ResponseEntity<SuccessResponse<AdminSalesDealListResponse>> =
        SuccessResponse.ok(AdminSalesDealListResponse.from(adminSalesDealService.getDeals()))

    /** 만들기가 커밋된 뒤의 딜을 다시 읽어 응답한다. */
    @PostMapping
    override fun createSalesDeal(
        @AuthenticationPrincipal adminUserId: Long,
        @RequestBody request: CreateAdminSalesDealRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>> {
        val salesDealId = adminSalesDealService.createDeal(adminUserId, request.toCommand())
        return SuccessResponse.created(AdminSalesDealResponse.from(adminSalesDealService.getDeal(salesDealId)))
    }

    /** 고치기가 커밋된 뒤의 딜을 다시 읽어 응답한다. */
    @PatchMapping("/{salesDealId}")
    override fun updateSalesDeal(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesDealId") salesDealId: Long,
        @RequestBody request: UpdateAdminSalesDealRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>> {
        adminSalesDealService.updateDeal(adminUserId, salesDealId, request.toCommand())
        return SuccessResponse.ok(AdminSalesDealResponse.from(adminSalesDealService.getDeal(salesDealId)))
    }

    /** 연결이 커밋된 뒤의 딜을 다시 읽어 응답한다. */
    @PutMapping("/{salesDealId}/advertisement-contract")
    override fun linkAdvertisementContract(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesDealId") salesDealId: Long,
        @RequestBody request: AdminSalesDealContractLinkRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealResponse>> {
        adminSalesDealService.linkAdvertisementContract(adminUserId, salesDealId, request.toAdvertisementContractId())
        return SuccessResponse.ok(AdminSalesDealResponse.from(adminSalesDealService.getDeal(salesDealId)))
    }

    @DeleteMapping("/{salesDealId}/advertisement-contract")
    override fun unlinkAdvertisementContract(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesDealId") salesDealId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesDealService.unlinkAdvertisementContract(adminUserId, salesDealId)
        return SuccessResponse.ok()
    }

    @DeleteMapping("/{salesDealId}")
    override fun deleteSalesDeal(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesDealId") salesDealId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesDealService.deleteDeal(adminUserId, salesDealId)
        return SuccessResponse.ok()
    }

    /** 삭제는 하나를 가리킬 경로가 없는 여러 건 명령이라 POST로 받고 200으로 건수를 돌려준다. */
    @PostMapping("/deletions")
    override fun deleteSalesDeals(
        @AuthenticationPrincipal adminUserId: Long,
        @RequestBody request: AdminSalesDealBulkDeleteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealBulkDeleteResponse>> =
        SuccessResponse.ok(
            AdminSalesDealBulkDeleteResponse.from(adminSalesDealService.deleteDeals(adminUserId, request.toSalesDealIds())),
        )

    @PatchMapping("/{salesDealId}/custom-fields")
    override fun updateCustomFields(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesDealId") salesDealId: Long,
        @RequestBody request: AdminSalesDealCustomFieldsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealCustomFieldsResponse>> =
        SuccessResponse.ok(
            AdminSalesDealCustomFieldsResponse.from(adminSalesDealService.mergeCustomFields(adminUserId, salesDealId, request.values)),
        )

    @GetMapping("/options")
    override fun getOptions(): ResponseEntity<SuccessResponse<AdminSalesDealOptionsResponse>> =
        SuccessResponse.ok(AdminSalesDealOptionsResponse.from(adminSalesDealService.getStages()))

    /** 저장이 커밋된 뒤의 목록을 다시 읽어 응답한다. */
    @PutMapping("/options")
    override fun replaceOptions(
        @RequestBody request: AdminSalesDealOptionsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealOptionsResponse>> {
        adminSalesDealService.replaceStages(request.toStages())
        return SuccessResponse.ok(AdminSalesDealOptionsResponse.from(adminSalesDealService.getStages()))
    }

    @GetMapping("/table")
    override fun getTable(): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>> =
        SuccessResponse.ok(AdminSalesBoardTableResponse.from(adminSalesDealService.getTable()))

    /** 저장이 커밋된 뒤의 문서를 다시 읽어 응답한다. */
    @PutMapping("/table")
    override fun replaceTable(
        @RequestBody request: AdminSalesBoardTableRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesBoardTableResponse>> {
        adminSalesDealService.replaceTable(request.toProperties(), request.view)
        return SuccessResponse.ok(AdminSalesBoardTableResponse.from(adminSalesDealService.getTable()))
    }

    /** 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200으로 건수를 돌려준다. */
    @PostMapping("/imports")
    override fun importDeals(
        @RequestBody request: AdminSalesDealImportRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesDealImportResponse>> =
        SuccessResponse.ok(AdminSalesDealImportResponse.from(adminSalesDealService.importDeals(request.toCommands())))
}
