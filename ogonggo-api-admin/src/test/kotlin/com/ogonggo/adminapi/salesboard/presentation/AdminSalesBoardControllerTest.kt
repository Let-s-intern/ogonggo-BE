package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardCardResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardQuarter
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardSearchCondition
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardService
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardTableResult
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.saleslead.domain.SalesLeadKind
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate
import java.time.LocalDateTime

@WebMvcTest(controllers = [AdminSalesBoardController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesBoardControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminSalesBoardService: AdminSalesBoardService

    @Test
    fun `분기는 2026-Q4 모양으로 받아 조건으로 넘기고, 모양이 다르면 400이다`() {
        // given
        val condition = AdminSalesBoardSearchCondition(quarter = AdminSalesBoardQuarter(2026, 4), keyword = "하늘")
        Mockito.`when`(adminSalesBoardService.getBoard(condition)).thenReturn(AdminSalesBoardResult(0, emptyList(), emptyList()))

        // when & then
        mockMvc.perform(admin(get("$PATH/cards").param("quarter", "2026-Q4").param("keyword", "하늘")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        listOf("2026-Q5", "2026-4Q", "26-Q1").forEach { quarter ->
            mockMvc.perform(admin(get("$PATH/cards").param("quarter", quarter)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
    }

    @Test
    fun `카드 옮기기는 단계 옵션 식별자가 필수이고 식별자는 양수여야 한다`() {
        // when & then
        listOf(
            "$PATH/cards/1/stage" to "{}",
            "$PATH/cards/1/stage" to """{"stageOptionId": 0}""",
            "$PATH/cards/1/stage" to """{"stage": "IN_DISCUSSION"}""",
            "$PATH/cards/0/stage" to """{"stageOptionId": 3}""",
        ).forEach { (path, body) ->
            mockMvc.perform(admin(patch(path).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminSalesBoardService)
    }

    @Test
    fun `카드 옮기기는 로그인한 관리자와 단계 옵션을 넘기고 빈 메모는 null로 넘긴다`() {
        // when
        mockMvc.perform(admin(patch("$PATH/cards/5/stage").contentType(MediaType.APPLICATION_JSON).content("""{"stageOptionId": 3, "content": " "}""")))

        // then
        Mockito.verify(adminSalesBoardService).moveCard(5L, ADMIN_ID, 3L, null)
    }

    @Test
    fun `구분과 단계 옵션으로 거르는 조건을 넘긴다`() {
        // given
        val condition = AdminSalesBoardSearchCondition(stageOptionId = 3, kind = SalesLeadKind.CUSTOMER)
        Mockito.`when`(adminSalesBoardService.getBoard(condition)).thenReturn(AdminSalesBoardResult(0, emptyList(), emptyList()))

        // when & then
        mockMvc.perform(admin(get("$PATH/cards").param("stageOptionId", "3").param("kind", "CUSTOMER")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(admin(get("$PATH/cards").param("kind", "SALES_LEAD")))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `출처 필터는 sourceOptionId로 받아 넘기고 카드의 출처를 id·이름으로 주며 식별자는 양수여야 한다`() {
        // given
        val condition = AdminSalesBoardSearchCondition(sourceOptionId = 21)
        Mockito.`when`(adminSalesBoardService.getBoard(condition))
            .thenReturn(AdminSalesBoardResult(1, emptyList(), listOf(card(AdminSalesOptionRefResult(21L, "콜드콜")))))

        // when & then
        mockMvc.perform(admin(get("$PATH/cards").param("sourceOptionId", "21")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.cards[0].source.id").value(21))
            .andExpect(jsonPath("$.data.cards[0].source.name").value("콜드콜"))
            .andExpect(jsonPath("$.data.cards[0].customFields.c_priority").value("o_high"))
        listOf("$PATH/cards", "$PATH/calendar").forEach { path ->
            mockMvc.perform(admin(get(path).param("from", "2026-12-01").param("to", "2026-12-31").param("sourceOptionId", "0")))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
    }

    @Test
    fun `캘린더는 from과 to가 필수이고 ISO 날짜여야 한다`() {
        // when & then
        listOf(
            get("$PATH/calendar").param("from", "2026-12-01"),
            get("$PATH/calendar").param("from", "2026/12/01").param("to", "2026-12-31"),
        ).forEach { request ->
            mockMvc.perform(admin(request)).andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminSalesBoardService)
    }

    @Test
    fun `표 문서는 속성 정의와 뷰 설정을 주고 속성 타입은 enum 이름이다`() {
        // given
        Mockito.`when`(adminSalesBoardService.getTable()).thenReturn(
            AdminSalesBoardTableResult(
                listOf(PRIORITY),
                mapOf("order" to listOf("c_priority"), "widths" to mapOf("c_priority" to 160)),
            ),
        )

        // when & then
        mockMvc.perform(admin(get("$PATH/table")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.properties[0].id").value("c_priority"))
            .andExpect(jsonPath("$.data.properties[0].type").value("SELECT"))
            .andExpect(jsonPath("$.data.properties[0].options[0].id").value("o_high"))
            .andExpect(jsonPath("$.data.view.order[0]").value("c_priority"))
            .andExpect(jsonPath("$.data.view.widths.c_priority").value(160))
    }

    @Test
    fun `표 문서 저장은 속성과 뷰 설정을 넘기고 저장한 문서를 다시 읽어 주며 선택지를 빼면 빈 목록이다`() {
        // given
        val budget = SalesBoardTableProperty("c_budget", "예산", SalesBoardTablePropertyType.NUMBER, emptyList())
        Mockito.`when`(adminSalesBoardService.getTable()).thenReturn(AdminSalesBoardTableResult(listOf(PRIORITY, budget), mapOf("hidden" to listOf("source"))))
        val body = """
            {
              "properties": [
                {"id": "c_priority", "name": "우선순위", "type": "SELECT", "options": [{"id": "o_high", "name": "높음"}]},
                {"id": "c_budget", "name": "예산", "type": "NUMBER"}
              ],
              "view": {"hidden": ["source"]}
            }
        """

        // when & then
        mockMvc.perform(admin(put("$PATH/table").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.properties[1].id").value("c_budget"))
            .andExpect(jsonPath("$.data.view.hidden[0]").value("source"))
        Mockito.verify(adminSalesBoardService).replaceTable(listOf(PRIORITY, budget), mapOf("hidden" to listOf("source")))
    }

    @Test
    fun `표 문서 저장은 속성·선택지 id 모양, 개수, 타입 이름, 뷰 설정이 객체인지를 요청에서 보고 400이다`() {
        // given
        val property = """{"id": "c_a", "name": "속성", "type": "TEXT"}"""
        val tooMany = (1..51).joinToString(",") { """{"id": "c_$it", "name": "속성", "type": "TEXT"}""" }

        // when & then
        listOf(
            """{"properties": [{"id": "priority", "name": "속성", "type": "TEXT"}], "view": {}}""" to "[properties[0].id]",
            """{"properties": [{"id": "c_a", "name": "속성", "type": "SELECT", "options": [{"id": "high", "name": "높음"}]}], "view": {}}""" to
                "[properties[0].options[0].id]",
            """{"properties": [$tooMany], "view": {}}""" to "[properties]",
            """{"properties": [{"id": "c_a", "name": "속성", "type": "text"}], "view": {}}""" to null,
            """{"properties": [$property], "view": []}""" to null,
            """{"properties": [$property]}""" to null,
            """{"view": {}}""" to null,
        ).forEach { (body, messagePrefix) ->
            val result = mockMvc.perform(admin(put("$PATH/table").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            messagePrefix?.let { prefix ->
                result.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith(prefix)))
            }
        }
        Mockito.verifyNoInteractions(adminSalesBoardService)
    }

    @Test
    fun `core 가 거른 표 문서 규칙은 칸 이름을 담은 400 이다`() {
        // given
        Mockito.doThrow(InvalidRequestFieldException("properties[1].id", "속성 id c_a가 겹칩니다."))
            .`when`(adminSalesBoardService).replaceTable(Mockito.anyList(), Mockito.anyMap())
        val body = """{"properties": [{"id": "c_a", "name": "가", "type": "TEXT"}, {"id": "c_a", "name": "나", "type": "TEXT"}], "view": {}}"""

        // when & then
        mockMvc.perform(admin(put("$PATH/table").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            .andExpect(jsonPath("$.message").value("[properties[1].id] 속성 id c_a가 겹칩니다."))
    }

    private fun card(source: AdminSalesOptionRefResult?) = AdminSalesBoardCardResult(
        kind = SalesLeadKind.LEAD,
        id = 5L,
        companyName = "와디즈",
        name = "이하늘",
        title = null,
        stage = AdminSalesOptionRefResult(11L, "시작 전"),
        source = source,
        category = null,
        manager = null,
        memberLinked = false,
        latestNote = null,
        recordCount = 0,
        lastContactedDate = null,
        scheduledNote = null,
        stageEnteredDate = LocalDate.of(2026, 12, 7),
        contract = null,
        registeredAt = LocalDateTime.of(2026, 12, 7, 10, 0),
        customFields = mapOf("c_priority" to "o_high"),
    )

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-board"
        const val ADMIN_ID = 7L

        val PRIORITY = SalesBoardTableProperty(
            "c_priority",
            "우선순위",
            SalesBoardTablePropertyType.SELECT,
            listOf(SalesBoardTablePropertyOption("o_high", "높음")),
        )
    }
}
