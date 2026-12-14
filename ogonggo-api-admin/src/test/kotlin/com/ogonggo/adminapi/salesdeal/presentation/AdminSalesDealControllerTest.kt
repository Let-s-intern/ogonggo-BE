package com.ogonggo.adminapi.salesdeal.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.error.InvalidRequestFieldsException
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealBulkDeleteResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealContractProductResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealContractResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCreateCommand
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCustomFieldsResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealImportResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealLeadResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealListResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealService
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealUpdateCommand
import com.ogonggo.adminapi.salesdeal.business.Sent
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadManagerResult
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardTableResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminSalesDealController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesDealControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminSalesDealService: AdminSalesDealService

    @Test
    fun `목록은 deals 로 딜과 붙은 리드 요약을 주고 금액·결제·기간은 싣지 않는다`() {
        // given
        Mockito.`when`(adminSalesDealService.getDeals()).thenReturn(AdminSalesDealListResult(listOf(deal())))

        // when & then
        mockMvc.perform(admin(get(PATH)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deals[0].id").value(5))
            .andExpect(jsonPath("$.data.deals[0].salesLeadId").value(3))
            .andExpect(jsonPath("$.data.deals[0].salesLead.companyName").value("클래스101"))
            .andExpect(jsonPath("$.data.deals[0].salesLead.stage.name").value("시작 전"))
            .andExpect(jsonPath("$.data.deals[0].salesLead.customFields.c_priority").value("o_high"))
            .andExpect(jsonPath("$.data.deals[0].stageId").value("NOT_STARTED"))
            .andExpect(jsonPath("$.data.deals[0].manager.userId").value(ADMIN_ID))
            .andExpect(jsonPath("$.data.deals[0].payment").doesNotExist())
            .andExpect(jsonPath("$.data.deals[0].periodStartDate").doesNotExist())
            .andExpect(jsonPath("$.data.deals[0].periodEndDate").doesNotExist())
            .andExpect(jsonPath("$.data.deals[0].customFields.c_type").value("o_edu"))
    }

    @Test
    fun `만들기는 이름을 다듬어 넘기고 옛 화면이 보내는 결제·기간은 무시하며 201과 다시 읽은 딜을 준다`() {
        // given
        val commands = mutableListOf<AdminSalesDealCreateCommand>()
        Mockito.`when`(adminSalesDealService.createDeal(Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesDealCreateCommand::class.java) ?: CREATE))
            .thenAnswer { invocation -> 5L.also { commands += invocation.getArgument<AdminSalesDealCreateCommand>(1) } }
        Mockito.`when`(adminSalesDealService.getDeal(5L)).thenReturn(deal())
        val body = """
            {"salesLeadId": 3, "name": " 취업 특강 ", "memo": "  ", "payment": {"amount": 500000, "paidDate": "2026-12-09"},
             "periodStartDate": "2026-12-01", "customFields": {"c_type": "o_edu"}}
        """.trimIndent()

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.id").value(5))
        assertEquals(
            CREATE.copy(customFields = mapOf("c_type" to "o_edu")),
            commands.single(),
        )
    }

    @Test
    fun `만들기는 리드와 이름이 없으면 400 BAD_REQUEST이고, 리드가 없으면 404다`() {
        // given
        Mockito.`when`(adminSalesDealService.createDeal(Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesDealCreateCommand::class.java) ?: CREATE))
            .thenThrow(EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND))

        // when & then
        listOf(
            """{"name": "취업 특강"}""" to "[salesLeadId]",
            """{"salesLeadId": 3, "name": "  "}""" to "[name]",
        ).forEach { (body, field) ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith(field)))
        }
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""{"salesLeadId": 9, "name": "특강"}""")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("SALES_LEAD_NOT_FOUND"))
    }

    @Test
    fun `고치기는 보낸 칸만 넘기고 null 은 비움으로, 보내지 않은 칸은 그대로로 넘긴다`() {
        // given
        val commands = mutableListOf<AdminSalesDealUpdateCommand>()
        Mockito.doAnswer { invocation -> commands.add(invocation.getArgument(2)) }
            .`when`(adminSalesDealService)
            .updateDeal(Mockito.eq(ADMIN_ID), Mockito.eq(5L), Mockito.any(AdminSalesDealUpdateCommand::class.java) ?: AdminSalesDealUpdateCommand())
        Mockito.`when`(adminSalesDealService.getDeal(5L)).thenReturn(deal())
        val body = """{"stageId": "DONE", "memo": null, "managerUserId": null, "payment": {"amount": 1000}, "periodEndDate": null}"""

        // when & then
        mockMvc.perform(admin(patch("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(5))
        assertEquals(
            AdminSalesDealUpdateCommand(stageId = "DONE", memo = Sent(null), managerUserId = Sent(null)),
            commands.single(),
        )
    }

    @Test
    fun `고치기에서 리드·이름·단계를 비우면 400이고, 없는 딜은 SALES_DEAL_NOT_FOUND 404다`() {
        // given
        Mockito.doThrow(EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND))
            .`when`(adminSalesDealService)
            .updateDeal(Mockito.eq(ADMIN_ID), Mockito.eq(9L), Mockito.any(AdminSalesDealUpdateCommand::class.java) ?: AdminSalesDealUpdateCommand())

        // when & then
        listOf(
            """{"salesLeadId": null}""" to "[salesLeadId] 비울 수 없습니다.",
            """{"name": " "}""" to "[name] 비울 수 없습니다.",
            """{"stageId": null}""" to "[stageId] 비울 수 없습니다.",
        ).forEach { (body, message) ->
            mockMvc.perform(admin(patch("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.message").value(message))
        }
        mockMvc.perform(admin(patch("$PATH/9").contentType(MediaType.APPLICATION_JSON).content("""{"name": "새 이름"}""")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("SALES_DEAL_NOT_FOUND"))
            .andExpect(jsonPath("$.status").value(404))
        mockMvc.perform(admin(patch("$PATH/0").contentType(MediaType.APPLICATION_JSON).content("{}")))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `광고 계약 연결은 계약 id를 넘기고 결제와 상품 기간까지 담긴 계약 요약을 실은 딜을 주며, 해제는 200과 data null 이다`() {
        // given
        val contract = AdminSalesDealContractResult(
            id = 12L,
            companyName = "클래스101",
            contractName = "12월 배너",
            recruitmentTitle = null,
            status = AdvertisementContractStatus.COMPLETED,
            paymentAmount = 500_000,
            paid = true,
            paidDate = LocalDate.of(2026, 12, 9),
            products = listOf(
                AdminSalesDealContractProductResult("채용공고 홈 상단 배너", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
                AdminSalesDealContractProductResult("뉴스레터", null, null),
            ),
        )
        Mockito.`when`(adminSalesDealService.getDeal(5L)).thenReturn(deal().copy(advertisementContract = contract))

        // when & then
        mockMvc.perform(admin(put("$PATH/5/advertisement-contract").contentType(MediaType.APPLICATION_JSON).content("""{"advertisementContractId": 12}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.advertisementContract.id").value(12))
            .andExpect(jsonPath("$.data.advertisementContract.companyName").value("클래스101"))
            .andExpect(jsonPath("$.data.advertisementContract.contractName").value("12월 배너"))
            .andExpect(jsonPath("$.data.advertisementContract.recruitmentTitle").isEmpty)
            .andExpect(jsonPath("$.data.advertisementContract.status").value("COMPLETED"))
            .andExpect(jsonPath("$.data.advertisementContract.paymentAmount").value(500_000))
            .andExpect(jsonPath("$.data.advertisementContract.paid").value(true))
            .andExpect(jsonPath("$.data.advertisementContract.paidDate").value("2026-12-09"))
            .andExpect(jsonPath("$.data.advertisementContract.products[0].productName").value("채용공고 홈 상단 배너"))
            .andExpect(jsonPath("$.data.advertisementContract.products[0].startDate").value("2026-12-01"))
            .andExpect(jsonPath("$.data.advertisementContract.products[0].endDate").value("2026-12-31"))
            .andExpect(jsonPath("$.data.advertisementContract.products[1].startDate").isEmpty)
        Mockito.verify(adminSalesDealService).linkAdvertisementContract(ADMIN_ID, 5L, 12L)
        mockMvc.perform(admin(delete("$PATH/5/advertisement-contract")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").isEmpty)
        Mockito.verify(adminSalesDealService).unlinkAdvertisementContract(ADMIN_ID, 5L)
    }

    @Test
    fun `광고 계약 연결은 계약 id가 없으면 400, 없는 딜·계약은 404, 다른 딜에 붙은 계약은 409다`() {
        // given
        Mockito.doThrow(EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND))
            .`when`(adminSalesDealService).linkAdvertisementContract(ADMIN_ID, 9L, 12L)
        Mockito.doThrow(EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_NOT_FOUND))
            .`when`(adminSalesDealService).linkAdvertisementContract(ADMIN_ID, 5L, 404L)
        Mockito.doThrow(ConflictException(SalesDealErrorCode.ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL))
            .`when`(adminSalesDealService).linkAdvertisementContract(ADMIN_ID, 5L, 13L)
        Mockito.doThrow(EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND))
            .`when`(adminSalesDealService).unlinkAdvertisementContract(ADMIN_ID, 9L)
        val url = "$PATH/5/advertisement-contract"

        // when & then
        listOf("{}", """{"advertisementContractId": 0}""").forEach { body ->
            mockMvc.perform(admin(put(url).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[advertisementContractId]")))
        }
        mockMvc.perform(admin(put("$PATH/9/advertisement-contract").contentType(MediaType.APPLICATION_JSON).content("""{"advertisementContractId": 12}""")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("SALES_DEAL_NOT_FOUND"))
        mockMvc.perform(admin(put(url).contentType(MediaType.APPLICATION_JSON).content("""{"advertisementContractId": 404}""")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("ADVERTISEMENT_CONTRACT_NOT_FOUND"))
        mockMvc.perform(admin(put(url).contentType(MediaType.APPLICATION_JSON).content("""{"advertisementContractId": 13}""")))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL"))
        mockMvc.perform(admin(delete("$PATH/9/advertisement-contract")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("SALES_DEAL_NOT_FOUND"))
    }

    @Test
    fun `지우기는 200과 data null 이고, 여러 건 지우기는 건수를 주며 식별자가 비었거나 양수가 아니면 400이다`() {
        // given
        Mockito.`when`(adminSalesDealService.deleteDeals(ADMIN_ID, listOf(5L, 6L)))
            .thenReturn(AdminSalesDealBulkDeleteResult(deletedCount = 1, skippedCount = 1))

        // when & then
        mockMvc.perform(admin(delete("$PATH/5")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").isEmpty)
        Mockito.verify(adminSalesDealService).deleteDeal(ADMIN_ID, 5L)
        mockMvc.perform(admin(post("$PATH/deletions").contentType(MediaType.APPLICATION_JSON).content("""{"salesDealIds": [5, 6]}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(1))
            .andExpect(jsonPath("$.data.skippedCount").value(1))
        mockMvc.perform(admin(post("$PATH/deletions").contentType(MediaType.APPLICATION_JSON).content("""{"salesDealIds": []}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[salesDealIds]")))
        mockMvc.perform(admin(post("$PATH/deletions").contentType(MediaType.APPLICATION_JSON).content("""{"salesDealIds": [0]}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[salesDealIds] 딜 식별자는 양수여야 합니다."))
    }

    @Test
    fun `사용자 속성 합치기는 합친 값을 주고, 맞지 않는 값은 values 칸 400이다`() {
        // given
        Mockito.`when`(adminSalesDealService.mergeCustomFields(Mockito.eq(ADMIN_ID), Mockito.eq(5L), Mockito.anyMap()))
            .thenReturn(AdminSalesDealCustomFieldsResult(5L, mapOf("c_type" to "o_hire")))
        Mockito.`when`(adminSalesDealService.mergeCustomFields(Mockito.eq(ADMIN_ID), Mockito.eq(6L), Mockito.anyMap()))
            .thenThrow(InvalidRequestFieldException("values.c_type", "표 문서에 없는 속성입니다."))

        // when & then
        mockMvc.perform(admin(patch("$PATH/5/custom-fields").contentType(MediaType.APPLICATION_JSON).content("""{"values": {"c_type": "o_hire"}}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.salesDealId").value(5))
            .andExpect(jsonPath("$.data.customFields.c_type").value("o_hire"))
        mockMvc.perform(admin(patch("$PATH/6/custom-fields").contentType(MediaType.APPLICATION_JSON).content("""{"values": {"c_type": "x"}}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[values.c_type] 표 문서에 없는 속성입니다."))
    }

    @Test
    fun `단계 선택지는 stages 로 주고, 저장은 목록 전체를 넘기며 쓰는 단계를 빼면 SALES_DEAL_STAGE_IN_USE 400이다`() {
        // given
        val saved = mutableListOf<List<SalesDealStage>>()
        Mockito.`when`(adminSalesDealService.getStages()).thenReturn(SalesDealOption.defaultStages())
        Mockito.doAnswer { invocation -> saved.add(invocation.getArgument(0)) }
            .`when`(adminSalesDealService).replaceStages(listOf(SalesDealStage("DONE", "완료", false)))
        Mockito.doThrow(InvalidValueException(SalesDealErrorCode.SALES_DEAL_STAGE_IN_USE))
            .`when`(adminSalesDealService).replaceStages(listOf(SalesDealStage("FAIL", "Fail", true)))
        Mockito.doThrow(InvalidRequestFieldException("stages[0].name", "1~30자여야 합니다."))
            .`when`(adminSalesDealService).replaceStages(listOf(SalesDealStage("DONE", " ", false)))

        // when & then
        mockMvc.perform(admin(get("$PATH/options")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.stages.length()").value(8))
            .andExpect(jsonPath("$.data.stages[0].id").value("NOT_STARTED"))
            .andExpect(jsonPath("$.data.stages[6].name").value("Drop"))
            .andExpect(jsonPath("$.data.stages[6].excludeFromUnpaid").value(true))
        mockMvc.perform(admin(put("$PATH/options").contentType(MediaType.APPLICATION_JSON).content(stages("DONE", "완료", "false"))))
            .andExpect(status().isOk)
        assertEquals(listOf(listOf(SalesDealStage("DONE", "완료", false))), saved)
        mockMvc.perform(admin(put("$PATH/options").contentType(MediaType.APPLICATION_JSON).content(stages("FAIL", "Fail", "true"))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("SALES_DEAL_STAGE_IN_USE"))
        mockMvc.perform(admin(put("$PATH/options").contentType(MediaType.APPLICATION_JSON).content(stages("DONE", " ", "false"))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[stages[0].name] 1~30자여야 합니다."))
        mockMvc.perform(admin(put("$PATH/options").contentType(MediaType.APPLICATION_JSON).content(stages("DONE", "완료", "null"))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[stages[0].excludeFromUnpaid]")))
    }

    @Test
    fun `딜 표 문서는 리드 표 문서와 같은 모양으로 주고 받는다`() {
        // given
        val property = SalesBoardTableProperty("c_type", "유형", SalesBoardTablePropertyType.SELECT, emptyList())
        Mockito.`when`(adminSalesDealService.getTable()).thenReturn(AdminSalesBoardTableResult(listOf(property), mapOf("order" to listOf("c_type"))))
        Mockito.doThrow(InvalidRequestFieldException("properties[0].name", "1~50자여야 합니다."))
            .`when`(adminSalesDealService).replaceTable(listOf(property.copy(name = " ")), emptyMap())

        // when & then
        mockMvc.perform(admin(get("$PATH/table")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.properties[0].id").value("c_type"))
            .andExpect(jsonPath("$.data.properties[0].type").value("SELECT"))
            .andExpect(jsonPath("$.data.view.order[0]").value("c_type"))
        val table = """{"properties": [{"id": "c_type", "name": "유형", "type": "SELECT"}], "view": {}}"""
        mockMvc.perform(admin(put("$PATH/table").contentType(MediaType.APPLICATION_JSON).content(table)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.properties[0].name").value("유형"))
        Mockito.verify(adminSalesDealService).replaceTable(listOf(property), emptyMap())
        val blank = """{"properties": [{"id": "c_type", "name": " ", "type": "SELECT"}], "view": {}}"""
        mockMvc.perform(admin(put("$PATH/table").contentType(MediaType.APPLICATION_JSON).content(blank)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[properties[0].name] 1~50자여야 합니다."))
    }

    @Test
    fun `가져오기는 행마다 만들기 본문을 받아 건수와 건너뛴 옛 딜 id를 주고, 틀린 행은 줄마다 알린다`() {
        // given
        Mockito.`when`(adminSalesDealService.importDeals(listOf(CREATE.copy(legacyId = "L1"))))
            .thenReturn(AdminSalesDealImportResult(createdCount = 0, skippedCount = 1, skippedLegacyIds = listOf("L1")))
        Mockito.`when`(adminSalesDealService.importDeals(listOf(CREATE.copy(stageId = "GONE"))))
            .thenThrow(
                InvalidRequestFieldsException(
                    listOf("rows[0].stageId" to "GONE는 고를 수 없는 값입니다.", "rows[0].salesLeadId" to "없는 리드·고객사입니다."),
                ),
            )

        // when & then
        mockMvc.perform(admin(post("$PATH/imports").contentType(MediaType.APPLICATION_JSON).content(rows("""{"salesLeadId": 3, "name": "취업 특강", "legacyId": "L1"}"""))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.createdCount").value(0))
            .andExpect(jsonPath("$.data.skippedCount").value(1))
            .andExpect(jsonPath("$.data.skippedLegacyIds[0]").value("L1"))
        mockMvc.perform(admin(post("$PATH/imports").contentType(MediaType.APPLICATION_JSON).content(rows("""{"salesLeadId": 3, "name": "취업 특강", "stageId": "GONE"}"""))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            .andExpect(jsonPath("$.message").value("[rows[0].stageId] GONE는 고를 수 없는 값입니다.\n[rows[0].salesLeadId] 없는 리드·고객사입니다."))
        mockMvc.perform(admin(post("$PATH/imports").contentType(MediaType.APPLICATION_JSON).content(rows())))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[rows]")))
        mockMvc.perform(admin(post("$PATH/imports").contentType(MediaType.APPLICATION_JSON).content(rows("""{"salesLeadId": 3}"""))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[rows[0].name]")))
    }

    private fun rows(vararg rows: String) = """{"rows": [${rows.joinToString(",")}]}"""

    private fun stages(id: String, name: String, excludeFromUnpaid: String) =
        """{"stages": [{"id": "$id", "name": "$name", "excludeFromUnpaid": $excludeFromUnpaid}]}"""

    private fun deal() = AdminSalesDealResult(
        id = 5L,
        salesLeadId = 3L,
        salesLead = AdminSalesDealLeadResult(
            id = 3L,
            kind = SalesLeadKind.LEAD,
            companyName = "클래스101",
            name = "김하늘",
            title = null,
            email = null,
            stage = AdminSalesOptionRefResult(11L, "시작 전"),
            category = null,
            manager = null,
            customFields = mapOf("c_priority" to "o_high"),
        ),
        name = "취업 특강",
        stageId = "NOT_STARTED",
        manager = AdminSalesLeadManagerResult(ADMIN_ID, "김매니저"),
        memo = null,
        legacyId = null,
        customFields = mapOf("c_type" to "o_edu"),
        advertisementContract = null,
        createdAt = LocalDateTime.of(2026, 12, 9, 10, 0),
    )

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-deals"
        const val ADMIN_ID = 7L
        val CREATE = AdminSalesDealCreateCommand(
            salesLeadId = 3L,
            name = "취업 특강",
            stageId = null,
            managerUserId = null,
            memo = null,
            legacyId = null,
            customFields = emptyMap(),
        )
    }
}
