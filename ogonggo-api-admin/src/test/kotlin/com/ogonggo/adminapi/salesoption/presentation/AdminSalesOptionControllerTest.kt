package com.ogonggo.adminapi.salesoption.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionResult
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionService
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminSalesOptionController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesOptionControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminSalesOptionService: AdminSalesOptionService

    @Test
    fun `관리자 권한이 없으면 세일즈 옵션은 403이다`() {
        mockMvc.perform(get(PATH).with(user("member")))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        Mockito.verifyNoInteractions(adminSalesOptionService)
    }

    @Test
    fun `목록은 kind를 넘기고 옵션마다 쓰는 수와 고정 첫 단계 여부를 준다`() {
        // given
        Mockito.`when`(adminSalesOptionService.getSalesOptions(SalesOptionKind.STAGE)).thenReturn(
            listOf(
                option(1L, "시작 전", sortOrder = 0, fixedFirst = true, usageCount = 3L),
                option(2L, "컨택", sortOrder = 1),
            ),
        )

        // when & then
        mockMvc.perform(admin(get(PATH).param("kind", "STAGE")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items.length()").value(2))
            .andExpect(jsonPath("$.data.items[0].id").value(1))
            .andExpect(jsonPath("$.data.items[0].kind").value("STAGE"))
            .andExpect(jsonPath("$.data.items[0].name").value("시작 전"))
            .andExpect(jsonPath("$.data.items[0].sortOrder").value(0))
            .andExpect(jsonPath("$.data.items[0].fixedFirst").value(true))
            .andExpect(jsonPath("$.data.items[0].usageCount").value(3))
            .andExpect(jsonPath("$.data.items[1].fixedFirst").value(false))
    }

    @Test
    fun `추가는 201과 옵션 하나를 준다`() {
        // given
        Mockito.`when`(adminSalesOptionService.createSalesOption(SalesOptionKind.STAGE, "계약 진행"))
            .thenReturn(option(9L, "계약 진행", sortOrder = 7))

        // when & then
        mockMvc.perform(admin(json(post(PATH), """{"kind": "STAGE", "name": "계약 진행"}""")))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value(201))
            .andExpect(jsonPath("$.data.id").value(9))
            .andExpect(jsonPath("$.data.usageCount").value(0))
    }

    @Test
    fun `이름이 비었거나 30자를 넘거나 kind가 없으면 400이고 서비스를 부르지 않는다`() {
        val longName = "가".repeat(31)
        listOf(
            json(post(PATH), """{"kind": "STAGE", "name": "  "}"""),
            json(post(PATH), """{"kind": "STAGE", "name": "$longName"}"""),
            json(post(PATH), """{"name": "계약 진행"}"""),
            json(post(PATH), """{"kind": "UNKNOWN", "name": "계약 진행"}"""),
            json(patch("$PATH/1"), """{"name": ""}"""),
            json(patch("$PATH/1"), """{"name": "$longName"}"""),
        ).forEach { request ->
            mockMvc.perform(admin(request))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }

        Mockito.verifyNoInteractions(adminSalesOptionService)
    }

    @Test
    fun `순서 변경 목록이 비었거나 양수가 아니거나 비어 있는 값이 있으면 400이다`() {
        listOf(
            """{"kind": "SOURCE", "salesOptionIds": []}""",
            """{"kind": "SOURCE", "salesOptionIds": [1, 0]}""",
            """{"kind": "SOURCE", "salesOptionIds": [1, null]}""",
            """{"salesOptionIds": [1, 2]}""",
        ).forEach { body ->
            mockMvc.perform(admin(json(put("$PATH/order"), body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }

        Mockito.verifyNoInteractions(adminSalesOptionService)
    }

    @Test
    fun `PUT order는 식별자 경로가 아니라 순서 변경으로 가고 새 순서의 목록을 준다`() {
        // given
        Mockito.`when`(adminSalesOptionService.replaceSalesOptionOrder(SalesOptionKind.SOURCE, listOf(3L, 2L)))
            .thenReturn(listOf(option(3L, "B", kind = SalesOptionKind.SOURCE, sortOrder = 0), option(2L, "A", kind = SalesOptionKind.SOURCE, sortOrder = 1)))

        // when & then
        mockMvc.perform(admin(json(put("$PATH/order"), """{"kind": "SOURCE", "salesOptionIds": [3, 2]}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(3))
            .andExpect(jsonPath("$.data.items[1].id").value(2))
    }

    @Test
    fun `쓰고 있는 옵션을 지우면 409 SALES_OPTION_IN_USE이다`() {
        // given
        Mockito.doThrow(ConflictException(SalesOptionErrorCode.SALES_OPTION_IN_USE))
            .`when`(adminSalesOptionService).deleteSalesOption(5L)

        // when & then
        mockMvc.perform(admin(delete("$PATH/5")))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.code").value("SALES_OPTION_IN_USE"))
            .andExpect(jsonPath("$.message").value(SalesOptionErrorCode.SALES_OPTION_IN_USE.message))
    }

    @Test
    fun `삭제가 성공하면 data는 null이다`() {
        mockMvc.perform(admin(delete("$PATH/5")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").doesNotExist())

        Mockito.verify(adminSalesOptionService).deleteSalesOption(5L)
    }

    private fun option(
        id: Long,
        name: String,
        kind: SalesOptionKind = SalesOptionKind.STAGE,
        sortOrder: Int,
        fixedFirst: Boolean = false,
        usageCount: Long = 0L,
    ): AdminSalesOptionResult = AdminSalesOptionResult(id, kind, name, sortOrder, fixedFirst, usageCount)

    private fun json(request: MockHttpServletRequestBuilder, body: String): MockHttpServletRequestBuilder =
        request.contentType(MediaType.APPLICATION_JSON).content(body)

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-options"
        const val ADMIN_ID = 7L
    }
}
