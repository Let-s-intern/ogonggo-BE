package com.ogonggo.adminapi.salestimelinenote.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate
import java.time.LocalDateTime

@WebMvcTest(controllers = [AdminSalesTimelineNoteController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesTimelineNoteControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminSalesTimelineNoteService: AdminSalesTimelineNoteService

    @Test
    fun `메모 채널 옵션 식별자는 양수여야 하고 100개까지 받는다`() {
        // given
        val bodies = listOf(
            """{"type": "RECORD", "content": "통화", "channelOptionIds": [3, 0]}""",
            """{"type": "RECORD", "content": "통화", "channelOptionIds": [null]}""",
            """{"type": "RECORD", "content": "통화", "channelOptionIds": [${(1..101).joinToString(", ")}]}""",
        )

        // when & then
        bodies.forEach { body ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            mockMvc.perform(admin(put("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(bodies.first())))
            .andExpect(jsonPath("$.message").value("[channelOptionIds] 옵션 식별자는 양수여야 합니다."))
        Mockito.verifyNoInteractions(adminSalesTimelineNoteService)
    }

    @Test
    fun `메모 추가는 같은 채널 식별자를 하나로 쳐서 넘기고 채널을 id·이름으로 준다`() {
        // given
        val received = mutableListOf<AdminSalesTimelineNoteCommand>()
        Mockito.`when`(
            adminSalesTimelineNoteService.createNote(Mockito.eq(1L), Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesTimelineNoteCommand::class.java) ?: COMMAND),
        ).thenAnswer { invocation ->
            received += invocation.getArgument<AdminSalesTimelineNoteCommand>(2)
            note(listOf(AdminSalesOptionRefResult(3L, "통화"), AdminSalesOptionRefResult(4L, "이메일")))
        }
        val body = """{"type": "RECORD", "date": "2026-12-07", "content": "통화 뒤 메일", "channelOptionIds": [4, 3, 4]}"""

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.channels[0].id").value(3))
            .andExpect(jsonPath("$.data.channels[0].name").value("통화"))
            .andExpect(jsonPath("$.data.channels[1].id").value(4))
            .andExpect(jsonPath("$.data.channels[1].name").value("이메일"))
        assertEquals(listOf(setOf(4L, 3L)), received.map { it.channelOptionIds })
    }

    @Test
    fun `고를 수 없는 메모 채널 옵션이면 400 SALES_OPTION_UNAVAILABLE이다`() {
        // given
        val unavailable = InvalidValueException(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE)
        Mockito.`when`(
            adminSalesTimelineNoteService.createNote(Mockito.eq(1L), Mockito.eq(ADMIN_ID), Mockito.any(AdminSalesTimelineNoteCommand::class.java) ?: COMMAND),
        ).thenThrow(unavailable)
        Mockito.`when`(
            adminSalesTimelineNoteService.replaceNote(Mockito.eq(1L), Mockito.eq(5L), Mockito.any(AdminSalesTimelineNoteCommand::class.java) ?: COMMAND),
        ).thenThrow(unavailable)
        val body = """{"type": "RECORD", "content": "통화", "channelOptionIds": [999999]}"""

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("SALES_OPTION_UNAVAILABLE"))
        mockMvc.perform(admin(put("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("SALES_OPTION_UNAVAILABLE"))
    }

    @Test
    fun `붙일 딜은 보냈는지와 값을 넘기고, 응답에 딜과 딜 이름을 준다`() {
        // given
        val received = mutableListOf<AdminSalesTimelineNoteCommand>()
        Mockito.`when`(
            adminSalesTimelineNoteService.replaceNote(Mockito.eq(1L), Mockito.eq(5L), Mockito.any(AdminSalesTimelineNoteCommand::class.java) ?: COMMAND),
        ).thenAnswer { invocation ->
            received += invocation.getArgument<AdminSalesTimelineNoteCommand>(2)
            note(emptyList())
        }
        val bodies = listOf(
            """{"type": "RECORD", "content": "통화"}""",
            """{"type": "RECORD", "content": "통화", "salesDealId": null}""",
            """{"type": "RECORD", "content": "통화", "salesDealId": 9}""",
        )

        // when & then
        bodies.forEach { body ->
            mockMvc.perform(admin(put("$PATH/5").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.salesDealId").value(9))
                .andExpect(jsonPath("$.data.salesDealName").value("취업 특강"))
        }
        assertEquals(listOf(null to false, null to true, 9L to true), received.map { it.salesDealId to it.salesDealIdSent })
        mockMvc.perform(admin(put("$PATH/5").contentType(MediaType.APPLICATION_JSON).content("""{"type": "RECORD", "content": "통화", "salesDealId": 0}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("[salesDealId]")))
    }

    private fun note(channels: List<AdminSalesOptionRefResult>) = AdminSalesTimelineNoteResult(
        id = 5L,
        type = SalesTimelineNoteType.RECORD,
        date = LocalDate.of(2026, 12, 7),
        channels = channels,
        content = "통화 뒤 메일",
        fromStage = null,
        toStage = null,
        author = null,
        salesDealId = 9L,
        salesDealName = "취업 특강",
        registeredAt = REGISTERED_AT,
        updatedAt = REGISTERED_AT,
    )

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-leads/1/timeline-notes"
        const val ADMIN_ID = 7L
        val COMMAND = AdminSalesTimelineNoteCommand(SalesTimelineNoteType.RECORD, null, emptySet(), "통화")
        val REGISTERED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    }
}
