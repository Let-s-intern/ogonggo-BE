package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.customer.presentation.response.AdminCustomerDetailResponse
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadStageRequest
import com.ogonggo.adminapi.saleslead.presentation.request.CreateAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.request.ReplaceAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCsvImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadDetailResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadMemberCandidateCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadStageCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadSummaryResponse
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import org.springframework.http.MediaType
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
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@Validated
@RestController
@RequestMapping("/api/v1/admin/sales-leads")
class AdminSalesLeadController(
    private val adminSalesLeadService: AdminSalesLeadService,
    private val adminCustomerService: AdminCustomerService,
) : AdminSalesLeadApi {

    @GetMapping
    override fun getSalesLeads(
        @RequestParam(name = "page", defaultValue = "1") page: Int,
        @RequestParam(name = "size", defaultValue = "20") size: Int,
        @RequestParam(name = "stage", required = false) stage: SalesLeadStage?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "memberStatus", required = false) memberStatus: SalesLeadMemberStatus?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadSummaryResponse>>> {
        val result = adminSalesLeadService.getSalesLeads(
            condition = SalesLeadManagementSearchCondition(
                stage = stage,
                keyword = keyword?.takeIf { it.isNotBlank() },
                memberStatus = memberStatus,
            ),
            page = page - 1,
            size = size,
        )
        return SuccessResponse.ok(
            PageResponse.fromZeroBased(
                items = result.items.map(AdminSalesLeadSummaryResponse::from),
                page = result.page,
                size = result.size,
                totalElements = result.totalElements,
                totalPages = result.totalPages,
            ),
        )
    }

    @GetMapping("/stage-counts")
    override fun getStageCounts(): ResponseEntity<SuccessResponse<AdminSalesLeadStageCountResponse>> =
        SuccessResponse.ok(AdminSalesLeadStageCountResponse.from(adminSalesLeadService.getStageCounts()))

    @GetMapping("/member-candidate-counts")
    override fun getMemberCandidateCounts(): ResponseEntity<SuccessResponse<AdminSalesLeadMemberCandidateCountResponse>> =
        SuccessResponse.ok(AdminSalesLeadMemberCandidateCountResponse.from(adminSalesLeadService.getMemberCandidateCounts()))

    @GetMapping("/{salesLeadId}")
    override fun getSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> =
        SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))

    /** 등록이 커밋된 뒤의 리드를 다시 읽어 응답한다. */
    @PostMapping
    override fun createSalesLead(
        @RequestBody request: CreateAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        val salesLeadId = adminSalesLeadService.createSalesLead(request.toFields(), request.stage)
        return SuccessResponse.created(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 수정이 커밋된 뒤의 리드를 다시 읽어 응답한다. */
    @PutMapping("/{salesLeadId}")
    override fun replaceSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: ReplaceAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.replaceSalesLead(salesLeadId, request.toFields())
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    @DeleteMapping("/{salesLeadId}")
    override fun deleteSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesLeadService.deleteSalesLead(salesLeadId)
        return SuccessResponse.ok()
    }

    /** 단계 변경이 커밋된 뒤의 리드를 다시 읽어 응답한다. */
    @PatchMapping("/{salesLeadId}/stage")
    override fun changeStage(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.changeStage(salesLeadId, adminUserId, request.stage, request.contentOrNull())
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 보내기가 커밋된 뒤 새 고객사를 다시 읽어 응답한다. 새 고객사가 생기므로 201이다. */
    @PostMapping("/{salesLeadId}/customer-conversion")
    override fun convertToCustomer(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<AdminCustomerDetailResponse>> {
        val customerId = adminSalesLeadService.convertToCustomer(salesLeadId)
        return SuccessResponse.created(AdminCustomerDetailResponse.from(adminCustomerService.getCustomer(customerId)))
    }

    /** 연결이 커밋된 뒤의 리드를 다시 읽어 응답한다. */
    @PutMapping("/{salesLeadId}/member-link")
    override fun linkMember(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.linkMember(salesLeadId, request.userId)
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    @DeleteMapping("/{salesLeadId}/member-link")
    override fun unlinkMember(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesLeadService.unlinkMember(salesLeadId)
        return SuccessResponse.ok()
    }

    /** 후보 아님은 하나를 가리킬 새 식별자가 없는 상태 전이 명령이라 201이 아니라 200으로 리드 상세를 돌려준다. */
    @PostMapping("/{salesLeadId}/member-candidate-dismissals")
    override fun dismissMemberCandidate(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.dismissMemberCandidate(salesLeadId, request.userId)
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 리드 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200으로 건수를 돌려준다. */
    @PostMapping("/csv-import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    override fun importCsv(
        @AuthenticationPrincipal adminUserId: Long,
        @RequestPart("file") file: MultipartFile,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCsvImportResponse>> {
        if (file.isEmpty) {
            throw InvalidRequestFieldException("file", "파일이 비어 있습니다.")
        }
        return SuccessResponse.ok(AdminSalesLeadCsvImportResponse.from(adminSalesLeadService.importCsv(adminUserId, file.bytes)))
    }
}
