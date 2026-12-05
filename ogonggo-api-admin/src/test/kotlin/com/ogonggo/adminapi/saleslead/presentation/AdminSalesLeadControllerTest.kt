package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminSalesLeadController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminSalesLeadControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminSalesLeadService: AdminSalesLeadService

    @MockBean
    private lateinit var adminCustomerService: AdminCustomerService

    @Test
    fun `CSV 업로드는 file 파트의 바이트를 넘기고 건수를 돌려준다`() {
        // given
        val bytes = "회사명\n클래스101\n".toByteArray()
        stubImport { received ->
            check(received.contentEquals(bytes)) { "업로드한 바이트가 아닙니다." }
            AdminSalesLeadCsvImportResult(createdCount = 1, skippedCount = 0)
        }

        // when & then
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "leads.csv", "text/csv", bytes))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.createdCount").value(1))
            .andExpect(jsonPath("$.data.skippedCount").value(0))
    }

    @Test
    fun `CSV 파일이 없거나 비었거나 행이 잘못되면 400 BAD_REQUEST이고 message에 file 문제를 담는다`() {
        // given
        val invalid = "회사명,단계\n클래스101,계약\n".toByteArray()
        stubImport { throw InvalidRequestFieldException("file", "2행 단계: '계약'은(는) 쓸 수 없는 값입니다.") }

        // when & then
        mockMvc.perform(admin(multipart(CSV_PATH)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "leads.csv", "text/csv", ByteArray(0)))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[file] 파일이 비어 있습니다."))
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "leads.csv", "text/csv", invalid))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[file] 2행 단계: '계약'은(는) 쓸 수 없는 값입니다."))
    }

    @Test
    fun `리드 추가는 회사명·담당자 이름·단계가 필수이고 수정은 이름을 비울 수 있다`() {
        // given
        val missingName = """{"companyName": "클래스101", "stage": "DISCOVERED"}"""
        val missingStage = """{"companyName": "클래스101", "name": "김하늘"}"""

        // when & then
        listOf(missingName, missingStage).forEach { body ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)

        // 수정 응답은 수정한 리드를 다시 읽으므로 서비스 결과가 필요해 이름 검증만 본다: 400이 아니면 된다.
        mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(missingName)))
            .andExpect { result -> check(result.response.status != 400) { result.response.contentAsString } }
    }

    @Test
    fun `단계 변경은 단계가 필수이고 리드 단계가 아닌 값은 400이다`() {
        // given
        val missingStage = """{"content": "메모"}"""
        val customerStage = """{"stage": "CONTACT_STARTED"}"""

        // when & then
        listOf(missingStage, customerStage).forEach { body ->
            mockMvc.perform(admin(patch("$PATH/1/stage").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    @Test
    fun `단계 변경은 로그인한 관리자를 작성자로 넘기고 빈 메모는 null로 넘긴다`() {
        // when
        mockMvc.perform(
            admin(patch("$PATH/3/stage").contentType(MediaType.APPLICATION_JSON).content("""{"stage": "CONTACTED", "content": " "}""")),
        )

        // then
        Mockito.verify(adminSalesLeadService).changeStage(3L, ADMIN_ID, SalesLeadStage.CONTACTED, null)
    }

    @Test
    fun `회원 연결과 후보 아님은 회원 식별자가 필수다`() {
        // when & then
        listOf("{}", """{"userId": 0}""").forEach { body ->
            mockMvc.perform(admin(put("$PATH/1/member-link").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
            mockMvc.perform(admin(post("$PATH/1/member-candidate-dismissals").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    private fun stubImport(answer: (ByteArray) -> AdminSalesLeadCsvImportResult) {
        Mockito.`when`(adminSalesLeadService.importCsv(Mockito.eq(ADMIN_ID), Mockito.any(ByteArray::class.java) ?: ByteArray(0)))
            .thenAnswer { invocation -> answer(invocation.getArgument(1)) }
    }

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/sales-leads"
        const val CSV_PATH = "$PATH/csv-import"
        const val ADMIN_ID = 7L
    }
}
