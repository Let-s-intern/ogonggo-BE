package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.response.PageResponse
import com.ogonggo.adminapi.response.SuccessResponse
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvDuplicatePolicy
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadBulkDeleteRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadCustomFieldsRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadKindRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadMemberRequest
import com.ogonggo.adminapi.saleslead.presentation.request.AdminSalesLeadStageRequest
import com.ogonggo.adminapi.saleslead.presentation.request.CreateAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.request.ReplaceAdminSalesLeadRequest
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadBulkDeleteResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCsvImportResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadCustomFieldsResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadDetailResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadFilterCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadStageCountResponse
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadSummaryResponse
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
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
) : AdminSalesLeadApi {

    @GetMapping
    override fun getSalesLeads(
        @RequestParam(name = "page", defaultValue = "1") page: Int,
        @RequestParam(name = "size", defaultValue = "20") size: Int,
        @RequestParam(name = "kind", required = false) kind: SalesLeadKind?,
        @RequestParam(name = "stageOptionId", required = false) stageOptionId: Long?,
        @RequestParam(name = "categoryOptionId", required = false) categoryOptionId: Long?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "memberStatus", required = false) memberStatus: SalesLeadMemberStatus?,
        @RequestParam(name = "joined", required = false) joined: Boolean?,
        @RequestParam(name = "hasActiveDeal", required = false) hasActiveDeal: Boolean?,
    ): ResponseEntity<SuccessResponse<PageResponse<AdminSalesLeadSummaryResponse>>> {
        val result = adminSalesLeadService.getSalesLeads(
            condition = SalesLeadManagementSearchCondition(
                kind = kind,
                stageOptionId = stageOptionId,
                categoryOptionId = categoryOptionId,
                keyword = keyword?.takeIf { it.isNotBlank() },
                managerUserId = managerUserId,
                memberStatus = memberStatus,
                joined = joined,
                hasActiveDeal = hasActiveDeal,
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

    @GetMapping("/filter-counts")
    override fun getFilterCounts(
        @RequestParam(name = "kind", required = false) kind: SalesLeadKind?,
        @RequestParam(name = "stageOptionId", required = false) stageOptionId: Long?,
        @RequestParam(name = "categoryOptionId", required = false) categoryOptionId: Long?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadFilterCountResponse>> {
        val condition = SalesLeadManagementSearchCondition(
            kind = kind,
            stageOptionId = stageOptionId,
            categoryOptionId = categoryOptionId,
            keyword = keyword?.takeIf { it.isNotBlank() },
            managerUserId = managerUserId,
        )
        return SuccessResponse.ok(AdminSalesLeadFilterCountResponse.from(adminSalesLeadService.getFilterCounts(condition)))
    }

    @GetMapping("/stage-counts")
    override fun getStageCounts(
        @RequestParam(name = "kind", required = false) kind: SalesLeadKind?,
        @RequestParam(name = "categoryOptionId", required = false) categoryOptionId: Long?,
        @RequestParam(name = "keyword", required = false) keyword: String?,
        @RequestParam(name = "managerUserId", required = false) managerUserId: Long?,
        @RequestParam(name = "memberStatus", required = false) memberStatus: SalesLeadMemberStatus?,
        @RequestParam(name = "joined", required = false) joined: Boolean?,
        @RequestParam(name = "hasActiveDeal", required = false) hasActiveDeal: Boolean?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadStageCountResponse>> {
        val condition = SalesLeadManagementSearchCondition(
            kind = kind,
            categoryOptionId = categoryOptionId,
            keyword = keyword?.takeIf { it.isNotBlank() },
            managerUserId = managerUserId,
            memberStatus = memberStatus,
            joined = joined,
            hasActiveDeal = hasActiveDeal,
        )
        return SuccessResponse.ok(AdminSalesLeadStageCountResponse.from(adminSalesLeadService.getStageCounts(condition)))
    }

    @GetMapping("/{salesLeadId}")
    override fun getSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> =
        SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))

    /** 등록이 커밋된 뒤의 행을 다시 읽어 응답한다. */
    @PostMapping
    override fun createSalesLead(
        @RequestBody request: CreateAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        val salesLeadId = adminSalesLeadService.createSalesLead(
            request.toFields(),
            request.kindOrDefault(),
            request.stageOptionId,
            request.toContacts(),
        )
        return SuccessResponse.created(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 수정이 커밋된 뒤의 행을 다시 읽어 응답한다. */
    @PutMapping("/{salesLeadId}")
    override fun replaceSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: ReplaceAdminSalesLeadRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.replaceSalesLead(salesLeadId, request.toFields(), request.toContactsOrNull())
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    @DeleteMapping("/{salesLeadId}")
    override fun deleteSalesLead(
        @PathVariable("salesLeadId") salesLeadId: Long,
    ): ResponseEntity<SuccessResponse<Unit>> {
        adminSalesLeadService.deleteSalesLead(salesLeadId)
        return SuccessResponse.ok()
    }

    /** 삭제는 하나를 가리킬 경로가 없는 여러 건 명령이라 POST로 받고 200으로 건수를 돌려준다. */
    @PostMapping("/deletions")
    override fun deleteSalesLeads(
        @RequestBody request: AdminSalesLeadBulkDeleteRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadBulkDeleteResponse>> =
        SuccessResponse.ok(AdminSalesLeadBulkDeleteResponse.from(adminSalesLeadService.deleteSalesLeads(request.toSalesLeadIds())))

    /** 단계 변경이 커밋된 뒤의 행을 다시 읽어 응답한다. */
    @PatchMapping("/{salesLeadId}/stage")
    override fun changeStage(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadStageRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.changeStage(salesLeadId, adminUserId, request.requiredStageOptionId(), request.contentOrNull())
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 구분 바꾸기가 커밋된 뒤의 행을 다시 읽어 응답한다. 같은 행이라 새 식별자가 없어 200이다. */
    @PatchMapping("/{salesLeadId}/kind")
    override fun changeKind(
        @AuthenticationPrincipal adminUserId: Long,
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadKindRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.changeKind(salesLeadId, adminUserId, request.requiredKind())
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    @PatchMapping("/{salesLeadId}/custom-fields")
    override fun updateCustomFields(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadCustomFieldsRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCustomFieldsResponse>> =
        SuccessResponse.ok(AdminSalesLeadCustomFieldsResponse.from(adminSalesLeadService.mergeCustomFields(salesLeadId, request.values)))

    /** 연결이 커밋된 뒤의 행을 다시 읽어 응답한다. */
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

    /** 후보 아님은 하나를 가리킬 새 식별자가 없는 상태 전이 명령이라 201이 아니라 200으로 상세를 돌려준다. */
    @PostMapping("/{salesLeadId}/member-candidate-dismissals")
    override fun dismissMemberCandidate(
        @PathVariable("salesLeadId") salesLeadId: Long,
        @RequestBody request: AdminSalesLeadMemberRequest,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadDetailResponse>> {
        adminSalesLeadService.dismissMemberCandidate(salesLeadId, request.userId)
        return SuccessResponse.ok(AdminSalesLeadDetailResponse.from(adminSalesLeadService.getSalesLead(salesLeadId)))
    }

    /** 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200으로 건수를 돌려준다. */
    @PostMapping("/csv-import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    override fun importCsv(
        @AuthenticationPrincipal adminUserId: Long,
        @RequestPart("file") file: MultipartFile,
        @RequestParam(name = "duplicatePolicy", required = false) duplicatePolicy: AdminSalesLeadCsvDuplicatePolicy?,
    ): ResponseEntity<SuccessResponse<AdminSalesLeadCsvImportResponse>> {
        if (file.isEmpty) {
            throw InvalidRequestFieldException("file", "파일이 비어 있습니다.")
        }
        val result = adminSalesLeadService.importCsv(adminUserId, file.bytes, duplicatePolicy ?: AdminSalesLeadCsvDuplicatePolicy.SKIP)
        return SuccessResponse.ok(AdminSalesLeadCsvImportResponse.from(result))
    }
}
