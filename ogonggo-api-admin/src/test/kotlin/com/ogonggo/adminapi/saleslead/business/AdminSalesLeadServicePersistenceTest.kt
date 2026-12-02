package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.CompanyProfileAppender
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
import com.ogonggo.core.user.implement.dto.CompanyProfileAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.time.LocalDate
import java.time.LocalDateTime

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
    private val userAppender: UserAppender,
    private val companyProfileAppender: CompanyProfileAppender,
    private val jdbcTemplate: JdbcTemplate,
) {

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead_activity")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from company_profiles")
        jdbcTemplate.update("delete from users")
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
    fun `CSV는 이메일은 연락처와 같은 값으로 전화는 숫자만 견줘 이미 있거나 앞 행과 같으면 건너뛴다`() {
        // given
        service.createSalesLead(fields("클래스101", contact = "hanul@class101.net", phone = "010.1111.2222"))
        service.createSalesLead(fields("셀리맥스", email = "Sally@Sellymax.com"))
        val csv = """
            회사명,이메일,전화
            클래스101 다른 담당자,HANUL@class101.net,
            클래스101 같은 전화,,010-1111-2222
            셀리맥스 같은 이메일,sally@sellymax.com,
            와디즈,doyoon@wadiz.com,010 3333 4444
            와디즈 같은 전화,other@wadiz.com,01033334444
            에코마케팅,,
            비나우,,
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminSalesLeadCsvImportResult(createdCount = 3, skippedCount = 4), result)
        val companies = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.map { it.companyName }
        assertEquals(listOf("비나우", "에코마케팅", "와디즈", "셀리맥스", "클래스101"), companies)
    }

    @Test
    fun `CSV에 잘못된 행이 있으면 아무것도 넣지 않고 file 오류로 모든 문제를 알린다`() {
        // given
        val csv = "회사명,단계\n클래스101,시작 전\n와디즈,계약\n,보류\n"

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
    fun `이메일과 전화는 상세와 목록에 실리고 검색어로 찾으며 전체 교체에서 보내지 않으면 지워진다`() {
        // given
        val salesLeadId = service.createSalesLead(fields("클래스101", email = "hanul@class101.net", phone = "010-1111-2222"))
        service.createSalesLead(fields("와디즈"))

        // when
        val detail = service.getSalesLead(salesLeadId).summary
        val byEmail = service.getSalesLeads(SalesLeadManagementSearchCondition(keyword = "HANUL@class"), 0, 10).items
        val byPhone = service.getSalesLeads(SalesLeadManagementSearchCondition(keyword = "1111-2222"), 0, 10).items
        service.replaceSalesLead(salesLeadId, fields("클래스101"))
        val replaced = service.getSalesLead(salesLeadId).summary

        // then
        assertEquals("hanul@class101.net", detail.email)
        assertEquals("010-1111-2222", detail.phone)
        assertEquals(listOf(salesLeadId), byEmail.map { it.id })
        assertEquals(listOf(salesLeadId), byPhone.map { it.id })
        assertEquals(null, replaced.email)
        assertEquals(null, replaced.phone)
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

    @Test
    fun `회원 후보는 이메일·이름과 회사·도메인이면 사람 후보, 사업자등록번호만 같으면 회사 후보이고 탈퇴 회원은 보지 않는다`() {
        // given
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘", businessNumber = "1234567890")
        val withdrawn = companyMember("doyoon@wadiz.com", "와디즈", "이도윤")
        jdbcTemplate.update("update users set status = 'WITHDRAWN' where id = ?", withdrawn)
        val byEmail = service.createSalesLead(fields("클래스101", contact = "HANUL@class101.net"))
        val byNameAndCompany = service.createSalesLead(fields("(주)클래스101", name = "김하늘"))
        val byBusinessNumber = service.createSalesLead(fields("클래스일공일", businessNumber = "123-45-67890"))
        val none = service.createSalesLead(fields("와디즈", contact = "doyoon@wadiz.com"))

        // when
        val statuses = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.associate { it.id to it.memberStatus }
        val counts = service.getMemberCandidateCounts()
        val filtered = service.getSalesLeads(SalesLeadManagementSearchCondition(memberStatus = SalesLeadMemberStatus.CANDIDATE), 0, 10)
        val detail = service.getSalesLead(byEmail)
        val companyDetail = service.getSalesLead(byBusinessNumber)

        // then
        assertEquals(
            mapOf(
                byEmail to SalesLeadMemberStatus.CANDIDATE,
                byNameAndCompany to SalesLeadMemberStatus.CANDIDATE,
                byBusinessNumber to SalesLeadMemberStatus.COMPANY_CANDIDATE,
                none to SalesLeadMemberStatus.NONE,
            ),
            statuses,
        )
        assertEquals(AdminSalesLeadMemberCandidateCountResult(candidate = 2, companyCandidate = 1), counts)
        assertEquals(listOf(byNameAndCompany, byEmail), filtered.items.map { it.id })
        assertEquals(2, filtered.totalElements)
        assertEquals(listOf(hanul), detail.memberCandidates.map { it.member.userId })
        assertEquals(
            listOf(SalesLeadMemberMatchReason.EMAIL, SalesLeadMemberMatchReason.EMAIL_DOMAIN),
            detail.memberCandidates.single().reasons,
        )
        assertEquals(listOf(hanul), companyDetail.companyCandidates.map { it.member.userId })
        assertTrue(companyDetail.memberCandidates.isEmpty())
    }

    @Test
    fun `회원을 연결하면 후보를 비우고, 끊으면 다시 후보가 되며, 후보 아님으로 두면 그 리드의 후보에서 빠진다`() {
        // given
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘")
        val other = companyMember("ceo@another.com", "다른회사", "박대표")
        val salesLeadId = service.createSalesLead(fields("클래스101", contact = "hanul@class101.net"))

        // when & then
        service.linkMember(salesLeadId, other)
        service.linkMember(salesLeadId, hanul)
        val linked = service.getSalesLead(salesLeadId)
        assertEquals(SalesLeadMemberStatus.LINKED, linked.summary.memberStatus)
        assertEquals(hanul, linked.linkedMember?.userId)
        assertTrue(linked.memberCandidates.isEmpty())
        assertEquals(AdminSalesLeadMemberCandidateCountResult(candidate = 0, companyCandidate = 0), service.getMemberCandidateCounts())

        service.unlinkMember(salesLeadId)
        service.unlinkMember(salesLeadId)
        assertEquals(SalesLeadMemberStatus.CANDIDATE, service.getSalesLead(salesLeadId).summary.memberStatus)

        service.dismissMemberCandidate(salesLeadId, hanul)
        service.dismissMemberCandidate(salesLeadId, hanul)
        val dismissed = service.getSalesLead(salesLeadId)
        assertEquals(SalesLeadMemberStatus.NONE, dismissed.summary.memberStatus)
        assertNull(dismissed.linkedMember)

        service.linkMember(salesLeadId, hanul)
        assertEquals(hanul, service.getSalesLead(salesLeadId).linkedMember?.userId)

        val missing = assertThrows(EntityNotFoundException::class.java) { service.linkMember(salesLeadId, 999_999) }
        assertEquals(UserErrorCode.USER_NOT_FOUND, missing.errorCode)
    }

    private fun companyMember(email: String, organizationName: String, managerName: String, businessNumber: String? = null): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", LocalDateTime.of(2026, 11, 1, 0, 0))).userId
        companyProfileAppender.append(
            CompanyProfileAppendDto(
                userId = userId,
                organizationName = organizationName,
                managerName = managerName,
                businessNumberType = businessNumber?.let { CompanyBusinessNumberType.BUSINESS_REGISTRATION },
                businessNumber = businessNumber,
            ),
        )
        return userId
    }

    private fun fields(
        companyName: String,
        contact: String? = null,
        email: String? = null,
        phone: String? = null,
        stage: SalesLeadStage = SalesLeadStage.DISCOVERED,
        nextAction: String? = null,
        name: String = "담당자",
        businessNumber: String? = null,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        contactChannel = null,
        contact = contact,
        email = email,
        phone = phone,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = businessNumber,
        stage = stage,
        nextActionDate = null,
        nextAction = nextAction,
        memo = null,
    )
}
