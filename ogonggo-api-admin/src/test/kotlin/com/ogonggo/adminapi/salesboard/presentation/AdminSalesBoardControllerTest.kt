package com.ogonggo.adminapi.salesboard.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardQuarter
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardSearchCondition
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardService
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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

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
    fun `카드 옮기기는 칸이 필수이고 종류와 식별자가 올바라야 한다`() {
        // when & then
        listOf(
            "$PATH/cards/CUSTOMER/1/stage" to "{}",
            "$PATH/cards/CUSTOMER/1/stage" to """{"stage": "UNKNOWN"}""",
            "$PATH/cards/DEAL/1/stage" to """{"stage": "IN_DISCUSSION"}""",
            "$PATH/cards/CUSTOMER/0/stage" to """{"stage": "IN_DISCUSSION"}""",
        ).forEach { (path, body) ->
            mockMvc.perform(admin(patch(path).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminSalesBoardService)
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

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-board"
        const val ADMIN_ID = 7L
    }
}
