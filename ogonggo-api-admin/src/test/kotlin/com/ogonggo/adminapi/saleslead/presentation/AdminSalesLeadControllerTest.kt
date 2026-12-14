package com.ogonggo.adminapi.saleslead.presentation

import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadBulkDeleteResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadContactResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadContractResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvDuplicatePolicy
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCsvImportResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadCustomFieldsResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadPageResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadResult
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadSummary
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import java.time.LocalDate
import java.time.LocalDateTime
import org.hamcrest.Matchers.startsWith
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

    @Test
    fun `CSV 업로드는 file 파트의 바이트와 중복 정책(주지 않으면 SKIP)을 넘기고 건수와 건너뛴 행 번호를 돌려준다`() {
        // given
        val bytes = "회사명\n클래스101\n".toByteArray()
        val policies = mutableListOf<AdminSalesLeadCsvDuplicatePolicy>()
        stubImport { received, policy ->
            check(received.contentEquals(bytes)) { "업로드한 바이트가 아닙니다." }
            policies += policy
            AdminSalesLeadCsvImportResult(createdCount = 1, overwrittenCount = 2, skippedCount = 1, skippedRowNumbers = listOf(4))
        }
        val file = MockMultipartFile("file", "leads.csv", "text/csv", bytes)

        // when & then
        mockMvc.perform(admin(multipart(CSV_PATH).file(file)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.createdCount").value(1))
            .andExpect(jsonPath("$.data.overwrittenCount").value(2))
            .andExpect(jsonPath("$.data.skippedCount").value(1))
            .andExpect(jsonPath("$.data.skippedRowNumbers[0]").value(4))
        mockMvc.perform(admin(multipart(CSV_PATH).file(file).param("duplicatePolicy", "OVERWRITE")))
            .andExpect(status().isOk)
        mockMvc.perform(admin(multipart(CSV_PATH).file(file).param("duplicatePolicy", "MERGE")))
            .andExpect(status().isBadRequest)
        assertEquals(listOf(AdminSalesLeadCsvDuplicatePolicy.SKIP, AdminSalesLeadCsvDuplicatePolicy.OVERWRITE), policies)
    }

    @Test
    fun `CSV 파일이 없거나 비었거나 행이 잘못되면 400 BAD_REQUEST이고 message에 file 문제를 담는다`() {
        // given
        val invalid = "회사명,단계\n클래스101,계약\n".toByteArray()
        stubImport { _, _ -> throw InvalidRequestFieldException("file", "2행 단계: '계약'은(는) 쓸 수 없는 값입니다.") }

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
    fun `리드 추가는 회사명·담당자 이름이 필수이고 수정은 이름을 비울 수 있다`() {
        // given
        val missingName = """{"companyName": "클래스101"}"""

        // when & then
        listOf(missingName).forEach { body ->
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
    fun `추가·수정의 이메일은 이메일 형식, 전화는 20자 이하, 단계 옵션 식별자는 양수여야 하고 구분은 LEAD·CUSTOMER만 받는다`() {
        // given
        val invalidEmail = """{"companyName": "클래스101", "name": "김하늘", "email": "hanul"}"""
        val longPhone = """{"companyName": "클래스101", "name": "김하늘", "phone": "${"1".repeat(21)}"}"""
        val zeroStage = """{"companyName": "클래스101", "name": "김하늘", "stageOptionId": 0}"""
        val unknownKind = """{"companyName": "클래스101", "name": "김하늘", "kind": "PARTNER"}"""

        // when & then
        listOf(invalidEmail, longPhone, zeroStage, unknownKind).forEach { body ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        listOf(invalidEmail, longPhone).forEach { body ->
            mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
        }
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(longPhone)))
            .andExpect(jsonPath("$.message").value(startsWith("[phone] ")))
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    @Test
    fun `추가는 구분을 보내지 않으면 리드, 단계를 보내지 않으면 null로 넘긴다`() {
        // when
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""{"companyName": "클래스101", "name": "김하늘"}""")))

        // then
        Mockito.verify(adminSalesLeadService).createSalesLead(
            Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS,
            Mockito.eq(SalesLeadKind.LEAD) ?: SalesLeadKind.LEAD,
            Mockito.isNull(),
            Mockito.anyList() ?: emptyList(),
        )
    }

    @Test
    fun `추가·수정의 출처 옵션 식별자는 양수여야 한다`() {
        // given
        val body = """{"companyName": "클래스101", "name": "김하늘", "sourceOptionId": 0}"""

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    @Test
    fun `예전 클라이언트가 연락처·연락 수단을 보내도 400 없이 무시하고, 추가 연락수단을 보내지 않으면 그대로 두게 넘긴다`() {
        // given
        Mockito.`when`(adminSalesLeadService.getSalesLead(1L)).thenReturn(detail(source = null))
        val body = """{"companyName": "클래스101", "name": "김하늘", "contact": "linkedin.com/in/hanul", "contactChannelOptionId": -1}"""

        // when & then
        mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.contactChannel").doesNotExist())
            .andExpect(jsonPath("$.data.contact").doesNotExist())
        Mockito.verify(adminSalesLeadService).replaceSalesLead(
            Mockito.eq(1L),
            Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS,
            Mockito.isNull(),
        )
    }

    @Test
    fun `추가 연락수단은 순서대로 넘기고 값의 앞뒤 공백을 지우며 응답에 종류 id·이름과 값으로 준다`() {
        // given
        val received = mutableListOf<List<SalesLeadContactDto>?>()
        Mockito.doAnswer { invocation -> received += invocation.getArgument<List<SalesLeadContactDto>?>(2); null }
            .`when`(adminSalesLeadService)
            .replaceSalesLead(Mockito.eq(1L), Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS, Mockito.anyList())
        Mockito.`when`(adminSalesLeadService.getSalesLead(1L)).thenReturn(
            detail(source = null, additionalContacts = listOf(AdminSalesLeadContactResult(AdminSalesOptionRefResult(31L, "링크드인"), "hanul"))),
        )
        val body = """
            {"companyName": "클래스101", "additionalContacts": [
              {"channelOptionId": 32, "value": " kakao "}, {"channelOptionId": 31, "value": "hanul"}
            ]}
        """

        // when & then
        mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.additionalContacts[0].channel.id").value(31))
            .andExpect(jsonPath("$.data.additionalContacts[0].channel.name").value("링크드인"))
            .andExpect(jsonPath("$.data.additionalContacts[0].value").value("hanul"))
        assertEquals(listOf(listOf(SalesLeadContactDto(32L, "kakao"), SalesLeadContactDto(31L, "hanul"))), received)
    }

    @Test
    fun `여러 건 삭제는 식별자 목록을 넘기고 건수를 돌려주며 1개 이상 500개 이하의 양수여야 한다`() {
        // given
        Mockito.`when`(adminSalesLeadService.deleteSalesLeads(listOf(3L, 4L, 3L))).thenReturn(AdminSalesLeadBulkDeleteResult(1, 2))
        val invalid = listOf(
            """{"salesLeadIds": []}""",
            """{"salesLeadIds": [${(1..501).joinToString(",")}]}""",
            """{"salesLeadIds": [3, -1]}""",
            """{"salesLeadIds": [3, null]}""",
        )

        // when & then
        mockMvc.perform(admin(post("$PATH/deletions").contentType(MediaType.APPLICATION_JSON).content("""{"salesLeadIds": [3, 4, 3]}""")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(1))
            .andExpect(jsonPath("$.data.skippedCount").value(2))
        invalid.forEach { body ->
            mockMvc.perform(admin(post("$PATH/deletions").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verify(adminSalesLeadService).deleteSalesLeads(listOf(3L, 4L, 3L))
    }

    @Test
    fun `추가 연락수단은 20줄까지이고 종류가 없거나 값이 비거나 255자를 넘으면 400이다`() {
        // given
        val line = """{"channelOptionId": 31, "value": "a"}"""
        val bodies = listOf(
            """{"companyName": "클래스101", "name": "김하늘", "additionalContacts": [${List(21) { line }.joinToString(",")}]}""",
            """{"companyName": "클래스101", "name": "김하늘", "additionalContacts": [{"value": "a"}]}""",
            """{"companyName": "클래스101", "name": "김하늘", "additionalContacts": [{"channelOptionId": 31, "value": " "}]}""",
            """{"companyName": "클래스101", "name": "김하늘", "additionalContacts": [{"channelOptionId": 31, "value": "${"a".repeat(256)}"}]}""",
        )

        // when & then
        bodies.forEach { body ->
            mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    @Test
    fun `추가는 출처 옵션 식별자를 넘기고 상세는 출처를 id·이름으로 주며 연락 수단은 싣지 않는다`() {
        // given
        val received = mutableListOf<SalesLeadFieldsDto>()
        Mockito.`when`(
            adminSalesLeadService.createSalesLead(
                Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS,
                Mockito.eq(SalesLeadKind.LEAD) ?: SalesLeadKind.LEAD,
                Mockito.isNull(),
                Mockito.anyList() ?: emptyList(),
            ),
        ).thenAnswer { invocation -> received += invocation.getArgument<SalesLeadFieldsDto>(0); 3L }
        Mockito.`when`(adminSalesLeadService.getSalesLead(3L)).thenReturn(detail(source = SOURCE))
        val body = """{"companyName": "클래스101", "name": "김하늘", "sourceOptionId": 21, "contactChannelOptionId": 31}"""

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.source.id").value(21))
            .andExpect(jsonPath("$.data.source.name").value("콜드콜"))
            .andExpect(jsonPath("$.data.contactChannel").doesNotExist())
            .andExpect(jsonPath("$.data.stage.name").value("시작 전"))
        assertEquals(listOf(21L), received.map { it.sourceOptionId })
    }

    @Test
    fun `상세의 광고 계약은 경로·게시 기간·상품 수를 싣고 기간이 없으면 null이다`() {
        // given
        val paid = AdminSalesLeadContractResult(
            contractId = 7L,
            contractName = "유료 광고",
            recruitmentTitle = "유료 광고",
            status = AdvertisementContractStatus.APPROVED,
            source = AdvertisementContractSource.APPLICATION_FORM,
            budgetAmount = 1_000_000,
            paymentAmount = 900_000,
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 21),
            productCount = 2,
            registeredAt = REGISTERED_AT,
        )
        val posting = paid.copy(
            contractId = 8L,
            recruitmentTitle = "등록한 공고",
            status = AdvertisementContractStatus.REQUESTED,
            source = AdvertisementContractSource.COMPANY_POSTING,
            budgetAmount = null,
            paymentAmount = null,
            startDate = null,
            endDate = null,
            productCount = 0,
        )
        Mockito.`when`(adminSalesLeadService.getSalesLead(3L)).thenReturn(detail(source = null).copy(advertisementContracts = listOf(posting, paid)))

        // when & then
        mockMvc.perform(admin(get("$PATH/3")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.advertisementContracts[0].source").value("COMPANY_POSTING"))
            .andExpect(jsonPath("$.data.advertisementContracts[0].startDate").value(null as Any?))
            .andExpect(jsonPath("$.data.advertisementContracts[0].endDate").value(null as Any?))
            .andExpect(jsonPath("$.data.advertisementContracts[0].productCount").value(0))
            .andExpect(jsonPath("$.data.advertisementContracts[1].source").value("APPLICATION_FORM"))
            .andExpect(jsonPath("$.data.advertisementContracts[1].contractName").value("유료 광고"))
            .andExpect(jsonPath("$.data.advertisementContracts[1].startDate").value("2026-12-01"))
            .andExpect(jsonPath("$.data.advertisementContracts[1].endDate").value("2026-12-21"))
            .andExpect(jsonPath("$.data.advertisementContracts[1].productCount").value(2))
            .andExpect(jsonPath("$.data.advertisementContracts[1].paymentAmount").value(900_000))
    }

    @Test
    fun `목록은 출처를 id·이름으로 주고 연락 수단은 싣지 않는다`() {
        // given
        Mockito.`when`(
            adminSalesLeadService.getSalesLeads(
                Mockito.any(SalesLeadManagementSearchCondition::class.java) ?: SalesLeadManagementSearchCondition(),
                Mockito.anyInt(),
                Mockito.anyInt(),
            ),
        ).thenReturn(
            AdminSalesLeadPageResult(
                items = listOf(summary(source = SOURCE)),
                page = 0,
                size = 20,
                totalElements = 1,
                totalPages = 1,
            ),
        )

        // when & then
        mockMvc.perform(admin(get(PATH)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].source.id").value(21))
            .andExpect(jsonPath("$.data.items[0].source.name").value("콜드콜"))
            .andExpect(jsonPath("$.data.items[0].contactChannel").doesNotExist())
    }

    @Test
    fun `추가·수정에서 고를 수 없는 출처 옵션이면 400 SALES_OPTION_UNAVAILABLE이다`() {
        // given
        val unavailable = InvalidValueException(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE)
        Mockito.`when`(
            adminSalesLeadService.createSalesLead(
                Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS,
                Mockito.eq(SalesLeadKind.LEAD) ?: SalesLeadKind.LEAD,
                Mockito.isNull(),
                Mockito.anyList() ?: emptyList(),
            ),
        ).thenThrow(unavailable)
        Mockito.doThrow(unavailable).`when`(adminSalesLeadService)
            .replaceSalesLead(Mockito.eq(1L), Mockito.any(SalesLeadFieldsDto::class.java) ?: FIELDS, Mockito.isNull())
        val body = """{"companyName": "클래스101", "name": "김하늘", "sourceOptionId": 999999}"""

        // when & then
        mockMvc.perform(admin(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("SALES_OPTION_UNAVAILABLE"))
        mockMvc.perform(admin(put("$PATH/1").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("SALES_OPTION_UNAVAILABLE"))
    }

    @Test
    fun `단계 변경은 단계 옵션 식별자가 필수이고 양수여야 한다`() {
        // given
        val missingStage = """{"content": "메모"}"""
        val zeroStage = """{"stageOptionId": 0}"""
        val enumStage = """{"stage": "CONTACTED"}"""

        // when & then
        listOf(missingStage, zeroStage, enumStage).forEach { body ->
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
            admin(patch("$PATH/3/stage").contentType(MediaType.APPLICATION_JSON).content("""{"stageOptionId": 12, "content": " "}""")),
        )

        // then
        Mockito.verify(adminSalesLeadService).changeStage(3L, ADMIN_ID, 12L, null)
    }

    @Test
    fun `구분 바꾸기는 구분이 필수이고 LEAD·CUSTOMER만 받으며 로그인한 관리자를 넘긴다`() {
        // when & then
        listOf("{}", """{"kind": null}""", """{"kind": "PARTNER"}""").forEach { body ->
            mockMvc.perform(admin(patch("$PATH/1/kind").contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)

        mockMvc.perform(admin(patch("$PATH/3/kind").contentType(MediaType.APPLICATION_JSON).content("""{"kind": "CUSTOMER"}""")))
        Mockito.verify(adminSalesLeadService).changeKind(3L, ADMIN_ID, SalesLeadKind.CUSTOMER)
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

    @Test
    fun `사용자 속성 값 합치기는 null 을 지우기로 넘기고 합친 뒤의 값 전부를 준다`() {
        // given
        val received = mutableListOf<Map<String, Any?>>()
        Mockito.`when`(adminSalesLeadService.mergeCustomFields(Mockito.eq(3L), Mockito.anyMap())).thenAnswer { invocation ->
            received += invocation.getArgument<Map<String, Any?>>(1)
            AdminSalesLeadCustomFieldsResult(3L, mapOf("c_priority" to "o_high", "c_budget" to 1.5))
        }
        val body = """{"values": {"c_priority": "o_high", "c_budget": 1.5, "c_checked": null}}"""

        // when & then
        mockMvc.perform(admin(patch("$PATH/3/custom-fields").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.salesLeadId").value(3))
            .andExpect(jsonPath("$.data.customFields.c_priority").value("o_high"))
            .andExpect(jsonPath("$.data.customFields.c_budget").value(1.5))
        assertEquals(listOf(mapOf("c_priority" to "o_high", "c_budget" to 1.5, "c_checked" to null)), received)
    }

    @Test
    fun `사용자 속성 값 합치기는 values 가 객체가 아니거나 없으면 400 이고 식별자는 양수여야 한다`() {
        // when & then
        listOf(
            "$PATH/3/custom-fields" to "{}",
            "$PATH/3/custom-fields" to """{"values": ["c_priority"]}""",
            "$PATH/3/custom-fields" to """{"values": null}""",
            "$PATH/0/custom-fields" to """{"values": {}}""",
        ).forEach { (path, body) ->
            mockMvc.perform(admin(patch(path).contentType(MediaType.APPLICATION_JSON).content(body)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        }
        Mockito.verifyNoInteractions(adminSalesLeadService)
    }

    @Test
    fun `사용자 속성 값 합치기는 없는 리드면 404, 없는 속성이나 타입이 틀린 값이면 키를 담은 400 이다`() {
        // given
        Mockito.`when`(adminSalesLeadService.mergeCustomFields(Mockito.eq(9L), Mockito.anyMap()))
            .thenThrow(EntityNotFoundException(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND))
        Mockito.`when`(adminSalesLeadService.mergeCustomFields(Mockito.eq(3L), Mockito.anyMap()))
            .thenThrow(InvalidRequestFieldException("values.c_unknown", "표 문서에 없는 속성입니다."))
        Mockito.`when`(adminSalesLeadService.mergeCustomFields(Mockito.eq(4L), Mockito.anyMap()))
            .thenThrow(InvalidRequestFieldException("values.c_budget", "숫자 속성에 맞지 않는 값입니다. 유한한 수여야 합니다."))

        // when & then
        mockMvc.perform(admin(patch("$PATH/9/custom-fields").contentType(MediaType.APPLICATION_JSON).content("""{"values": {"c_priority": "o_high"}}""")))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("SALES_LEAD_NOT_FOUND"))
        mockMvc.perform(admin(patch("$PATH/3/custom-fields").contentType(MediaType.APPLICATION_JSON).content("""{"values": {"c_unknown": "값"}}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("[values.c_unknown] 표 문서에 없는 속성입니다."))
        mockMvc.perform(admin(patch("$PATH/4/custom-fields").contentType(MediaType.APPLICATION_JSON).content("""{"values": {"c_budget": "많음"}}""")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(startsWith("[values.c_budget]")))
    }

    @Test
    fun `상세는 사용자 속성 값을 customFields 로 준다`() {
        // given
        Mockito.`when`(adminSalesLeadService.getSalesLead(3L)).thenReturn(detail(null))

        // when & then
        mockMvc.perform(admin(get("$PATH/3")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.customFields.c_priority").value("o_high"))
            .andExpect(jsonPath("$.data.customFields.c_tags[0]").value("o_a"))
    }

    private fun summary(
        source: AdminSalesOptionRefResult?,
        additionalContacts: List<AdminSalesLeadContactResult> = emptyList(),
    ) = AdminSalesLeadSummary(
        id = 3L,
        kind = SalesLeadKind.LEAD,
        companyName = "클래스101",
        name = "김하늘",
        title = null,
        additionalContacts = additionalContacts,
        email = null,
        phone = null,
        source = source,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        stage = AdminSalesOptionRefResult(11L, "시작 전"),
        manager = null,
        memberStatus = SalesLeadMemberStatus.NONE,
        joined = false,
        latestActiveDeal = null,
        activeDealCount = 0,
        totalPaymentAmount = 0,
        lastContactedDate = null,
        nextScheduledNote = null,
        registeredAt = REGISTERED_AT,
        updatedAt = REGISTERED_AT,
    )

    private fun detail(
        source: AdminSalesOptionRefResult?,
        additionalContacts: List<AdminSalesLeadContactResult> = emptyList(),
    ) = AdminSalesLeadResult(
        summary = summary(source, additionalContacts),
        memo = null,
        customFields = mapOf("c_priority" to "o_high", "c_tags" to listOf("o_a")),
        timelineNotes = emptyList(),
        advertisementContracts = emptyList(),
        activeDeals = emptyList(),
        sameCompanyPeople = emptyList(),
        linkedMember = null,
        memberCandidates = emptyList(),
        companyCandidates = emptyList(),
    )

    private fun stubImport(answer: (ByteArray, AdminSalesLeadCsvDuplicatePolicy) -> AdminSalesLeadCsvImportResult) {
        Mockito.`when`(
            adminSalesLeadService.importCsv(
                Mockito.eq(ADMIN_ID),
                Mockito.any(ByteArray::class.java) ?: ByteArray(0),
                Mockito.any(AdminSalesLeadCsvDuplicatePolicy::class.java) ?: AdminSalesLeadCsvDuplicatePolicy.SKIP,
            ),
        ).thenAnswer { invocation -> answer(invocation.getArgument(1), invocation.getArgument(2)) }
    }

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(
            authentication(
                UsernamePasswordAuthenticationToken(ADMIN_ID, null, listOf(SimpleGrantedAuthority(ADMIN_AUTHORITY))),
            ),
        )

    private companion object {
        val FIELDS = SalesLeadFieldsDto(
            companyName = "클래스101",
            name = null,
            title = null,
            email = null,
            phone = null,
            sourceOptionId = null,
            categoryOptionId = null,
            websiteUrl = null,
            businessNumber = null,
            managerUserId = null,
            memo = null,
        )
        const val PATH = "/api/v1/admin/sales-leads"
        const val CSV_PATH = "$PATH/csv-import"
        const val ADMIN_ID = 7L
        val SOURCE = AdminSalesOptionRefResult(21L, "콜드콜")
        val REGISTERED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    }
}
