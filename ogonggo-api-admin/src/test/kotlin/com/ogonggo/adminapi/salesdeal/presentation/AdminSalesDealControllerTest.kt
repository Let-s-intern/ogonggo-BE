package com.ogonggo.adminapi.salesdeal.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealBulkDeleteResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCreateCommand
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCustomFieldsResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealLeadResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealListResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealPaymentResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealService
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealUpdateCommand
import com.ogonggo.adminapi.salesdeal.business.Sent
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadManagerResult
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.error.EntityNotFoundException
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
    fun `목록은 deals 로 딜과 붙은 리드 요약, 결제를 준다`() {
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
            .andExpect(jsonPath("$.data.deals[0].payment.amount").value(500_000))
            .andExpect(jsonPath("$.data.deals[0].payment.paid").value(false))
            .andExpect(jsonPath("$.data.deals[0].payment.paidDate").isEmpty)
            .andExpect(jsonPath("$.data.deals[0].customFields.c_type").value("o_edu"))
    }

    @Test
    fun `만들기는 이름을 다듬고 결제를 펼쳐 넘기며 201과 다시 읽은 딜을 준다`() {
        // given
        val commands = mutableListOf<AdminSalesDealCreateCommand>()
        Mockito.`when`(adminSalesDealService.createDeal(Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesDealCreateCommand::class.java) ?: CREATE))
            .thenAnswer { invocation -> 5L.also { commands += invocation.getArgument<AdminSalesDealCreateCommand>(1) } }
        Mockito.`when`(adminSalesDealService.getDeal(5L)).thenReturn(deal())
        val body = """
            {"salesLeadId": 3, "name": " 취업 특강 ", "memo": "  ", "payment": {"amount": 500000, "paidDate": "2026-12-09"},
             "customFields": {"c_type": "o_edu"}}
        """.trimIndent()

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.id").value(5))
        assertEquals(
            CREATE.copy(paymentAmount = 500_000, paidDate = LocalDate.of(2026, 12, 9), customFields = mapOf("c_type" to "o_edu")),
            commands.single(),
        )
    }

    @Test
    fun `만들기는 리드와 이름이 없거나 금액이 음수면 400 BAD_REQUEST이고, 리드가 없으면 404다`() {
        // given
        Mockito.`when`(adminSalesDealService.createDeal(Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesDealCreateCommand::class.java) ?: CREATE))
            .thenThrow(EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND))

        // when & then
        listOf(
            """{"name": "취업 특강"}""" to "[salesLeadId]",
            """{"salesLeadId": 3, "name": "  "}""" to "[name]",
            """{"salesLeadId": 3, "name": "특강", "payment": {"amount": -1}}""" to "[payment.amount]",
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
        val body = """{"stageId": "DONE", "memo": null, "managerUserId": null, "payment": {"amount": 1000}}"""

        // when & then
        mockMvc.perform(admin(patch("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(5))
        assertEquals(
            AdminSalesDealUpdateCommand(stageId = "DONE", memo = Sent(null), managerUserId = Sent(null), paymentAmount = Sent(1000L)),
            commands.single(),
        )
    }

    @Test
    fun `고치기에서 리드·이름·단계·결제 완료를 비우면 400이고, 없는 딜은 SALES_DEAL_NOT_FOUND 404다`() {
        // given
        Mockito.doThrow(EntityNotFoundException(SalesDealErrorCode.SALES_DEAL_NOT_FOUND))
            .`when`(adminSalesDealService)
            .updateDeal(Mockito.eq(ADMIN_ID), Mockito.eq(9L), Mockito.any(AdminSalesDealUpdateCommand::class.java) ?: AdminSalesDealUpdateCommand())

        // when & then
        listOf(
            """{"salesLeadId": null}""" to "[salesLeadId] 비울 수 없습니다.",
            """{"name": " "}""" to "[name] 비울 수 없습니다.",
            """{"stageId": null}""" to "[stageId] 비울 수 없습니다.",
            """{"payment": {"paid": null}}""" to "[payment.paid] 참·거짓이어야 합니다.",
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
        periodStartDate = null,
        periodEndDate = null,
        manager = AdminSalesLeadManagerResult(ADMIN_ID, "김매니저"),
        memo = null,
        legacyId = null,
        payment = AdminSalesDealPaymentResult(500_000, false, null),
        customFields = mapOf("c_type" to "o_edu"),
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
            periodStartDate = null,
            periodEndDate = null,
            managerUserId = null,
            memo = null,
            legacyId = null,
            paymentAmount = null,
            paid = false,
            paidDate = null,
            customFields = emptyMap(),
        )
    }
}
