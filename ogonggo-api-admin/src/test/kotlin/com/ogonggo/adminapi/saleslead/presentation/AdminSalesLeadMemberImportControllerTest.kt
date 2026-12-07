package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadMemberImportService
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadUnlinkedMemberPageResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadUnlinkedMemberResult
import java.time.LocalDateTime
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminSalesLeadMemberImportController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesLeadMemberImportControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var service: AdminSalesLeadMemberImportService

    @Test
    fun `리드에 없는 비즈니스 회원 목록은 1부터 센 쪽과 검색어를 넘기고 비슷한 리드 식별자를 함께 준다`() {
        // given
        Mockito.`when`(service.getUnlinkedMembers("클래스", 1, 5)).thenReturn(
            AdminSalesLeadUnlinkedMemberPageResult(
                items = listOf(member(similarSalesLeadId = 9L)),
                page = 1,
                size = 5,
                totalElements = 6,
                totalPages = 2,
            ),
        )

        // when & then
        mockMvc.perform(admin(get("$PATH/unlinked-company-members").param("page", "2").param("size", "5").param("keyword", "클래스")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].userId").value(7))
            .andExpect(jsonPath("$.data.items[0].organizationName").value("클래스101"))
            .andExpect(jsonPath("$.data.items[0].similarSalesLeadId").value(9))
            .andExpect(jsonPath("$.data.pageInfo.totalElements").value(6))
    }

    @Test
    fun `리드에 없는 비즈니스 회원 목록의 쪽 크기는 100 이하여야 한다`() {
        mockMvc.perform(admin(get("$PATH/unlinked-company-members").param("size", "101")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        Mockito.verifyNoInteractions(service)
    }

    @Test
    fun `회원을 리드로 옮기기는 겹친 식별자를 한 번만 넘기고 건수를 돌려준다`() {
        // given
        Mockito.`when`(service.importMembers(listOf(7L, 8L))).thenReturn(AdminSalesLeadMemberImportResult(1, 1, 0))

        // when & then
        mockMvc.perform(admin(post("$PATH/member-imports").contentType(MediaType.APPLICATION_JSON).content("""{"userIds": [7, 8, 7]}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.createdCount").value(1))
            .andExpect(jsonPath("$.data.linkedCount").value(1))
            .andExpect(jsonPath("$.data.skippedCount").value(0))
    }

    @Test
    fun `회원을 리드로 옮기기는 1명 이상 500명 이하의 양수 식별자여야 한다`() {
        // given
        val bodies = listOf(
            """{"userIds": []}""",
            """{"userIds": [${(1..501).joinToString(",")}]}""",
            """{"userIds": [7, 0]}""",
            """{"userIds": [7, null]}""",
        )

        // when & then
        bodies.forEach { body ->
            mockMvc.perform(admin(post("$PATH/member-imports").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(service)
    }

    private fun member(similarSalesLeadId: Long?) = AdminSalesLeadUnlinkedMemberResult(
        userId = 7L,
        email = "hr@class101.net",
        organizationName = "클래스101",
        managerName = "김하늘",
        managerTitle = "팀장",
        managerPhone = "010-1234-5678",
        notificationEmail = null,
        homepageUrl = null,
        businessNumber = "1234567890",
        joinedAt = LocalDateTime.of(2026, 12, 1, 10, 0),
        similarSalesLeadId = similarSalesLeadId,
    )

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(authentication(UsernamePasswordAuthenticationToken(7L, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY)))))

    private companion object {
        const val PATH = "/api/v1/admin/sales-leads"
    }
}
