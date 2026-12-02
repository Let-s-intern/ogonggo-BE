package com.ogonggo.adminapi.customer.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.customer.business.AdminCustomerColleagueResult
import com.ogonggo.adminapi.customer.business.AdminCustomerCompanyPageResult
import com.ogonggo.adminapi.customer.business.AdminCustomerCompanySummary
import com.ogonggo.adminapi.customer.business.AdminCustomerCsvImportResult
import com.ogonggo.adminapi.customer.business.AdminCustomerFilterCountResult
import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.customer.domain.CustomerCompanySortType
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminCustomerController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminCustomerControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminCustomerService: AdminCustomerService

    @Test
    fun `고객사 추가·수정은 회사명과 이름이 필수이고 이메일은 이메일 형식이어야 한다`() {
        // given
        val missingName = """{"companyName": "클래스101"}"""
        val blankCompany = """{"companyName": " ", "name": "김하늘"}"""
        val invalidEmail = """{"companyName": "클래스101", "name": "김하늘", "email": "hanul"}"""

        // when & then
        listOf(missingName, blankCompany, invalidEmail).forEach { body ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminCustomerService)
    }

    @Test
    fun `회사 단위 목록은 조건과 정렬을 서비스에 넘기고 회사 한 줄의 값을 돌려준다`() {
        // given
        val received = mutableListOf<List<Any?>>()
        Mockito.`when`(
            adminCustomerService.getCompanies(
                Mockito.any(CustomerManagementSearchCondition::class.java) ?: CustomerManagementSearchCondition(),
                Mockito.any(CustomerCompanySortType::class.java) ?: CustomerCompanySortType.COMPANY_NAME,
                Mockito.anyInt(),
                Mockito.anyInt(),
            ),
        ).thenAnswer { invocation ->
            received += invocation.arguments.toList()
            AdminCustomerCompanyPageResult(
                items = listOf(
                    AdminCustomerCompanySummary(
                        companyKey = "클래스101",
                        companyName = "클래스101",
                        contactCount = 3,
                        joined = true,
                        activeDealCount = 1,
                        totalPaymentAmount = 5_840_000,
                        lastContactedDate = null,
                        contacts = listOf(AdminCustomerColleagueResult(id = 5, name = "김하늘", title = "팀장")),
                    ),
                ),
                page = 1,
                size = 10,
                totalElements = 11,
                totalPages = 2,
            )
        }

        // when & then
        mockMvc.perform(
            admin(
                get("$PATH/companies").param("page", "2").param("size", "10").param("keyword", "클래스")
                    .param("managerUserId", "7").param("joined", "true").param("hasActiveDeal", "false")
                    .param("sort", "TOTAL_PAYMENT_DESC"),
            ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].companyKey").value("클래스101"))
            .andExpect(jsonPath("$.data.items[0].contactCount").value(3))
            .andExpect(jsonPath("$.data.items[0].joined").value(true))
            .andExpect(jsonPath("$.data.items[0].activeDealCount").value(1))
            .andExpect(jsonPath("$.data.items[0].totalPaymentAmount").value(5_840_000))
            .andExpect(jsonPath("$.data.items[0].lastContactedDate").doesNotExist())
            .andExpect(jsonPath("$.data.items[0].contacts[0].name").value("김하늘"))
            .andExpect(jsonPath("$.data.pageInfo.pageNum").value(2))
            .andExpect(jsonPath("$.data.pageInfo.pageSize").value(10))
            .andExpect(jsonPath("$.data.pageInfo.totalElements").value(11))
        assertEquals(
            listOf(
                CustomerManagementSearchCondition(keyword = "클래스", managerUserId = 7, joined = true, hasActiveDeal = false),
                CustomerCompanySortType.TOTAL_PAYMENT_DESC,
                1,
                10,
            ),
            received.single(),
        )
    }

    @Test
    fun `회사 단위 목록의 기본 정렬은 회사명순이고 첫 페이지 20건이다`() {
        // given
        val received = mutableListOf<List<Any?>>()
        Mockito.`when`(
            adminCustomerService.getCompanies(
                Mockito.any(CustomerManagementSearchCondition::class.java) ?: CustomerManagementSearchCondition(),
                Mockito.any(CustomerCompanySortType::class.java) ?: CustomerCompanySortType.COMPANY_NAME,
                Mockito.anyInt(),
                Mockito.anyInt(),
            ),
        ).thenAnswer { invocation ->
            received += invocation.arguments.toList()
            AdminCustomerCompanyPageResult(items = emptyList(), page = 0, size = 20, totalElements = 0, totalPages = 0)
        }

        // when
        mockMvc.perform(admin(get("$PATH/companies").param("keyword", " ")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items").isEmpty)

        // then
        assertEquals(
            listOf<Any?>(CustomerManagementSearchCondition(), CustomerCompanySortType.COMPANY_NAME, 0, 20),
            received.single(),
        )
    }

    @Test
    fun `회사 단위 목록은 잘못된 page, size, sort, 담당자, 검색어 길이를 400으로 거절한다`() {
        // when & then
        listOf(
            mapOf("page" to "0"),
            mapOf("size" to "0"),
            mapOf("size" to "101"),
            mapOf("sort" to "LATEST"),
            mapOf("managerUserId" to "0"),
            mapOf("keyword" to "가".repeat(101)),
        ).forEach { params ->
            val request = get("$PATH/companies")
            params.forEach { (name, value) -> request.param(name, value) }
            mockMvc.perform(admin(request))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminCustomerService)
    }

    @Test
    fun `회사 단위 칩 숫자는 고정 경로로 맞고 담당자 상세 경로로 새지 않는다`() {
        // given
        Mockito.`when`(
            adminCustomerService.getCompanyFilterCounts(
                Mockito.any(CustomerManagementSearchCondition::class.java) ?: CustomerManagementSearchCondition(),
            ),
        ).thenReturn(AdminCustomerFilterCountResult(total = 9, joined = 4, notJoined = 5, activeDeal = 2))

        // when & then
        mockMvc.perform(admin(get("$PATH/companies/filter-counts")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(9))
            .andExpect(jsonPath("$.data.joined").value(4))
            .andExpect(jsonPath("$.data.notJoined").value(5))
            .andExpect(jsonPath("$.data.activeDeal").value(2))
        mockMvc.perform(admin(get("$PATH/companies/filter-counts").param("managerUserId", "-1")))
            .andExpect(status().isBadRequest)
        Mockito.verify(adminCustomerService, Mockito.never()).getCustomer(Mockito.anyLong())
    }

    @Test
    fun `회사 단위 목록과 칩 숫자는 인증 없이는 401이고 서비스를 부르지 않는다`() {
        // when & then
        listOf("$PATH/companies", "$PATH/companies/filter-counts").forEach { path ->
            mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized)
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        }
        Mockito.verifyNoInteractions(adminCustomerService)
    }

    @Test
    fun `회원 연결은 회원 식별자가 필수다`() {
        // when & then
        listOf("{}", """{"userId": 0}""").forEach { body ->
            mockMvc.perform(admin(put("$PATH/1/member-link").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        Mockito.verifyNoInteractions(adminCustomerService)
    }

    @Test
    fun `CSV 업로드는 file 파트의 바이트를 넘기고 건수를 돌려준다`() {
        // given
        val bytes = "회사명,이름\n클래스101,김하늘\n".toByteArray()
        stubImport { received ->
            check(received.contentEquals(bytes)) { "업로드한 바이트가 아닙니다." }
            AdminCustomerCsvImportResult(createdCount = 1, skippedCount = 2)
        }

        // when & then
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "customers.csv", "text/csv", bytes))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.createdCount").value(1))
            .andExpect(jsonPath("$.data.skippedCount").value(2))
    }

    @Test
    fun `CSV 파일이 없거나 비었거나 행이 잘못되면 400 BAD_REQUEST이고 message에 file 문제를 담는다`() {
        // given
        val invalid = "회사명,이름,이메일\n클래스101,김하늘,hanul\n".toByteArray()
        stubImport { throw InvalidRequestFieldException("file", "2행 이메일: 'hanul'은(는) 이메일 형식이 아닙니다.") }

        // when & then
        mockMvc.perform(admin(multipart(CSV_PATH)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "customers.csv", "text/csv", ByteArray(0)))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[file] 파일이 비어 있습니다."))
        mockMvc.perform(admin(multipart(CSV_PATH).file(MockMultipartFile("file", "customers.csv", "text/csv", invalid))))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[file] 2행 이메일: 'hanul'은(는) 이메일 형식이 아닙니다."))
    }

    @Test
    fun `CSV 업로드는 인증 없이는 401이고 서비스를 부르지 않는다`() {
        // when & then
        mockMvc.perform(multipart(CSV_PATH).file(MockMultipartFile("file", "customers.csv", "text/csv", "회사명,이름\n".toByteArray())))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        Mockito.verifyNoInteractions(adminCustomerService)
    }

    private fun stubImport(answer: (ByteArray) -> AdminCustomerCsvImportResult) {
        Mockito.`when`(adminCustomerService.importCsv(Mockito.any(ByteArray::class.java) ?: ByteArray(0)))
            .thenAnswer { invocation -> answer(invocation.getArgument(0)) }
    }

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        const val PATH = "/api/v1/admin/customers"
        const val CSV_PATH = "$PATH/csv-import"
        const val ADMIN_ID = 7L
    }
}
