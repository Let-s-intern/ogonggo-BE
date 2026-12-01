package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.time.LocalDate

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin-sales-lead-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminSalesLeadServicePersistenceTest @Autowired constructor(
    private val service: AdminSalesLeadService,
    private val jdbcTemplate: JdbcTemplate,
) {

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_lead_activity")
        jdbcTemplate.update("delete from sales_lead")
    }

    @Test
    fun `CSV는 이미 있는 연락처와 파일 앞 행과 같은 연락처를 대소문자 없이 건너뛰고 나머지와 기록을 넣는다`() {
        // given
        service.createSalesLead(fields("클래스101", contact = "hanul@class101.net"))
        val csv = """
            회사명,이름,연락처,컨택일,컨택 기록
            클래스101,김하늘,HANUL@class101.net,2025-11-20,이미 있는 연락처
            와디즈,이도윤,doyoon@wadiz.com,2025-11-14,소개서 요청함
            와디즈,이도윤,Doyoon@Wadiz.com,2025-11-18,파일 안 중복
            하이퍼앰,,,,
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminSalesLeadCsvImportResult(createdCount = 2, skippedCount = 2), result)
        val leads = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items
        assertEquals(listOf("하이퍼앰", "와디즈", "클래스101"), leads.map { it.companyName })
        val wadiz = service.getSalesLead(leads[1].id)
        assertEquals(listOf("소개서 요청함"), wadiz.activities.map { it.content })
        assertEquals(LocalDate.of(2025, 11, 14), wadiz.summary.lastContactedDate)
    }

    @Test
    fun `CSV에 잘못된 행이 있으면 아무것도 넣지 않고 file 오류로 모든 문제를 알린다`() {
        // given
        val csv = "회사명,단계\n클래스101,발굴\n와디즈,계약\n,보류\n"

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) { service.importCsv(csv.toByteArray()) }

        // then
        assertEquals("file", exception.fieldName)
        assertTrue(exception.reason.startsWith("3행 단계: '계약'"), exception.reason)
        assertTrue(exception.reason.contains("4행 회사명: 비어 있습니다."), exception.reason)
        assertEquals(0, service.getStageCounts().total)
    }

    @Test
    fun `리드를 통째로 바꾸면 보내지 않은 선택 값은 지워진다`() {
        // given
        val salesLeadId = service.createSalesLead(fields("클래스101", contact = "hanul@class101.net", nextAction = "미팅"))

        // when
        service.replaceSalesLead(salesLeadId, fields("클래스101", stage = SalesLeadStage.ON_HOLD))

        // then
        val replaced = service.getSalesLead(salesLeadId).summary
        assertEquals(SalesLeadStage.ON_HOLD, replaced.stage)
        assertEquals(null, replaced.contact)
        assertEquals(null, replaced.nextAction)
    }

    @Test
    fun `다른 리드의 컨택 기록은 지울 수 없고 삭제한 리드는 찾을 수 없다`() {
        // given
        val owner = service.createSalesLead(fields("클래스101"))
        val other = service.createSalesLead(fields("와디즈"))
        val activity = service.createActivity(owner, SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 20), "통화"))

        // when
        val wrongLead = assertThrows(EntityNotFoundException::class.java) { service.deleteActivity(other, activity.id) }
        service.deleteSalesLead(owner)
        service.deleteSalesLead(owner)
        val deleted = assertThrows(EntityNotFoundException::class.java) { service.getSalesLead(owner) }

        // then
        assertEquals(SalesLeadErrorCode.SALES_LEAD_ACTIVITY_NOT_FOUND, wrongLead.errorCode)
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, deleted.errorCode)
    }

    @Test
    fun `컨택 기록을 고치면 날짜와 내용이 바뀌고 마지막 컨택일도 바뀐 날짜로 센다`() {
        // given
        val salesLeadId = service.createSalesLead(fields("클래스101"))
        val first = service.createActivity(salesLeadId, SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 14), "메일 발송"))
        service.createActivity(salesLeadId, SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 18), "통화"))

        // when
        val replaced = service.replaceActivity(salesLeadId, first.id, SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 25), "미팅 확정"))

        // then
        assertEquals(LocalDate.of(2025, 11, 25), replaced.contactedDate)
        assertEquals("미팅 확정", replaced.content)
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(listOf("미팅 확정", "통화"), detail.activities.map { it.content })
        assertEquals(LocalDate.of(2025, 11, 25), detail.summary.lastContactedDate)
    }

    @Test
    fun `다른 리드의 기록이나 삭제한 기록은 고칠 수 없다`() {
        // given
        val owner = service.createSalesLead(fields("클래스101"))
        val other = service.createSalesLead(fields("와디즈"))
        val activity = service.createActivity(owner, SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 20), "통화"))
        val dto = SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 21), "수정")

        // when
        val wrongLead = assertThrows(EntityNotFoundException::class.java) { service.replaceActivity(other, activity.id, dto) }
        service.deleteActivity(owner, activity.id)
        val deleted = assertThrows(EntityNotFoundException::class.java) { service.replaceActivity(owner, activity.id, dto) }

        // then
        assertEquals(SalesLeadErrorCode.SALES_LEAD_ACTIVITY_NOT_FOUND, wrongLead.errorCode)
        assertEquals(SalesLeadErrorCode.SALES_LEAD_ACTIVITY_NOT_FOUND, deleted.errorCode)
    }

    private fun fields(
        companyName: String,
        contact: String? = null,
        stage: SalesLeadStage = SalesLeadStage.DISCOVERED,
        nextAction: String? = null,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = "담당자",
        title = null,
        contactChannel = null,
        contact = contact,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        stage = stage,
        nextActionDate = null,
        nextAction = nextAction,
        memo = null,
    )
}
