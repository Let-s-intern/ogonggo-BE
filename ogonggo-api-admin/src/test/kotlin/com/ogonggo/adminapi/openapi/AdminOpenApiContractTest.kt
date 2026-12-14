package com.ogonggo.adminapi.openapi

import com.fasterxml.jackson.databind.ObjectMapper
import com.ogonggo.adminapi.config.ADMIN_INTERNAL_API_KEY_SCHEME
import com.ogonggo.adminapi.ingestion.work24.implement.Work24Api
import com.ogonggo.adminapi.ingestion.work24.presentation.pathName
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:ogonggo-admin-openapi;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true",
    ],
)
@AutoConfigureMockMvc
class AdminOpenApiContractTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val objectMapper: ObjectMapper,
) {

    /** 사용자 API와 같은 이유로 operationId를 코드에서 정하고, 겹치거나 자동 접미사가 붙으면 빌드를 깨뜨린다. */
    @Test
    fun `모든 operationId는 유일하며 자동 생성 접미사가 붙지 않는다`() {
        val document = openApiDocument()

        val operationIds = document.at("/paths").fields().asSequence()
            .flatMap { (path, operations) ->
                operations.fields().asSequence().map { (method, operation) ->
                    "$method $path" to operation.at("/operationId").asText()
                }
            }
            .toList()

        assertTrue(operationIds.none { (_, id) -> id.isEmpty() }, "operationId가 없는 작업: $operationIds")
        assertTrue(operationIds.none { (_, id) -> id.matches(Regex(".*_\\d+$")) }, "접미사가 붙은 작업: $operationIds")
        assertTrue(operationIds.groupBy { it.second }.all { it.value.size == 1 }, "operationId가 겹칩니다: $operationIds")
    }

    @Test
    fun `관리자 콘솔 API는 Bearer 인증을 요구하고 목록 기본 크기는 20이다`() {
        val document = openApiDocument()

        val jobs = document.at("/paths/~1api~1v1~1admin~1jobs/get")
        assertTrue(jobs.at("/security/0/BearerAuth").isArray)
        assertEquals(
            "20",
            jobs.at("/parameters").first { it.at("/name").asText() == "size" }.at("/schema/default").asText(),
        )
        listOf(
            "/paths/~1api~1v1~1admin~1jobs~1{jobId}/patch",
            "/paths/~1api~1v1~1admin~1jobs~1{jobId}/delete",
            "/paths/~1api~1v1~1admin~1jobs~1{jobId}~1inspection/put",
            "/paths/~1api~1v1~1admin~1jobs~1{jobId}~1inspection/delete",
            "/paths/~1api~1v1~1admin~1jobs~1today/get",
            "/paths/~1api~1v1~1admin~1jobs~1today/put",
            "/paths/~1api~1v1~1admin~1bootcamps/get",
            "/paths/~1api~1v1~1admin~1bootcamps~1{bootcampId}/patch",
            "/paths/~1api~1v1~1admin~1bootcamps~1{bootcampId}/put",
            "/paths/~1api~1v1~1admin~1recruitment-posts/get",
            "/paths/~1api~1v1~1admin~1recruitment-posts~1visibility/patch",
            "/paths/~1api~1v1~1admin~1concerns/get",
            "/paths/~1api~1v1~1admin~1concerns~1{concernId}/get",
            "/paths/~1api~1v1~1admin~1concerns~1visibility/patch",
            "/paths/~1api~1v1~1admin~1content-reviews/get",
            "/paths/~1api~1v1~1admin~1content-reviews~1{type}~1{id}/patch",
            "/paths/~1api~1v1~1admin~1content-reviews~1{type}~1{id}~1undo/patch",
            "/paths/~1api~1v1~1admin~1content-rejections/get",
            "/paths/~1api~1v1~1admin~1content-rejections~1{type}~1{id}/patch",
            "/paths/~1api~1v1~1admin~1announcements/get",
            "/paths/~1api~1v1~1admin~1announcements/post",
            "/paths/~1api~1v1~1admin~1announcements~1{announcementId}/get",
            "/paths/~1api~1v1~1admin~1announcements~1{announcementId}/patch",
            "/paths/~1api~1v1~1admin~1announcements~1{announcementId}/delete",
            "/paths/~1api~1v1~1admin~1work24~1{apiName}/get",
            "/paths/~1api~1v1~1admin~1work24-job-fields/get",
            "/paths/~1api~1v1~1admin~1work24-job-fields~1{jobField}/put",
            "/paths/~1api~1v1~1admin~1service-feedbacks/get",
            "/paths/~1api~1v1~1admin~1general-members/get",
            "/paths/~1api~1v1~1admin~1company-members/get",
            "/paths/~1api~1v1~1admin~1general-members~1{userId}/get",
            "/paths/~1api~1v1~1admin~1company-members~1{userId}/get",
            "/paths/~1api~1v1~1admin~1advertisement-inquiries/get",
            "/paths/~1api~1v1~1admin~1advertisement-inquiries~1today-count/get",
            "/paths/~1api~1v1~1admin~1advertisement-inquiries~1{inquiryId}~1status/patch",
            "/paths/~1api~1v1~1admin~1advertisement-inquiries~1{inquiryId}~1memo/patch",
            "/paths/~1api~1v1~1admin~1company-content-priority/get",
            "/paths/~1api~1v1~1admin~1company-content-priority/put",
            "/paths/~1api~1v1~1admin~1feature-flags/get",
            "/paths/~1api~1v1~1admin~1feature-flags~1{key}/patch",
            "/paths/~1api~1v1~1admin~1sales-leads/get",
            "/paths/~1api~1v1~1admin~1sales-leads/post",
            "/paths/~1api~1v1~1admin~1sales-leads~1stage-counts/get",
            "/paths/~1api~1v1~1admin~1sales-leads~1filter-counts/get",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1member-link/put",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1member-link/delete",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1member-candidate-dismissals/post",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}/get",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}/put",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}/delete",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1stage/patch",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1kind/patch",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1custom-fields/patch",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1timeline-notes/post",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1timeline-notes~1{noteId}/put",
            "/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1timeline-notes~1{noteId}/delete",
            "/paths/~1api~1v1~1admin~1sales-leads~1csv-import/post",
            "/paths/~1api~1v1~1admin~1sales-leads~1unlinked-company-members/get",
            "/paths/~1api~1v1~1admin~1sales-leads~1member-imports/post",
            "/paths/~1api~1v1~1admin~1sales-leads~1deletions/post",
            "/paths/~1api~1v1~1admin~1sales-board~1cards/get",
            "/paths/~1api~1v1~1admin~1sales-board~1cards~1{salesLeadId}~1stage/patch",
            "/paths/~1api~1v1~1admin~1sales-board~1calendar/get",
            "/paths/~1api~1v1~1admin~1sales-board~1table/get",
            "/paths/~1api~1v1~1admin~1sales-board~1table/put",
            "/paths/~1api~1v1~1admin~1sales-options/get",
            "/paths/~1api~1v1~1admin~1sales-options/post",
            "/paths/~1api~1v1~1admin~1sales-options~1{salesOptionId}/patch",
            "/paths/~1api~1v1~1admin~1sales-options~1{salesOptionId}/delete",
            "/paths/~1api~1v1~1admin~1sales-options~1order/put",
            "/paths/~1api~1v1~1admin~1sales-deals/get",
            "/paths/~1api~1v1~1admin~1sales-deals/post",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}/patch",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}/delete",
            "/paths/~1api~1v1~1admin~1sales-deals~1deletions/post",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1custom-fields/patch",
            "/paths/~1api~1v1~1admin~1sales-deals~1options/get",
            "/paths/~1api~1v1~1admin~1sales-deals~1options/put",
            "/paths/~1api~1v1~1admin~1sales-deals~1table/get",
            "/paths/~1api~1v1~1admin~1sales-deals~1table/put",
            "/paths/~1api~1v1~1admin~1sales-deals~1imports/post",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/put",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/delete",
            "/paths/~1api~1v1~1admin~1advertisement-contracts/post",
            "/paths/~1api~1v1~1admin~1ec2-instances/get",
            "/paths/~1api~1v1~1admin~1ec2-instances~1{instance}~1start/post",
            "/paths/~1api~1v1~1admin~1ec2-instances~1{instance}~1stop/post",
        ).forEach { pointer ->
            assertTrue(document.at("$pointer/security/0/BearerAuth").isArray, "인증 명세가 없습니다: $pointer")
        }
    }

    @Test
    fun `기능 플래그 목록과 켜기·끄기는 설명·변경자와 없는 key 404를 명세한다`() {
        val document = openApiDocument()

        val list = document.at("/paths/~1api~1v1~1admin~1feature-flags/get")
        assertEquals("listFeatureFlags", list.at("/operationId").asText())
        assertTrue(list.at("/responses/200/content/application~1json/schema").isObject)
        val item = document.at("/components/schemas/AdminFeatureFlagResponse/properties")
        listOf("key", "enabled", "description", "updatedAt", "updatedBy").forEach { field ->
            assertTrue(item.has(field), field)
        }
        assertTrue(item.at("/updatedBy/nullable").asBoolean())

        val update = document.at("/paths/~1api~1v1~1admin~1feature-flags~1{key}/patch")
        assertEquals("updateFeatureFlag", update.at("/operationId").asText())
        assertTrue(update.at("/responses/200/content/application~1json/schema").isObject)
        assertTrue(update.at("/responses/404/description").asText().startsWith("FEATURE_FLAG_NOT_FOUND"))
        assertEquals(setOf("enabled"), document.at("/components/schemas/UpdateFeatureFlagRequest/properties").fieldNames().asSequence().toSet())
        assertEquals("enabled", document.at("/components/schemas/UpdateFeatureFlagRequest/required/0").asText())
        // 플래그를 새로 만드는 API는 없다(PRD D1).
        assertFalse(document.at("/paths/~1api~1v1~1admin~1feature-flags/post").isObject)
    }

    @Test
    fun `리드 CSV 업로드는 multipart file과 중복 정책을 받고 건수와 건너뛴 행 번호를 돌려준다`() {
        val document = openApiDocument()

        val upload = document.at("/paths/~1api~1v1~1admin~1sales-leads~1csv-import/post")
        assertEquals("importSalesLeadCsv", upload.at("/operationId").asText())
        val multipart = upload.at("/requestBody/content/multipart~1form-data/schema")
        assertTrue(multipart.at("/properties/file").isObject)
        assertEquals("file", multipart.at("/required/0").asText())
        val result = document.at("/components/schemas/AdminSalesLeadCsvImportResponse/properties")
        assertEquals(
            setOf("createdCount", "overwrittenCount", "skippedCount", "skippedRowNumbers"),
            result.fieldNames().asSequence().toSet(),
        )
        val policy = upload.at("/parameters").single { it.at("/name").asText() == "duplicatePolicy" }
        assertEquals(listOf("SKIP", "OVERWRITE", "CREATE"), policy.at("/schema/enum").map { it.asText() })
    }

    @Test
    fun `리드에 없는 비즈니스 회원 목록·옮기기와 여러 건 삭제의 작업 이름과 요청·응답을 명세한다`() {
        val document = openApiDocument()

        val list = document.at("/paths/~1api~1v1~1admin~1sales-leads~1unlinked-company-members/get")
        assertEquals("listUnlinkedCompanyMembers", list.at("/operationId").asText())
        assertEquals(setOf("page", "size", "keyword"), list.at("/parameters").map { it.at("/name").asText() }.toSet())
        val item = document.at("/components/schemas/AdminSalesLeadUnlinkedMemberResponse/properties")
        assertTrue(
            item.fieldNames().asSequence().toSet().containsAll(
                setOf("userId", "email", "organizationName", "managerName", "managerTitle", "managerPhone", "notificationEmail", "joinedAt", "similarSalesLeadId"),
            ),
        )
        val deletions = document.at("/paths/~1api~1v1~1admin~1sales-leads~1deletions/post")
        assertEquals("deleteSalesLeads", deletions.at("/operationId").asText())
        assertEquals(500, document.at("/components/schemas/AdminSalesLeadBulkDeleteRequest/properties/salesLeadIds/maxItems").asInt())
        assertEquals(
            setOf("deletedCount", "skippedCount"),
            document.at("/components/schemas/AdminSalesLeadBulkDeleteResponse/properties").fieldNames().asSequence().toSet(),
        )
        val import = document.at("/paths/~1api~1v1~1admin~1sales-leads~1member-imports/post")
        assertEquals("importCompanyMembersAsSalesLeads", import.at("/operationId").asText())
        assertEquals(500, document.at("/components/schemas/AdminSalesLeadMemberImportRequest/properties/userIds/maxItems").asInt())
        assertEquals(
            setOf("createdCount", "linkedCount", "skippedCount"),
            document.at("/components/schemas/AdminSalesLeadMemberImportResponse/properties").fieldNames().asSequence().toSet(),
        )
    }

    @Test
    fun `세일즈 보드 표 문서는 작업 이름과 속성 타입 enum, id 모양과 개수 제한, 400 을 명세한다`() {
        val document = openApiDocument()

        assertEquals("getSalesBoardTable", document.at("/paths/~1api~1v1~1admin~1sales-board~1table/get/operationId").asText())
        val replace = document.at("/paths/~1api~1v1~1admin~1sales-board~1table/put")
        assertEquals("replaceSalesBoardTable", replace.at("/operationId").asText())
        assertTrue(replace.at("/responses/200/content/application~1json/schema").isObject)
        assertTrue(replace.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertEquals(
            setOf("properties", "view"),
            document.at("/components/schemas/AdminSalesBoardTableResponse/properties").fieldNames().asSequence().toSet(),
        )
        val request = document.at("/components/schemas/AdminSalesBoardTableRequest")
        assertEquals(setOf("properties", "view"), request.at("/required").map { it.asText() }.toSet())
        assertEquals(50, request.at("/properties/properties/maxItems").asInt())
        assertEquals("object", request.at("/properties/view/type").asText())
        val property = document.at("/components/schemas/AdminSalesBoardTablePropertyRequest/properties")
        assertEquals("^c_[A-Za-z0-9_-]{0,40}$", property.at("/id/pattern").asText())
        assertEquals(100, property.at("/options/maxItems").asInt())
        assertEquals(
            listOf("TEXT", "NUMBER", "DATE", "SELECT", "MULTI_SELECT", "CHECKBOX", "URL"),
            document.at("/components/schemas/AdminSalesBoardTablePropertyResponse/properties/type/enum").map { it.asText() },
        )
    }

    @Test
    fun `리드 사용자 속성 값 합치기는 작업 이름과 응답, 400·404 를 명세하고 상세는 customFields 를 싣는다`() {
        val document = openApiDocument()

        val update = document.at("/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1custom-fields/patch")
        assertEquals("updateSalesLeadCustomFields", update.at("/operationId").asText())
        assertTrue(update.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertTrue(update.at("/responses/404/description").asText().startsWith("SALES_LEAD_NOT_FOUND"))
        assertEquals("values", document.at("/components/schemas/AdminSalesLeadCustomFieldsRequest/required/0").asText())
        assertEquals("object", document.at("/components/schemas/AdminSalesLeadCustomFieldsRequest/properties/values/type").asText())
        assertEquals(
            setOf("salesLeadId", "customFields"),
            document.at("/components/schemas/AdminSalesLeadCustomFieldsResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals("object", document.at("/components/schemas/AdminSalesLeadDetailResponse/properties/customFields/type").asText())
    }

    @Test
    fun `세일즈 딜 API는 작업 이름과 금액·결제·기간이 빠진 딜·리드 요약 항목, 보낸 칸만 받는 고치기 본문과 오류를 명세한다`() {
        val document = openApiDocument()

        mapOf(
            "/paths/~1api~1v1~1admin~1sales-deals/get" to "listSalesDeals",
            "/paths/~1api~1v1~1admin~1sales-deals/post" to "createSalesDeal",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}/patch" to "updateSalesDeal",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}/delete" to "deleteSalesDeal",
            "/paths/~1api~1v1~1admin~1sales-deals~1deletions/post" to "deleteSalesDeals",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1custom-fields/patch" to "updateSalesDealCustomFields",
            "/paths/~1api~1v1~1admin~1sales-deals~1options/get" to "getSalesDealOptions",
            "/paths/~1api~1v1~1admin~1sales-deals~1options/put" to "replaceSalesDealOptions",
            "/paths/~1api~1v1~1admin~1sales-deals~1table/get" to "getSalesDealTable",
            "/paths/~1api~1v1~1admin~1sales-deals~1table/put" to "replaceSalesDealTable",
            "/paths/~1api~1v1~1admin~1sales-deals~1imports/post" to "importSalesDeals",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/put" to "replaceSalesDealAdvertisementContract",
            "/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/delete" to "deleteSalesDealAdvertisementContract",
        ).forEach { (pointer, operationId) ->
            assertEquals(operationId, document.at("$pointer/operationId").asText(), pointer)
        }
        assertEquals(
            setOf(
                "id", "salesLeadId", "salesLead", "name", "stageId", "manager", "memo",
                "legacyId", "customFields", "advertisementContract", "createdAt",
            ),
            document.at("/components/schemas/AdminSalesDealResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertTrue(document.at("/components/schemas/AdminSalesDealPaymentResponse").isMissingNode)
        assertEquals(
            setOf("salesLeadId", "name", "stageId", "managerUserId", "memo", "legacyId", "customFields"),
            document.at("/components/schemas/CreateAdminSalesDealRequest/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(
            setOf("id", "companyName", "contractName", "recruitmentTitle", "status", "paymentAmount", "paid", "paidDate", "products"),
            document.at("/components/schemas/AdminSalesDealContractResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(
            setOf("productName", "startDate", "endDate"),
            document.at("/components/schemas/AdminSalesDealContractProductResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertTrue(document.at("/components/schemas/AdminSalesDealResponse/properties/advertisementContract").isObject)
        val linkContract = document.at("/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/put")
        assertEquals(
            "#/components/schemas/AdminSalesDealContractLinkRequest",
            linkContract.at("/requestBody/content/application~1json/schema/\$ref").asText(),
        )
        assertTrue(linkContract.at("/responses/404/description").asText().contains("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertTrue(linkContract.at("/responses/409/description").asText().contains("ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL"))
        assertTrue(linkContract.at("/responses/409/description").asText().contains("SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED"))
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}~1advertisement-contract/delete/responses/404/description").asText()
                .startsWith("SALES_DEAL_NOT_FOUND"),
        )
        assertEquals(
            setOf("id", "kind", "companyName", "name", "title", "email", "stage", "category", "manager", "customFields"),
            document.at("/components/schemas/AdminSalesDealLeadResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(
            setOf("salesLeadId", "name", "stageId", "managerUserId", "memo", "legacyId"),
            document.at("/components/schemas/UpdateAdminSalesDealRequest/properties").fieldNames().asSequence().toSet(),
        )
        assertTrue(document.at("/paths/~1api~1v1~1admin~1sales-deals/post/responses/201/content/application~1json/schema").isObject)
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-deals/post/responses/404/description").asText().startsWith("SALES_LEAD_NOT_FOUND"),
        )
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-deals~1{salesDealId}/patch/responses/404/description").asText()
                .startsWith("SALES_DEAL_NOT_FOUND"),
        )
        assertEquals(500, document.at("/components/schemas/AdminSalesDealBulkDeleteRequest/properties/salesDealIds/maxItems").asInt())
        assertEquals(
            setOf("id", "name", "excludeFromUnpaid"),
            document.at("/components/schemas/AdminSalesDealStageResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-deals~1options/put/responses/400/description").asText()
                .contains("SALES_DEAL_STAGE_IN_USE"),
        )
        assertEquals(2000, document.at("/components/schemas/AdminSalesDealImportRequest/properties/rows/maxItems").asInt())
        assertEquals(
            setOf("createdCount", "skippedCount", "skippedLegacyIds"),
            document.at("/components/schemas/AdminSalesDealImportResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(
            "#/components/schemas/AdminSalesBoardTableRequest",
            document.at("/paths/~1api~1v1~1admin~1sales-deals~1table/put/requestBody/content/application~1json/schema/\$ref").asText(),
        )
    }

    @Test
    fun `타임라인 메모와 보드 카드·캘린더 메모는 붙은 딜과 딜 이름을 명세한다`() {
        val document = openApiDocument()

        listOf(
            "AdminSalesTimelineNoteResponse",
            "AdminSalesBoardNoteResponse",
            "AdminSalesBoardScheduledNoteResponse",
            "AdminSalesBoardCalendarNoteResponse",
        ).forEach { schema ->
            val properties = document.at("/components/schemas/$schema/properties")
            assertTrue(properties.has("salesDealId") && properties.has("salesDealName"), schema)
        }
        assertTrue(document.at("/components/schemas/AdminSalesTimelineNoteRequest/properties/salesDealId").isObject)
        assertTrue(
            document.at("/components/schemas/AdminSalesTimelineNoteResponse/properties/type/enum").map { it.asText() }.contains("DEAL_CHANGE"),
        )
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1timeline-notes~1{noteId}/delete/responses/400/description")
                .asText().startsWith("BAD_REQUEST"),
        )
    }

    @Test
    fun `세일즈 옵션 API는 작업 이름과 쓰는 수가 담긴 항목과 옵션 오류를 명세한다`() {
        val document = openApiDocument()

        mapOf(
            "/paths/~1api~1v1~1admin~1sales-options/get" to "listSalesOptions",
            "/paths/~1api~1v1~1admin~1sales-options/post" to "createSalesOption",
            "/paths/~1api~1v1~1admin~1sales-options~1{salesOptionId}/patch" to "updateSalesOption",
            "/paths/~1api~1v1~1admin~1sales-options~1order/put" to "replaceSalesOptionOrder",
            "/paths/~1api~1v1~1admin~1sales-options~1{salesOptionId}/delete" to "deleteSalesOption",
        ).forEach { (pointer, operationId) ->
            assertEquals(operationId, document.at("$pointer/operationId").asText(), pointer)
        }
        val item = document.at("/components/schemas/AdminSalesOptionResponse/properties")
        assertEquals(
            setOf("id", "kind", "name", "sortOrder", "fixedFirst", "usageCount"),
            item.fieldNames().asSequence().toSet(),
        )
        assertTrue(document.at("/paths/~1api~1v1~1admin~1sales-options/post/responses/201/content/application~1json/schema").isObject)
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-options/post/responses/409/description").asText()
                .startsWith("SALES_OPTION_NAME_DUPLICATED"),
        )
        assertTrue(
            document.at("/paths/~1api~1v1~1admin~1sales-options~1order/put/responses/400/description").asText()
                .contains("SALES_OPTION_ORDER_MISMATCH"),
        )
        val delete = document.at("/paths/~1api~1v1~1admin~1sales-options~1{salesOptionId}/delete/responses")
        assertTrue(delete.at("/409/description").asText().startsWith("SALES_OPTION_IN_USE"))
        assertTrue(delete.at("/400/description").asText().startsWith("SALES_OPTION_FIXED_FIRST"))
        assertTrue(delete.at("/404/description").asText().startsWith("SALES_OPTION_NOT_FOUND"))
    }

    @Test
    fun `리드·고객사와 메모와 보드는 단계·첫 연락 수단·카테고리·메모 채널·추가 연락수단을 옵션 id로 받고 id·이름으로 준다`() {
        val document = openApiDocument()
        val schemas = document.at("/components/schemas")
        fun properties(schema: String) = schemas.at("/$schema/properties").fieldNames().asSequence().toSet()

        // 요청은 옵션 id를 받는다. 연락처·연락 수단 칸은 2026-12-07(LC-3706)에 추가 연락수단 목록으로 바꿨다
        val leadRequestFields = setOf("sourceOptionId", "categoryOptionId", "email", "phone", "additionalContacts")
        assertTrue(properties("CreateAdminSalesLeadRequest").containsAll(leadRequestFields + setOf("kind", "stageOptionId")))
        assertTrue(properties("ReplaceAdminSalesLeadRequest").containsAll(leadRequestFields))
        assertTrue(properties("ReplaceAdminSalesLeadRequest").none { it in setOf("kind", "stageOptionId", "source", "contactChannel") })
        listOf("CreateAdminSalesLeadRequest", "ReplaceAdminSalesLeadRequest").forEach { schema ->
            assertTrue(properties(schema).none { it in setOf("contact", "contactChannelOptionId") }, schema)
            assertTrue(schemas.at("/$schema/properties/additionalContacts/items/\$ref").asText().endsWith("/AdminSalesLeadContactRequest"), schema)
            assertEquals(20, schemas.at("/$schema/properties/additionalContacts/maxItems").asInt(), schema)
        }
        assertEquals(setOf("channelOptionId", "value"), properties("AdminSalesLeadContactRequest"))
        assertEquals(255, schemas.at("/AdminSalesLeadContactRequest/properties/value/maxLength").asInt())
        assertEquals(setOf("stageOptionId", "content"), properties("AdminSalesLeadStageRequest"))
        assertEquals(setOf("kind"), properties("AdminSalesLeadKindRequest"))
        assertEquals(setOf("stageOptionId", "content"), properties("AdminSalesBoardStageRequest"))
        assertTrue("channelOptionIds" in properties("AdminSalesTimelineNoteRequest"))

        // 응답은 옵션을 id·이름으로 준다
        assertEquals(setOf("id", "name"), properties("AdminSalesOptionRefResponse"))
        val summary = schemas.at("/AdminSalesLeadSummaryResponse/properties")
        listOf("stage", "source", "category").forEach { field ->
            assertTrue(summary.at("/$field/\$ref").asText().endsWith("/AdminSalesOptionRefResponse"), field)
        }
        assertTrue(schemas.at("/AdminSalesBoardCardResponse/properties/category/\$ref").asText().endsWith("/AdminSalesOptionRefResponse"))
        listOf("AdminSalesLeadSummaryResponse", "AdminSalesLeadDetailResponse").forEach { schema ->
            assertTrue(properties(schema).none { it in setOf("contact", "contactChannel") }, schema)
            assertTrue(schemas.at("/$schema/properties/additionalContacts/items/\$ref").asText().endsWith("/AdminSalesLeadContactResponse"), schema)
        }
        assertEquals(setOf("channel", "value"), properties("AdminSalesLeadContactResponse"))
        assertTrue(schemas.at("/AdminSalesLeadContactResponse/properties/channel/\$ref").asText().endsWith("/AdminSalesOptionRefResponse"))
        assertEquals("array", schemas.at("/AdminSalesTimelineNoteResponse/properties/channels/type").asText())
        assertTrue(properties("AdminSalesBoardCardResponse").containsAll(setOf("kind", "id", "stage", "source")))
        assertTrue(properties("AdminSalesBoardCardResponse").none { it in setOf("targetType", "leadStage") })
        val boardParameters = document.at("/paths/~1api~1v1~1admin~1sales-board~1cards/get/parameters").map { it.at("/name").asText() }
        assertTrue(boardParameters.containsAll(listOf("kind", "stageOptionId", "sourceOptionId", "categoryOptionId")))
        val leadParameters = document.at("/paths/~1api~1v1~1admin~1sales-leads/get/parameters").map { it.at("/name").asText() }
        assertTrue("categoryOptionId" in leadParameters)
        assertEquals("changeSalesLeadKind", document.at("/paths/~1api~1v1~1admin~1sales-leads~1{salesLeadId}~1kind/patch/operationId").asText())
        assertEquals("getSalesLeadFilterCounts", document.at("/paths/~1api~1v1~1admin~1sales-leads~1filter-counts/get/operationId").asText())
    }

    @Test
    fun `리드 계약 응답은 경로·계약 이름·게시 기간·상품 수를 보드 카드 계약과 같은 이름으로 싣는다`() {
        val schemas = openApiDocument().at("/components/schemas")
        fun properties(schema: String) = schemas.at("/$schema/properties").fieldNames().asSequence().toSet()
        val shared = setOf("source", "contractName", "startDate", "endDate", "productCount")

        assertEquals(
            setOf("contractId", "recruitmentTitle", "status", "budgetAmount", "paymentAmount", "registeredAt") + shared,
            properties("AdminSalesLeadContractResponse"),
        )
        assertTrue(properties("AdminSalesBoardContractResponse").containsAll(shared))
        assertTrue("contractName" in properties("AdminSalesBoardAdvertisementPeriodResponse"))
        assertEquals(
            listOf("APPLICATION_FORM", "COMPANY_POSTING", "ADMIN"),
            schemas.at("/AdminSalesLeadContractResponse/properties/source/enum").map { it.asText() },
        )
        assertEquals("date", schemas.at("/AdminSalesLeadContractResponse/properties/startDate/format").asText())
        assertEquals("date", schemas.at("/AdminSalesLeadContractResponse/properties/endDate/format").asText())
        assertEquals("integer", schemas.at("/AdminSalesLeadContractResponse/properties/productCount/type").asText())
        assertTrue("productCount" in schemas.at("/AdminSalesLeadContractResponse/required").map { it.asText() })
    }

    @Test
    fun `AI 서버 내부 API는 내부 API 키 인증을 요구한다`() {
        val document = openApiDocument()

        listOf(
            "/paths/~1api~1v1~1internal~1jobs/post",
            "/paths/~1api~1v1~1internal~1jobs/get",
            "/paths/~1api~1v1~1internal~1jobs~1{jobId}/put",
            "/paths/~1api~1v1~1internal~1jobs~1{jobId}/delete",
            "/paths/~1api~1v1~1internal~1bootcamps/post",
            "/paths/~1api~1v1~1internal~1bootcamps/get",
            "/paths/~1api~1v1~1internal~1bootcamps~1{bootcampId}/put",
            "/paths/~1api~1v1~1internal~1bootcamps~1{bootcampId}/delete",
        ).forEach { pointer ->
            assertTrue(
                document.at("$pointer/security/0/$ADMIN_INTERNAL_API_KEY_SCHEME").isArray,
                "내부 API 키 인증 명세가 없습니다: $pointer",
            )
        }
    }

    @Test
    fun `AI 서버 부트캠프 등록은 중복 원문을 409 BOOTCAMP_ALREADY_EXISTS로 명시한다`() {
        val document = openApiDocument()

        val conflict = document.at("/paths/~1api~1v1~1internal~1bootcamps/post/responses/409/description").asText()
        assertTrue(conflict.startsWith("BOOTCAMP_ALREADY_EXISTS"), "409 명세가 없습니다: $conflict")
        assertTrue(document.at("/paths/~1api~1v1~1internal~1bootcamps~1{bootcampId}/delete/responses/404").isObject)
    }

    @Test
    fun `AI 서버 부트캠프 요청의 모집 상태는 선택 칸이며 모집 중과 모집 마감만 받는다`() {
        val document = openApiDocument()

        val schema = document.at("/components/schemas/AiBootcampRequest")
        val statusSchema = schema.at("/properties/status")
        assertEquals(listOf("RECRUITING", "CLOSED"), statusSchema.at("/enum").map { it.asText() })
        // 값 설명 표도 받는 값만 싣는다.
        assertFalse(statusSchema.at("/description").asText().contains("`DRAFT`"), "받지 않는 값이 설명에 있습니다.")
        assertTrue(statusSchema.at("/description").asText().contains("`CLOSED`"), "값 설명 표가 없습니다.")
        assertFalse(schema.at("/required").any { it.asText() == "status" }, "모집 상태가 필수로 잡혀 있습니다.")
        listOf(
            "/paths/~1api~1v1~1internal~1bootcamps/post/description",
            "/paths/~1api~1v1~1internal~1bootcamps~1{bootcampId}/put/description",
        ).forEach { pointer ->
            assertTrue(document.at(pointer).asText().contains("status"), "모집 상태 설명이 없습니다: $pointer")
        }
    }

    @Test
    fun `고용24 조회의 apiName 목록은 지원하는 고용24 API와 같다`() {
        val document = openApiDocument()

        val apiName = document.at("/paths/~1api~1v1~1admin~1work24~1{apiName}/get/parameters")
            .first { it.at("/name").asText() == "apiName" }
        assertEquals(
            Work24Api.entries.map { it.pathName },
            apiName.at("/schema/enum").map { it.asText() },
        )
    }

    @Test
    fun `AI 서버 공고 등록과 교체는 원문을 받고 원문만 바꾸는 API가 있다`() {
        val document = openApiDocument()

        listOf("AiJobRegistrationRequest", "AiJobReplaceRequest").forEach { name ->
            assertTrue(
                document.at("/components/schemas/$name/properties/sourceHtml").isObject,
                "$name 에 sourceHtml 이 없습니다.",
            )
        }
        assertTrue(document.at("/paths/~1api~1v1~1internal~1jobs~1{jobId}~1source-html/put").isObject)
    }

    @Test
    fun `FCM 발송 API는 관리자 인증과 적재 응답 및 요청 길이를 명세한다`() {
        // given
        val document = openApiDocument()
        val create = document.at("/paths/~1api~1v1~1admin~1notification-batches/post")
        val result = document.at("/paths/~1api~1v1~1admin~1notification-batches~1{batchId}/get")
        val request = document.at("/components/schemas/CreateNotificationBatchRequest")

        // when, then
        assertEquals("createNotificationBatch", create.at("/operationId").asText())
        assertEquals("getNotificationBatch", result.at("/operationId").asText())
        assertTrue(create.at("/security/0/BearerAuth").isArray)
        assertTrue(result.at("/security/0/BearerAuth").isArray)
        assertTrue(create.at("/responses/201/content/application~1json/schema").isObject)
        assertTrue(result.at("/responses/200/content/application~1json/schema").isObject)
        val created = document.at("/components/schemas/AdminNotificationBatchCreatedResponse/properties")
        assertEquals(setOf("DIRECT", "TOPIC"), created.at("/deliveryTargetType/enum").map { it.asText() }.toSet())
        assertTrue(created.has("noTokenUserCount"))
        assertTrue(created.at("/skippedNoTokenUserCount/deprecated").asBoolean())
        assertEquals(100, request.at("/properties/title/maxLength").asInt())
        assertEquals(1000, request.at("/properties/body/maxLength").asInt())
        assertEquals("string", request.at("/properties/data/additionalProperties/type").asText())
        assertEquals("uuid", result.at("/parameters").first { it.at("/name").asText() == "batchId" }.at("/schema/format").asText())
        assertTrue(result.at("/responses/404/description").asText().contains("NOTIFICATION_BATCH_NOT_FOUND"))
        assertEquals("uuid", request.at("/properties/imageId/format").asText())
        assertTrue(document.at("/components/schemas/AdminNotificationBatchResultResponse/properties").has("imageUrl"))
        val statistics = document.at("/paths/~1api~1v1~1admin~1notification-batches~1statistics/get")
        assertEquals("getNotificationBatchStatistics", statistics.at("/operationId").asText())
        assertTrue(statistics.at("/security/0/BearerAuth").isArray)
        assertTrue(document.at("/paths/~1api~1v1~1admin~1notification-images/post").isMissingNode)
    }

    @Test
    @DisplayName("이메일 재발송은 관리자 인증·양수 회원 ID·적재 응답과 수신자 오류를 명세한다")
    fun `가입 환영 이메일 재발송 계약을 제공한다`() {
        // given
        val document = openApiDocument()

        // when
        val operation = document.at("/paths/~1api~1v1~1admin~1general-members~1{userId}~1welcome-email-resends/post")
        val userId = operation.at("/parameters").first { it["name"].asText() == "userId" }
        val response = document.at("/components/schemas/AdminWelcomeEmailResendResponse/properties")

        // then
        assertEquals("createWelcomeEmailResend", operation.at("/operationId").asText())
        assertTrue(operation.at("/security/0/BearerAuth").isArray)
        assertTrue(userId.at("/schema/minimum").asDouble() > 0)
        assertTrue(operation.at("/requestBody").isMissingNode)
        assertTrue(operation.at("/responses/201/content/application~1json/schema").isObject)
        assertTrue(operation.at("/responses/409/description").asText().contains("WELCOME_EMAIL_RECIPIENT_UNAVAILABLE"))
        assertTrue(response.has("notificationId"))
        assertTrue(response.has("recipientUserId"))
        assertTrue(response.has("scheduledAt"))
        assertFalse(response.has("recipientAddress"))
    }

    @Test
    fun `회원 상세는 목록 항목의 필드를 같은 높이에 펼치고 활동 목록과 없는 회원 오류를 명세한다`() {
        // given
        val document = openApiDocument()

        // when
        val general = document.at("/paths/~1api~1v1~1admin~1general-members~1{userId}/get")
        val company = document.at("/paths/~1api~1v1~1admin~1company-members~1{userId}/get")
        val generalDetail = document.at("/components/schemas/AdminGeneralMemberDetailResponse/properties")
        val companyDetail = document.at("/components/schemas/AdminCompanyMemberDetailResponse/properties")

        // then
        assertEquals("getGeneralMember", general.at("/operationId").asText())
        assertEquals("getCompanyMember", company.at("/operationId").asText())
        listOf(general, company).forEach { operation ->
            val userId = operation.at("/parameters").first { it["name"].asText() == "userId" }
            assertTrue(userId.at("/schema/minimum").asDouble() > 0)
            assertTrue(operation.at("/responses/404/description").asText().startsWith("USER_NOT_FOUND"))
        }
        listOf("userId", "nickname", "role", "bookmarkedJobs", "bookmarkedBootcamps", "authoredSideStudies").forEach { field ->
            assertTrue(generalDetail.has(field), field)
        }
        listOf(
            "userId", "organizationName", "businessNumber", "recommender", "marketingAgreed", "marketingAgreedAt", "jobs",
        ).forEach { field ->
            assertTrue(companyDetail.has(field), field)
        }
        assertFalse(generalDetail.has("member"))
        assertFalse(companyDetail.has("member"))
    }

    @Test
    fun `광고 문의 목록의 처리 상태 필터는 여러 값을 받는 배열이다`() {
        // given
        val document = openApiDocument()

        // when
        val status = document.at("/paths/~1api~1v1~1admin~1advertisement-inquiries/get/parameters")
            .first { it["name"].asText() == "status" }

        // then
        assertEquals("array", status.at("/schema/type").asText())
        assertEquals(
            listOf("RECEIVED", "CONTACTED", "EXECUTED", "REJECTED"),
            status.at("/schema/items/enum").map { it.asText() },
        )
        assertFalse(status.at("/required").asBoolean())
    }

    @Test
    fun `광고 상품 관리 API는 관리자 인증과 생성 수정 삭제 계약을 명시한다`() {
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-products"
        val list = document.at("$base/get")
        val create = document.at("$base/post")
        val replace = document.at("$base~1{productId}/put")
        val delete = document.at("$base~1{productId}/delete")
        val createRequest = document.at("/components/schemas/CreateAdminAdvertisementProductRequest")
        val replaceRequest = document.at("/components/schemas/ReplaceAdminAdvertisementProductRequest")
        val response = document.at("/components/schemas/AdminAdvertisementProductResponse")

        assertEquals("listAdvertisementProducts", list.at("/operationId").asText())
        assertEquals("createAdvertisementProduct", create.at("/operationId").asText())
        assertEquals("replaceAdvertisementProduct", replace.at("/operationId").asText())
        assertEquals("deleteAdvertisementProduct", delete.at("/operationId").asText())
        listOf(list, create, replace, delete).forEach { operation ->
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            assertEquals("UNAUTHORIZED", operation.at("/responses/401/description").asText())
            assertTrue(operation.at("/responses/403/description").asText().startsWith("FORBIDDEN"))
            listOf("401", "403").forEach { statusCode ->
                assertEquals(
                    "#/components/schemas/ErrorResponse",
                    operation.at("/responses/$statusCode/content/application~1json/schema/\$ref").asText(),
                )
            }
        }
        assertTrue(create.at("/responses/201/content/application~1json/schema").isObject)
        assertTrue(create.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertTrue(replace.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_PRODUCT_NOT_FOUND"))
        assertTrue(
            replace.at("/responses/400/description").asText().contains("ADVERTISEMENT_PRODUCT_POSITION_MISMATCH"),
        )
        assertTrue(delete.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_PRODUCT_NOT_FOUND"))
        listOf(createRequest, replaceRequest).forEach { request ->
            assertEquals(setOf("category", "name"), request.at("/required").map { it.asText() }.toSet())
            assertEquals(100, request.at("/properties/name/maxLength").asInt())
            assertEquals(0, request.at("/properties/price/minimum").asInt())
            assertTrue(request.at("/properties/position").isObject)
            assertTrue(request.at("/properties/price").isObject)
            assertTrue(request.at("/properties/position/nullable").asBoolean())
            assertTrue(request.at("/properties/price/nullable").asBoolean())
        }
        listOf("id", "category", "position", "name", "price", "registeredAt", "updatedAt").forEach { field ->
            assertTrue(response.at("/properties/$field").isObject, field)
        }
        assertTrue(response.at("/properties/position/nullable").asBoolean())
        assertTrue(response.at("/properties/price/nullable").asBoolean())
    }

    @Test
    fun `광고 계약 목록과 상세는 관리자 인증 필터 페이지와 연결 상품 계약을 명시한다`() {
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-contracts"
        val list = document.at("$base/get")
        val detail = document.at("$base~1{contractId}/get")
        val summary = document.at("/components/schemas/AdminAdvertisementContractSummaryResponse")
        val detailSchema = document.at("/components/schemas/AdminAdvertisementContractDetailResponse")
        val product = document.at("/components/schemas/AdminAdvertisementContractProductResponse")

        assertEquals("listAdvertisementContracts", list.at("/operationId").asText())
        assertEquals("getAdvertisementContract", detail.at("/operationId").asText())
        listOf(list, detail).forEach { operation ->
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            assertTrue(operation.at("/responses/401/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
            assertTrue(operation.at("/responses/403/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
        }
        val page = list.at("/parameters").first { it.at("/name").asText() == "page" }.at("/schema")
        val size = list.at("/parameters").first { it.at("/name").asText() == "size" }.at("/schema")
        assertEquals("1", page.at("/default").asText())
        assertEquals(1, page.at("/minimum").asInt())
        assertEquals("20", size.at("/default").asText())
        assertEquals(1, size.at("/minimum").asInt())
        assertEquals(100, size.at("/maximum").asInt())
        val statuses = list.at("/parameters").first { it.at("/name").asText() == "status" }
        assertEquals("array", statuses.at("/schema/type").asText())
        assertEquals(
            setOf("REQUESTED", "NEGOTIATING", "APPROVED", "IN_PROGRESS", "COMPLETED", "REJECTED"),
            statuses.at("/schema/items/enum").map { it.asText() }.toSet(),
        )
        assertTrue(list.at("/description").asText().contains("AND"))
        listOf("createdFrom", "createdTo").forEach { name ->
            assertEquals("date", list.at("/parameters").first { it.at("/name").asText() == name }.at("/schema/format").asText(), name)
        }
        assertEquals(100, list.at("/parameters").first { it.at("/name").asText() == "companyName" }.at("/schema/maxLength").asInt())
        assertTrue(detail.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertEquals(
            "#/components/schemas/ErrorResponse",
            detail.at("/responses/400/content/application~1json/schema/\$ref").asText(),
        )
        assertTrue(detail.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        listOf("source", "status", "promotionTarget", "targetId", "companyName", "contractName", "recruitmentTitle", "recruitmentDeadline", "budgetAmount", "categories", "paymentAmount", "paid", "paidDate", "registeredAt", "updatedAt").forEach { field ->
            assertTrue(summary.at("/properties/$field").isObject, field)
        }
        listOf(summary, detailSchema).forEach { schema ->
            assertEquals("string", schema.at("/properties/contractName/type").asText())
            assertTrue(schema.at("/required").any { it.asText() == "contractName" })
            assertTrue(schema.at("/properties/recruitmentTitle/nullable").asBoolean())
            assertEquals("boolean", schema.at("/properties/paid/type").asText())
            assertEquals("date", schema.at("/properties/paidDate/format").asText())
            assertTrue(schema.at("/properties/paidDate/nullable").asBoolean())
        }
        listOf("userId", "recruitmentUrl", "purpose", "budgetAmount", "scheduleRequest", "managerName", "email", "businessNumberType", "businessNumber", "invoiceMethod", "creativeMethod", "products").forEach { field ->
            assertTrue(detailSchema.at("/properties/$field").isObject, field)
        }
        listOf("businessNumberType", "businessNumber", "formAnswers").forEach { field ->
            assertTrue(detailSchema.at("/properties/$field/nullable").asBoolean(), field)
            assertFalse(summary.at("/properties/$field").isObject, field)
        }
        assertTrue(detailSchema.at("/properties/products/items").isObject, detailSchema.at("/properties/products").toPrettyString())
        assertEquals(
            setOf("key", "label", "value"),
            document.at("/components/schemas/AdminAdvertisementContractFormAnswerResponse/properties").fieldNames().asSequence().toSet(),
        )
        listOf("contractProductId", "productId", "productName", "category", "productDeleted", "addedAt").forEach { field ->
            assertTrue(product.at("/properties/$field").isObject, field)
        }
    }

    @Test
    fun `광고 계약 만들기는 회사명·계약 이름 필수 본문과 선택 공고명·결제·상품·딜을 받아 201로 계약 ID를 주고 딜 오류를 명시하며, 목록은 경로를 여러 개 받는다`() {
        val document = openApiDocument()
        val create = document.at("/paths/~1api~1v1~1admin~1advertisement-contracts/post")
        val request = document.at("/components/schemas/CreateAdminAdvertisementContractRequest")

        assertEquals("createAdvertisementContract", create.at("/operationId").asText())
        assertTrue(create.at("/responses/201/content/application~1json/schema/\$ref").asText().endsWith("CreateAdminAdvertisementContractResponse"))
        assertEquals(setOf("companyName", "contractName"), request.at("/required").map { it.asText() }.toSet())
        assertEquals(255, request.at("/properties/contractName/maxLength").asInt())
        assertTrue(request.at("/properties/recruitmentTitle/nullable").asBoolean())
        assertEquals("boolean", request.at("/properties/paid/type").asText())
        assertEquals("date", request.at("/properties/paidDate/format").asText())
        assertEquals(
            setOf(
                "companyName", "contractName", "recruitmentTitle", "promotionTarget", "recruitmentUrl", "managerName", "email", "phoneNumber",
                "paymentAmount", "paid", "paidDate", "products", "salesDealId",
            ),
            request.at("/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(20, request.at("/properties/products/maxItems").asInt())
        assertTrue(request.at("/properties/products/items/\$ref").asText().endsWith("AddAdminAdvertisementContractProductRequest"))
        assertEquals(0, request.at("/properties/paymentAmount/minimum").asInt())
        assertTrue(create.at("/responses/400/description").asText().contains("ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID"))
        listOf("SALES_DEAL_NOT_FOUND", "SALES_LEAD_NOT_FOUND", "ADVERTISEMENT_PRODUCT_NOT_FOUND").forEach { code ->
            assertTrue(create.at("/responses/404/description").asText().contains(code), code)
        }
        assertTrue(create.at("/responses/409/description").asText().startsWith("SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED"))
        assertTrue(create.at("/parameters").none { it.at("/name").asText() == "adminUserId" })

        val source = document.at("/paths/~1api~1v1~1admin~1advertisement-contracts/get/parameters").first { it.at("/name").asText() == "source" }
        assertEquals("array", source.at("/schema/type").asText())
        assertEquals(setOf("APPLICATION_FORM", "COMPANY_POSTING", "ADMIN"), source.at("/schema/items/enum").map { it.asText() }.toSet())
    }

    @Test
    fun `광고 계약 운영 OpenAPI는 상태 결제 상품 연결·제거의 인증과 오류 응답을 명시한다`() {
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-contracts~1{contractId}"
        val status = document.at("$base~1status/patch")
        val payment = document.at("$base~1payment-amount/patch")
        val addProduct = document.at("$base~1products/post")
        val removeProduct = document.at("$base~1products~1{contractProductId}/delete")
        val changeProductEndDate = document.at("$base~1products~1{contractProductId}/patch")

        assertEquals("updateAdvertisementContractStatus", status.at("/operationId").asText())
        assertEquals("updateAdvertisementContractPaymentAmount", payment.at("/operationId").asText())
        assertEquals("createAdvertisementContractProduct", addProduct.at("/operationId").asText())
        assertEquals("deleteAdvertisementContractProduct", removeProduct.at("/operationId").asText())
        assertEquals("updateAdvertisementContractProduct", changeProductEndDate.at("/operationId").asText())
        listOf(status, payment, addProduct, removeProduct, changeProductEndDate).forEach { operation ->
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            assertTrue(operation.at("/responses/400/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
            assertTrue(operation.at("/responses/401/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
            assertTrue(operation.at("/responses/403/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
        }
        assertTrue(status.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertTrue(status.at("/responses/409/description").asText().startsWith("ADVERTISEMENT_CONTRACT_FOLLOWS_REVIEW"))
        assertTrue(payment.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertTrue(addProduct.at("/responses/201").isObject)
        assertTrue(addProduct.at("/responses/404/description").asText().contains("ADVERTISEMENT_PRODUCT_NOT_FOUND"))
        assertTrue(removeProduct.at("/responses/404/description").asText().contains("ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND"))
        assertTrue(changeProductEndDate.at("/responses/200").isObject)
        assertTrue(changeProductEndDate.at("/responses/400/description").asText().contains("ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID"))
        assertTrue(changeProductEndDate.at("/responses/404/description").asText().contains("ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND"))
        assertTrue(
            document.at("/components/schemas/ChangeAdminAdvertisementContractProductEndDateRequest/required").any { it.asText() == "endDate" },
        )
        assertEquals(
            listOf("contractId"),
            status.at("/parameters").map { it.at("/name").asText() },
        )
        assertEquals(
            listOf("contractId", "contractProductId"),
            removeProduct.at("/parameters").map { it.at("/name").asText() },
        )

        val paymentRequest = document.at("/components/schemas/ChangeAdminAdvertisementContractPaymentAmountRequest")
        val statusRequest = document.at("/components/schemas/ChangeAdminAdvertisementContractStatusRequest")
        val addProductRequest = document.at("/components/schemas/AddAdminAdvertisementContractProductRequest")
        assertEquals("integer", paymentRequest.at("/properties/paymentAmount/type").asText())
        assertEquals(0, paymentRequest.at("/properties/paymentAmount/minimum").asInt())
        assertTrue(paymentRequest.at("/properties/paymentAmount/nullable").asBoolean())
        assertEquals(setOf("paymentAmount", "paid", "paidDate"), paymentRequest.at("/required").map { it.asText() }.toSet())
        assertEquals("boolean", paymentRequest.at("/properties/paid/type").asText())
        assertEquals("date", paymentRequest.at("/properties/paidDate/format").asText())
        assertTrue(paymentRequest.at("/properties/paidDate/nullable").asBoolean())
        assertEquals("string", statusRequest.at("/properties/status/type").asText())
        assertEquals(
            setOf("REQUESTED", "NEGOTIATING", "APPROVED", "IN_PROGRESS", "COMPLETED", "REJECTED"),
            statusRequest.at("/properties/status/enum").map { it.asText() }.toSet(),
        )
        assertEquals("integer", addProductRequest.at("/properties/productId/type").asText())
        assertEquals("int64", addProductRequest.at("/properties/productId/format").asText())
        listOf("startDate", "endDate").forEach { field ->
            assertEquals("string", addProductRequest.at("/properties/$field/type").asText())
            assertEquals("date", addProductRequest.at("/properties/$field/format").asText())
            assertTrue(addProductRequest.at("/required").any { it.asText() == field })
            assertEquals("date", document.at("/components/schemas/AdminAdvertisementContractProductResponse/properties/$field/format").asText())
        }
        assertTrue(addProduct.at("/responses/201/content/application~1json/schema/\$ref").asText().endsWith("CreateAdminAdvertisementContractProductResponse"))
    }

    @Test
    fun `관리자 노출 목록과 등록 OpenAPI는 필터 요청 검증 인증 응답 오류를 명시한다`() {
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-exposures"
        val list = document.at("$base/get")
        val create = document.at("$base/post")
        val request = document.at("/components/schemas/CreateAdminAdvertisementExposureRequest")
        val response = document.at("/components/schemas/AdminAdvertisementExposureResponse")
        val createResponse = document.at("/components/schemas/CreateAdminAdvertisementExposureResponse")

        assertEquals("listAdvertisementExposures", list.at("/operationId").asText())
        assertEquals("createAdvertisementExposure", create.at("/operationId").asText())
        listOf(list, create).forEach { operation ->
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            listOf("401", "403").forEach { statusCode ->
                assertTrue(operation.at("/responses/$statusCode/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
            }
        }
        listOf(list, create).forEach { operation ->
            assertTrue(operation.at("/responses/400/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
        }
        assertEquals(listOf("productId", "contractId", "page", "size"), list.at("/parameters").map { it.at("/name").asText() })
        val productId = list.at("/parameters").first { it.at("/name").asText() == "productId" }
        val contractId = list.at("/parameters").first { it.at("/name").asText() == "contractId" }
        assertTrue(productId.at("/required").asBoolean())
        assertEquals("integer", productId.at("/schema/type").asText())
        assertEquals("int64", productId.at("/schema/format").asText())
        assertFalse(contractId.at("/required").asBoolean())
        assertEquals("integer", contractId.at("/schema/type").asText())
        assertEquals("int64", contractId.at("/schema/format").asText())
        assertTrue(list.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertTrue(create.at("/responses/201").isObject)
        assertTrue(create.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_PERIOD_INVALID"))
        assertTrue(create.at("/responses/404/description").asText().contains("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertTrue(
            create.at("/responses/201/content/application~1json/schema/\$ref").asText()
                .endsWith("CreateAdminAdvertisementExposureResponse"),
        )
        assertEquals("integer", createResponse.at("/properties/id/type").asText())
        assertEquals("int64", createResponse.at("/properties/id/format").asText())
        assertTrue(createResponse.at("/required").any { it.asText() == "id" })

        assertEquals(setOf("productId", "adLabel", "exposed"), request.at("/required").map { it.asText() }.toSet())
        assertEquals("integer", request.at("/properties/productId/type").asText())
        assertEquals("int64", request.at("/properties/contractId/format").asText())
        assertTrue(request.at("/properties/contractId/nullable").asBoolean())
        assertEquals(100, request.at("/properties/name/maxLength").asInt())
        assertEquals(2048, request.at("/properties/imageUrl/maxLength").asInt())
        assertEquals(2048, request.at("/properties/mobileImageUrl/maxLength").asInt())
        assertTrue(request.at("/properties/mobileImageUrl/nullable").asBoolean())
        assertFalse(request.at("/required").any { it.asText() == "mobileImageUrl" })
        assertEquals(2048, request.at("/properties/linkUrl/maxLength").asInt())
        assertEquals(setOf("JOB", "BOOTCAMP"), request.at("/properties/targetType/enum").map { it.asText() }.toSet())
        assertEquals("boolean", request.at("/properties/adLabel/type").asText())
        assertEquals("boolean", request.at("/properties/exposed/type").asText())
        assertTrue(request.at("/properties/jobField/nullable").asBoolean())
        assertTrue(request.at("/properties/jobField/enum").any { it.asText() == "IT_DEVELOPMENT" })
        assertFalse(request.at("/required").any { it.asText() == "jobField" })
        assertTrue(create.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_JOB_FIELD_INVALID"))
        assertEquals(30, request.at("/properties/recommendationTitle/maxLength").asInt())
        assertEquals(200, request.at("/properties/recommendationDescription/maxLength").asInt())
        listOf("recommendationTitle", "recommendationDescription").forEach { field ->
            assertTrue(request.at("/properties/$field/nullable").asBoolean(), field)
            assertFalse(request.at("/required").any { it.asText() == field }, field)
        }
        assertTrue(create.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_RECOMMENDATION_INVALID"))
        listOf(
            "id", "productId", "contractId", "name", "imageUrl", "mobileImageUrl", "linkUrl", "targetType", "targetId", "adLabel",
            "startAt", "endAt", "exposed", "advertiserCompanyName", "displayOrder", "registeredAt", "updatedAt",
        ).forEach { field -> assertTrue(response.at("/properties/$field").isObject, field) }
        listOf(
            "contractId", "advertiserCompanyName", "name", "imageUrl", "mobileImageUrl", "linkUrl", "targetType", "targetId",
            "startAt", "endAt", "targetTitle", "targetCompanyName", "targetPublished", "jobField",
            "recommendationTitle", "recommendationDescription",
        ).forEach { field -> assertTrue(response.at("/properties/$field/nullable").asBoolean(), field) }
        assertEquals("boolean", response.at("/properties/targetPublished/type").asText())
        assertTrue(create.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_TARGET_TYPE_MISMATCH"))
        assertTrue(create.at("/responses/404/description").asText().contains("JOB_NOT_FOUND"))
        assertTrue(create.at("/responses/409/description").asText().startsWith("ADVERTISEMENT_EXPOSURE_TARGET_DUPLICATED"))
        assertTrue(create.at("/responses/409/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
    }

    @Test
    fun `관리자 노출 수정 상태 이동 삭제 OpenAPI는 경로 인증 요청 오류와 성공 계약을 명시한다`() {
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-exposures"
        val replace = document.at("$base~1{exposureId}/put")
        val exposed = document.at("$base~1{exposureId}~1exposed/patch")
        val move = document.at("$base~1{exposureId}~1move/post")
        val delete = document.at("$base~1{exposureId}/delete")
        val replaceRequest = document.at("/components/schemas/UpdateAdminAdvertisementExposureRequest")
        val exposedRequest = document.at("/components/schemas/ChangeAdminAdvertisementExposureExposedRequest")
        val moveRequest = document.at("/components/schemas/MoveAdminAdvertisementExposureRequest")

        assertEquals("replaceAdvertisementExposure", replace.at("/operationId").asText())
        assertEquals("updateAdvertisementExposureExposed", exposed.at("/operationId").asText())
        assertEquals("moveAdvertisementExposure", move.at("/operationId").asText())
        assertEquals("deleteAdvertisementExposure", delete.at("/operationId").asText())
        listOf(replace, exposed, move, delete).forEach { operation ->
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            assertTrue(operation.at("/responses/200").isObject)
            assertTrue(
                operation.at("/responses/400/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"),
            )
            val successSchema = operation.at("/responses/200/content/application~1json/schema")
            val successSchemaRef = successSchema.at("/\$ref").asText()
            assertTrue(successSchemaRef.startsWith("#/components/schemas/"), "성공 응답 래퍼 참조가 없습니다: $successSchemaRef")
            val successResponse = document.at("/components/schemas/${successSchemaRef.substringAfterLast("/")}")
            assertEquals(setOf("status", "message", "data"), successResponse.at("/properties").fieldNames().asSequence().toSet())
            assertEquals("integer", successResponse.at("/properties/status/type").asText())
            assertEquals("string", successResponse.at("/properties/message/type").asText())
            assertTrue(successResponse.at("/properties/data").isObject)
            assertFalse(successResponse.at("/required").any { it.asText() == "data" }, "성공 응답의 nullable payload는 OpenAPI에서 필수로 고정하지 않습니다.")
            listOf("401", "403").forEach { statusCode ->
                assertTrue(operation.at("/responses/$statusCode/content/application~1json/schema/\$ref").asText().endsWith("ErrorResponse"))
            }
            val exposureId = operation.at("/parameters").first { it.at("/name").asText() == "exposureId" }
            assertEquals("integer", exposureId.at("/schema/type").asText())
            assertEquals("int64", exposureId.at("/schema/format").asText())
        }
        assertTrue(replace.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertTrue(replace.at("/responses/404/description").asText().contains("ADVERTISEMENT_EXPOSURE_NOT_FOUND"))
        assertTrue(replace.at("/responses/404/description").asText().contains("ADVERTISEMENT_PRODUCT_NOT_FOUND"))
        assertTrue(replace.at("/responses/404/description").asText().contains("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertTrue(exposed.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_EXPOSURE_NOT_FOUND"))
        assertTrue(move.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_EXPOSURE_NOT_FOUND"))
        assertTrue(delete.at("/responses/400/description").asText().startsWith("BAD_REQUEST"))
        assertTrue(delete.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_EXPOSURE_NOT_FOUND"))
        listOf(replace, exposed, move, delete).forEach { operation ->
            assertTrue(operation.at("/responses/200/content/application~1json/schema").isObject)
        }

        assertEquals(setOf("adLabel"), replaceRequest.at("/required").map { it.asText() }.toSet())
        assertFalse(replaceRequest.has("productId"))
        assertFalse(replaceRequest.has("displayOrder"))
        assertFalse(replaceRequest.has("exposed"))
        assertEquals(100, replaceRequest.at("/properties/name/maxLength").asInt())
        assertEquals(2048, replaceRequest.at("/properties/imageUrl/maxLength").asInt())
        assertEquals(2048, replaceRequest.at("/properties/mobileImageUrl/maxLength").asInt())
        assertTrue(replaceRequest.at("/properties/mobileImageUrl/nullable").asBoolean())
        assertEquals(2048, replaceRequest.at("/properties/linkUrl/maxLength").asInt())
        assertTrue(replaceRequest.at("/properties/contractId/nullable").asBoolean())
        assertEquals(setOf("JOB", "BOOTCAMP"), replaceRequest.at("/properties/targetType/enum").map { it.asText() }.toSet())
        assertEquals("boolean", replaceRequest.at("/properties/adLabel/type").asText())
        assertTrue(replaceRequest.at("/properties/jobField/nullable").asBoolean())
        assertTrue(replace.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_JOB_FIELD_INVALID"))
        assertEquals(30, replaceRequest.at("/properties/recommendationTitle/maxLength").asInt())
        assertEquals(200, replaceRequest.at("/properties/recommendationDescription/maxLength").asInt())
        assertTrue(replaceRequest.at("/properties/recommendationTitle/nullable").asBoolean())
        assertTrue(replaceRequest.at("/properties/recommendationDescription/nullable").asBoolean())
        assertTrue(replace.at("/responses/400/description").asText().contains("ADVERTISEMENT_EXPOSURE_RECOMMENDATION_INVALID"))
        assertEquals(setOf("exposed"), exposedRequest.at("/required").map { it.asText() }.toSet())
        assertEquals("boolean", exposedRequest.at("/properties/exposed/type").asText())
        assertEquals(setOf("direction"), moveRequest.at("/required").map { it.asText() }.toSet())
        assertEquals(setOf("UP", "DOWN"), moveRequest.at("/properties/direction/enum").map { it.asText() }.toSet())
        assertTrue(delete.at("/requestBody").isMissingNode)
    }

    @Test
    fun `비즈니스 회원 목록은 가입 때 받은 기업·담당자 정보를 응답에 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val properties = document.at("/components/schemas/AdminCompanyMemberResponse/properties")

        // then
        listOf(
            "managerPhone", "businessNumberType", "businessNumber", "companyType", "employeeCountRange", "industry",
            "address", "homepageUrl", "managerTitle", "managerDuty", "recommender",
        ).forEach { field -> assertTrue(properties.has(field), field) }
    }

    @Test
    fun `광고 상품 리포트와 CSV와 계약 합계는 관리자 인증과 404·409 오류를 명시한다`() {
        // given
        val document = openApiDocument()
        val base = "/paths/~1api~1v1~1admin~1advertisement-contracts~1{contractId}"

        // when
        val report = document.at("$base~1products~1{contractProductId}~1report/get")
        val csv = document.at("$base~1products~1{contractProductId}~1report.csv/get")
        val summary = document.at("$base~1report-summary/get")
        val targets = document.at("$base~1targets/post")
        val removeTarget = document.at("$base~1targets~1{targetType}~1{targetId}/delete")
        val insights = document.at("$base~1products~1{contractProductId}~1report-insights/put")

        // then
        assertEquals("replaceAdvertisementReportInsights", insights.at("/operationId").asText())
        assertTrue(insights.at("/security/0/BearerAuth").isArray)
        assertTrue(insights.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertEquals(
            setOf("insights", "published"),
            document.at("/components/schemas/ReplaceAdminAdvertisementReportInsightsRequest/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(6, document.at("/components/schemas/ReplaceAdminAdvertisementReportInsightsRequest/properties/insights/maxItems").asInt())
        assertEquals(60, document.at("/components/schemas/AdminAdvertisementReportInsightRequest/properties/title/maxLength").asInt())
        assertEquals(500, document.at("/components/schemas/AdminAdvertisementReportInsightRequest/properties/body/maxLength").asInt())
        val settings = document.at("$base~1products~1{contractProductId}~1report-settings/put")
        assertEquals("changeAdvertisementReportSettings", settings.at("/operationId").asText())
        assertTrue(settings.at("/security/0/BearerAuth").isArray)
        assertTrue(settings.at("/responses/404/description").asText().startsWith("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        assertEquals(
            setOf("businessReportVisible", "csvDownloadVisible", "pdfDownloadVisible", "reportStartDate", "reportEndDate"),
            document.at("/components/schemas/ChangeAdminAdvertisementReportSettingsRequest/properties").fieldNames().asSequence().toSet(),
        )
        assertEquals(
            setOf("businessReportVisible", "csvDownloadVisible", "pdfDownloadVisible", "reportStartDate", "reportEndDate"),
            document.at("/components/schemas/AdminAdvertisementReportSettingsResponse/properties").fieldNames().asSequence().toSet(),
        )
        assertTrue(document.at("/components/schemas/AdminAdvertisementReportResponse/properties/settings").isObject)
        listOf("impressions", "reach", "avgFrequency").forEach {
            assertTrue(document.at("/components/schemas/AdminAdvertisementReportTargetTotalResponse/properties/$it/nullable").asBoolean(), it)
        }
        listOf("publicationStartAt", "publicationEndAt").forEach {
            assertTrue(document.at("/components/schemas/AdminAdvertisementReportTargetResponse/properties/$it/nullable").asBoolean(), it)
        }
        assertEquals("getAdvertisementContractProductReport", report.at("/operationId").asText())
        assertEquals("downloadAdvertisementContractProductReportCsv", csv.at("/operationId").asText())
        assertEquals("getAdvertisementContractReportSummary", summary.at("/operationId").asText())
        assertEquals("createAdvertisementContractTarget", targets.at("/operationId").asText())
        assertEquals("deleteAdvertisementContractTarget", removeTarget.at("/operationId").asText())
        listOf(report, csv, summary, targets, removeTarget).forEach { assertTrue(it.at("/security/0/BearerAuth").isArray) }
        assertTrue(csv.at("/responses/200/content/text~1csv").isObject)
        assertTrue(report.at("/responses/409/description").asText().startsWith("REPORT_NOT_AVAILABLE"))
        assertTrue(targets.at("/responses/409/description").asText().startsWith("ADVERTISEMENT_CONTRACT_TARGET_DUPLICATED"))
        assertTrue(removeTarget.at("/responses/409/description").asText().startsWith("ADVERTISEMENT_CONTRACT_TARGET_FIXED"))
        assertTrue(document.at("/components/schemas/AdminAdvertisementContractDetailResponse/properties/targets").isObject)
        assertTrue(document.at("/components/schemas/AdminAdvertisementContractProductResponse/properties/reportAvailable").isObject)
    }

    private fun openApiDocument() = objectMapper.readTree(
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString,
    )

    @Test
    fun `채용공고 검수 완료는 본문 없는 PUT과 DELETE이고 목록과 상세에 검수 완료 일시를 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val mark = document.at("/paths/~1api~1v1~1admin~1jobs~1{jobId}~1inspection/put")
        val clear = document.at("/paths/~1api~1v1~1admin~1jobs~1{jobId}~1inspection/delete")

        // then
        assertEquals("replaceJobInspection", mark.at("/operationId").asText())
        assertEquals("deleteJobInspection", clear.at("/operationId").asText())
        listOf(mark, clear).forEach { operation ->
            assertTrue(operation.at("/requestBody").isMissingNode)
            assertEquals(listOf("jobId"), operation.at("/parameters").map { it["name"].asText() })
            assertTrue(operation.at("/responses/404/description").asText().startsWith("JOB_NOT_FOUND"))
        }
        assertTrue(document.at("/components/schemas/AdminJobSummaryResponse/properties/inspectedAt").isObject)
        assertTrue(document.at("/paths/~1api~1v1~1admin~1jobs~1{jobId}~1analysis/put/security/0/BearerAuth").isArray)
        assertTrue(document.at("/components/schemas/AdminJobDetailResponse/properties/inspectedAt").isObject)
    }

    @Test
    fun `채용공고 목록 항목은 원문 주소를 nullable 문자열로 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val schema = document.at("/components/schemas/AdminJobSummaryResponse")

        // then
        assertEquals("string", schema.at("/properties/sourceUrl/type").asText())
        val required = schema.at("/required").map { it.asText() }
        assertTrue(required.contains("id"))
        assertFalse(required.contains("sourceUrl"))
    }

    @Test
    fun `채용공고와 부트캠프 수정은 공고별 우선 노출 여부를 선택 칸으로 받고 목록과 상세는 늘 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val jobPatch = document.at("/paths/~1api~1v1~1admin~1jobs~1{jobId}/patch")
        val bootcampPatch = document.at("/paths/~1api~1v1~1admin~1bootcamps~1{bootcampId}/patch")

        // then
        assertEquals(
            "#/components/schemas/UpdateAdminJobRequest",
            jobPatch.at("/requestBody/content/application~1json/schema/\$ref").asText(),
        )
        assertEquals(
            "#/components/schemas/UpdateAdminBootcampRequest",
            bootcampPatch.at("/requestBody/content/application~1json/schema/\$ref").asText(),
        )
        listOf("UpdateAdminJobRequest", "UpdateAdminBootcampRequest").forEach { name ->
            val schema = document.at("/components/schemas/$name")
            assertEquals("boolean", schema.at("/properties/priorityExposed/type").asText(), name)
            assertFalse(schema.at("/required").any { it.asText() == "priorityExposed" }, name)
        }
        listOf(
            "AdminJobSummaryResponse",
            "AdminJobDetailResponse",
            "AdminBootcampSummaryResponse",
            "AdminBootcampDetailResponse",
        ).forEach { name ->
            val schema = document.at("/components/schemas/$name")
            assertEquals("boolean", schema.at("/properties/priorityExposed/type").asText(), name)
            assertTrue(schema.at("/required").any { it.asText() == "priorityExposed" }, name)
        }
    }

    @Test
    fun `부트캠프 전체 수정은 PUT으로 모든 칸과 모집 상태를 받고 노출은 받지 않으며 수정된 상세를 돌려준다`() {
        // given
        val document = openApiDocument()

        // when
        val operation = document.at("/paths/~1api~1v1~1admin~1bootcamps~1{bootcampId}/put")
        val request = document.at("/components/schemas/ReplaceAdminBootcampRequest")

        // then
        assertEquals("replaceBootcamp", operation.at("/operationId").asText())
        assertEquals(
            "#/components/schemas/ReplaceAdminBootcampRequest",
            operation.at("/requestBody/content/application~1json/schema/\$ref").asText(),
        )
        val wrapper = operation.at("/responses/200/content/application~1json/schema/\$ref").asText().substringAfterLast('/')
        assertEquals(
            "#/components/schemas/AdminBootcampDetailResponse",
            document.at("/components/schemas/$wrapper/properties/data/\$ref").asText(),
        )
        listOf("instructorInfo", "programFeatures", "completionRequirements", "partners", "curriculums", "status")
            .forEach { assertTrue(request.at("/properties/$it").isObject, it) }
        assertTrue(request.at("/required").any { it.asText() == "status" })
        assertFalse(request.at("/required").any { it.asText() == "representativeImageUrl" })
        assertTrue(request.at("/properties/visibility").isMissingNode)
    }

    @Test
    fun `비즈니스 회원 공고 대리 등록은 회원 하위 컬렉션에 201로 상세를 돌려주고 목록과 상세에 대리 등록 기록을 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val operations = mapOf(
            "jobs" to Triple("createCompanyMemberJob", "CreateProxyJobRequest", "AdminJobDetailResponse"),
            "bootcamps" to Triple("createCompanyMemberBootcamp", "CreateProxyBootcampRequest", "AdminBootcampDetailResponse"),
        )

        // then
        operations.forEach { (collection, contract) ->
            val (operationId, request, response) = contract
            val operation = document.at("/paths/~1api~1v1~1admin~1company-members~1{userId}~1$collection/post")
            val userId = operation.at("/parameters").first { it["name"].asText() == "userId" }
            assertEquals(operationId, operation.at("/operationId").asText())
            assertTrue(operation.at("/security/0/BearerAuth").isArray)
            assertTrue(userId.at("/schema/minimum").asDouble() > 0)
            assertEquals(
                "#/components/schemas/$request",
                operation.at("/requestBody/content/application~1json/schema/\$ref").asText(),
            )
            val wrapper = operation.at("/responses/201/content/application~1json/schema/\$ref").asText().substringAfterLast('/')
            assertEquals(
                "#/components/schemas/$response",
                document.at("/components/schemas/$wrapper/properties/data/\$ref").asText(),
                operationId,
            )
            assertTrue(operation.at("/responses/404/description").asText().contains("USER_NOT_FOUND"))
            assertTrue(operation.at("/responses/409/description").asText().contains("COMPANY_MEMBER_NOT_ACTIVE"))
            val requestSchema = document.at("/components/schemas/$request")
            assertEquals(listOf("HIDDEN", "VISIBLE"), requestSchema.at("/properties/visibility/enum").map { it.asText() }.sorted())
            assertFalse(requestSchema.at("/required").any { it.asText() == "visibility" }, request)
        }
        listOf(
            "AdminJobSummaryResponse",
            "AdminJobDetailResponse",
            "AdminBootcampSummaryResponse",
            "AdminBootcampDetailResponse",
        ).forEach { name ->
            val schema = document.at("/components/schemas/$name")
            assertEquals("boolean", schema.at("/properties/adminRegistered/type").asText(), name)
            assertTrue(schema.at("/required").any { it.asText() == "adminRegistered" }, name)
            assertTrue(schema.at("/properties/proxyRegisteredAt").isMissingNode, name)
        }
    }

    @Test
    fun `채용공고 분석 수정은 AI 서버 저장과 같은 분석 스키마를 받고 상세는 같은 스키마로 분석과 최신 여부를 싣는다`() {
        // given
        val document = openApiDocument()

        // when
        val operation = document.at("/paths/~1api~1v1~1admin~1jobs~1{jobId}~1analysis/put")
        val detail = document.at("/components/schemas/AdminJobDetailResponse/properties")

        // then
        assertEquals("replaceJobAnalysis", operation.at("/operationId").asText())
        assertEquals(listOf("jobId"), operation.at("/parameters").map { it["name"].asText() })
        assertEquals(
            "#/components/schemas/Analysis",
            operation.at("/requestBody/content/application~1json/schema/\$ref").asText(),
        )
        assertEquals(
            "#/components/schemas/Analysis",
            document.at("/components/schemas/AiJobAnalysisRequest/properties/analysis/\$ref").asText(),
        )
        assertEquals("#/components/schemas/Analysis", detail.at("/analysis/\$ref").asText())
        assertEquals("boolean", detail.at("/analysisCurrent/type").asText())
        assertTrue(detail.at("/analysisEditedAt").isObject)
        assertTrue(detail.at("/contentEditedAt").isObject)
        assertEquals(3, document.at("/components/schemas/Analysis/properties/tasks/maxItems").asInt())
        assertTrue(operation.at("/responses/404/description").asText().startsWith("JOB_NOT_FOUND"))
        assertTrue(
            document.at("/paths/~1api~1v1~1internal~1jobs~1{jobId}~1analysis/put/responses/409/description").asText()
                .contains("JOB_ANALYSIS_EDITED_BY_ADMIN"),
        )
    }

    @Test
    fun `관리자 OpenAPI는 독립된 정보와 인증 스키마를 제공하고 health를 제외한다`() {
        val response = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn()
            .response
        val document = objectMapper.readTree(response.contentAsString)

        assertEquals("Ogonggo Admin API", document.at("/info/title").asText())
        // 절대 URL이면 HTTP ALB 주소가 새어 나가 HTTPS Swagger UI에서 Try it out이 막힌다.
        assertEquals("/", document.at("/servers/0/url").asText())
        assertTrue(document.at("/components/securitySchemes/BearerAuth").isObject)
        assertFalse(document.at("/paths/~1health").isObject)
    }
}
