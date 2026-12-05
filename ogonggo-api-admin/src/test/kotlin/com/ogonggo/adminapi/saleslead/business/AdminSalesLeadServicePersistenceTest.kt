package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteChannel
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.error.SalesTimelineNoteErrorCode
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.CompanyProfileAppender
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.UserManager
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
import com.ogonggo.core.user.implement.dto.CompanyProfileAppendDto
import com.ogonggo.core.user.implement.dto.UserAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Clock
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
    private val noteService: AdminSalesTimelineNoteService,
    private val customerService: AdminCustomerService,
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val companyProfileAppender: CompanyProfileAppender,
    private val jdbcTemplate: JdbcTemplate,
    private val clock: Clock,
) {

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from customer_member_link")
        jdbcTemplate.update("delete from customer")
        jdbcTemplate.update("delete from company_profiles")
        jdbcTemplate.update("delete from users")
    }

    @Test
    fun `CSV는 이미 있는 연락처와 파일 앞 행과 같은 연락처를 건너뛰고, 컨택 기록은 기록 메모로 다음 액션은 예정 메모로 넣는다`() {
        // given
        val admin = adminMember()
        service.createSalesLead(fields("클래스101", contact = "hanul@class101.net"), SalesLeadStage.DISCOVERED)
        val csv = """
            회사명,이름,연락처,컨택일,컨택 기록,다음 액션일,다음 액션
            클래스101,김하늘,HANUL@class101.net,2025-11-20,이미 있는 연락처,,
            와디즈,이도윤,doyoon@wadiz.com,2025-11-14,소개서 요청함,2099-01-05,
            와디즈,이도윤,Doyoon@Wadiz.com,2025-11-18,파일 안 중복,,
            하이퍼앰,,,,,,제안서 보내기
        """.trimIndent()

        // when
        val result = service.importCsv(admin, csv.toByteArray())

        // then
        assertEquals(AdminSalesLeadCsvImportResult(createdCount = 2, skippedCount = 2), result)
        val leads = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items
        assertEquals(listOf("하이퍼앰", "와디즈", "클래스101"), leads.map { it.companyName })
        val wadiz = service.getSalesLead(leads[1].id)
        assertEquals(
            listOf(SalesTimelineNoteType.SCHEDULED to "다음 액션", SalesTimelineNoteType.RECORD to "소개서 요청함"),
            wadiz.timelineNotes.map { it.type to it.content },
        )
        assertEquals(admin, wadiz.timelineNotes.first().author?.userId)
        assertEquals(LocalDate.of(2099, 1, 5), wadiz.summary.lastContactedDate)
        assertEquals(LocalDate.of(2099, 1, 5), wadiz.summary.nextScheduledNote?.date)
        val hyperam = service.getSalesLead(leads[0].id)
        assertTrue(hyperam.timelineNotes.isEmpty())
        assertEquals("다음 액션: 제안서 보내기", hyperam.memo)
    }

    @Test
    fun `CSV에 잘못된 행이 있으면 아무것도 넣지 않고 file 오류로 모든 문제를 알린다`() {
        // given
        val csv = "회사명,단계\n클래스101,발굴\n와디즈,계약\n,보류\n"

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) { service.importCsv(adminMember(), csv.toByteArray()) }

        // then
        assertEquals("file", exception.fieldName)
        assertTrue(exception.reason.startsWith("3행 단계: '계약'"), exception.reason)
        assertTrue(exception.reason.contains("4행 회사명: 비어 있습니다."), exception.reason)
        assertEquals(0, service.getStageCounts().total)
    }

    @Test
    fun `리드를 통째로 바꾸면 보내지 않은 선택 값은 지워지고 단계는 그대로이며, 담당자는 관리자여야 한다`() {
        // given
        val admin = adminMember()
        val salesLeadId = service.createSalesLead(
            fields("클래스101", contact = "hanul@class101.net", managerUserId = admin),
            SalesLeadStage.MEETING,
        )
        val companyMember = companyMember("hanul@class101.net", "클래스101", "김하늘")

        // when
        service.replaceSalesLead(salesLeadId, fields("클래스101"))
        val notAdmin = assertThrows(InvalidRequestFieldException::class.java) {
            service.replaceSalesLead(salesLeadId, fields("클래스101", managerUserId = companyMember))
        }

        // then
        val replaced = service.getSalesLead(salesLeadId).summary
        assertEquals(SalesLeadStage.MEETING, replaced.stage)
        assertNull(replaced.contact)
        assertNull(replaced.manager)
        assertEquals("managerUserId", notAdmin.fieldName)
    }

    @Test
    fun `단계를 바꾸면 오늘 날짜의 상태변경 메모가 남고, 같은 단계로 바꾸면 아무것도 남지 않는다`() {
        // given
        val admin = adminMember()
        val salesLeadId = service.createSalesLead(fields("클래스101"), SalesLeadStage.DISCOVERED)

        // when
        service.changeStage(salesLeadId, admin, SalesLeadStage.CONTACTED, "첫 메일 보냄")
        service.changeStage(salesLeadId, admin, SalesLeadStage.CONTACTED, "같은 단계")

        // then
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(SalesLeadStage.CONTACTED, detail.summary.stage)
        val note = detail.timelineNotes.single()
        assertEquals(SalesTimelineNoteType.STAGE_CHANGE, note.type)
        assertEquals("DISCOVERED" to "CONTACTED", note.fromStage to note.toStage)
        assertEquals("첫 메일 보냄", note.content)
        assertEquals(LocalDate.now(clock), note.date)
        assertEquals(admin, note.author?.userId)
        assertEquals(LocalDate.now(clock), detail.summary.lastContactedDate)
    }

    @Test
    fun `메모는 날짜 내림차순이고, 마지막 컨택일은 구분과 관계없이 가장 늦은 메모 날짜, 다음 예정은 오늘 이후 가장 이른 예정이다`() {
        // given
        val admin = adminMember()
        val salesLeadId = service.createSalesLead(fields("클래스101"), SalesLeadStage.DISCOVERED)
        val record = note(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 14), "메일 발송")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2025, 11, 20), "지난 예정")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 3, 1), "먼 예정")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 1, 10), "가까운 예정")

        // when
        val replaced = noteService.replaceNote(
            SalesTimelineNoteTargetType.SALES_LEAD,
            salesLeadId,
            record.id,
            AdminSalesTimelineNoteCommand(
                SalesTimelineNoteType.RECORD,
                LocalDate.of(2025, 11, 25),
                setOf(SalesTimelineNoteChannel.EMAIL, SalesTimelineNoteChannel.PHONE),
                "통화로 미팅 잡음",
            ),
        )

        // then
        assertEquals(listOf(SalesTimelineNoteChannel.PHONE, SalesTimelineNoteChannel.EMAIL), replaced.channels)
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(listOf("먼 예정", "가까운 예정", "통화로 미팅 잡음", "지난 예정"), detail.timelineNotes.map { it.content })
        assertEquals(LocalDate.of(2099, 3, 1), detail.summary.lastContactedDate)
        assertEquals("가까운 예정", detail.summary.nextScheduledNote?.content)
        val summary = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.single()
        assertEquals(detail.summary.nextScheduledNote, summary.nextScheduledNote)
    }

    @Test
    fun `메모 규칙 - 상태변경은 직접 못 쓰고, 기록·예정은 내용이, 예정은 날짜가 있어야 하며, 구분은 못 바꾼다`() {
        // given
        val admin = adminMember()
        val salesLeadId = service.createSalesLead(fields("클래스101"), SalesLeadStage.DISCOVERED)
        val record = note(salesLeadId, admin, SalesTimelineNoteType.RECORD, null, "날짜 없는 기록")

        // when
        val stageChange = invalidNote(salesLeadId, admin, SalesTimelineNoteType.STAGE_CHANGE, LocalDate.of(2025, 11, 1), "x")
        val noContent = invalidNote(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 1), null)
        val noDate = invalidNote(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, null, "예정")
        val changedType = assertThrows(InvalidRequestFieldException::class.java) {
            noteService.replaceNote(
                SalesTimelineNoteTargetType.SALES_LEAD,
                salesLeadId,
                record.id,
                AdminSalesTimelineNoteCommand(SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 1, 1), emptySet(), "예정"),
            )
        }

        // then
        assertEquals(LocalDate.now(clock), record.date)
        assertEquals(listOf("type", "content", "date", "type"), listOf(stageChange, noContent, noDate, changedType.fieldName))
    }

    @Test
    fun `다른 리드의 메모는 고치거나 지울 수 없고, 지운 메모는 고칠 수 없으며, 삭제는 반복해도 된다`() {
        // given
        val admin = adminMember()
        val owner = service.createSalesLead(fields("클래스101"), SalesLeadStage.DISCOVERED)
        val other = service.createSalesLead(fields("와디즈"), SalesLeadStage.DISCOVERED)
        val record = note(owner, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 20), "통화")
        val command = AdminSalesTimelineNoteCommand(SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 21), emptySet(), "수정")

        // when
        val wrongLead = assertThrows(EntityNotFoundException::class.java) {
            noteService.replaceNote(SalesTimelineNoteTargetType.SALES_LEAD, other, record.id, command)
        }
        val wrongLeadDelete = assertThrows(EntityNotFoundException::class.java) {
            noteService.deleteNote(SalesTimelineNoteTargetType.SALES_LEAD, other, record.id)
        }
        noteService.deleteNote(SalesTimelineNoteTargetType.SALES_LEAD, owner, record.id)
        noteService.deleteNote(SalesTimelineNoteTargetType.SALES_LEAD, owner, record.id)
        val deleted = assertThrows(EntityNotFoundException::class.java) {
            noteService.replaceNote(SalesTimelineNoteTargetType.SALES_LEAD, owner, record.id, command)
        }

        // then
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, wrongLead.errorCode)
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, wrongLeadDelete.errorCode)
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, deleted.errorCode)
        val detail = service.getSalesLead(owner)
        assertTrue(detail.timelineNotes.isEmpty())
        assertNull(detail.summary.lastContactedDate)
    }

    @Test
    fun `리드를 고객사로 보내면 값과 메모·회원 연결이 옮겨지고, 고객사는 컨택 시작이며, 리드는 더 찾을 수 없다`() {
        // given
        val admin = adminMember()
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘")
        val salesLeadId = service.createSalesLead(
            fields(
                "클래스101",
                contact = "hanul@class101.net",
                contactChannel = SalesLeadContactChannel.EMAIL,
                name = "김하늘",
                businessNumber = "123-45-67890",
                managerUserId = admin,
                memo = "예산 12월",
            ),
            SalesLeadStage.MEETING,
        )
        service.linkMember(salesLeadId, hanul)
        note(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 20), "제안서 보냄")

        // when
        val customerId = service.convertToCustomer(salesLeadId)

        // then
        val customer = customerService.getCustomer(customerId)
        assertEquals("클래스101", customer.summary.companyName)
        assertEquals("김하늘", customer.summary.name)
        assertEquals("hanul@class101.net", customer.summary.email)
        assertEquals(admin, customer.summary.manager?.userId)
        assertEquals(CustomerStage.CONTACT_STARTED, customer.summary.stage)
        assertEquals("예산 12월\n사업자등록번호: 123-45-67890", customer.memo)
        assertEquals(hanul, customer.linkedMember?.userId)
        assertEquals(listOf("제안서 보냄"), customer.timelineNotes.map { it.content })
        assertEquals(LocalDate.of(2025, 11, 20), customer.summary.lastContactedDate)

        val missing = assertThrows(EntityNotFoundException::class.java) { service.getSalesLead(salesLeadId) }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, missing.errorCode)
        assertThrows(EntityNotFoundException::class.java) { service.convertToCustomer(salesLeadId) }
        assertTrue(service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.isEmpty())
        assertEquals(0, service.getStageCounts().total)
    }

    @Test
    fun `삭제한 리드는 찾을 수 없고 삭제는 반복해도 된다`() {
        // given
        val salesLeadId = service.createSalesLead(fields("클래스101"), SalesLeadStage.DISCOVERED)

        // when
        service.deleteSalesLead(salesLeadId)
        service.deleteSalesLead(salesLeadId)
        val deleted = assertThrows(EntityNotFoundException::class.java) { service.getSalesLead(salesLeadId) }

        // then
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, deleted.errorCode)
    }

    @Test
    fun `회원 후보는 이메일·이름과 회사·도메인이면 사람 후보, 사업자등록번호만 같으면 회사 후보이고 탈퇴 회원은 보지 않는다`() {
        // given
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘", businessNumber = "1234567890")
        val withdrawn = companyMember("doyoon@wadiz.com", "와디즈", "이도윤")
        jdbcTemplate.update("update users set status = 'WITHDRAWN' where id = ?", withdrawn)
        val byEmail = service.createSalesLead(fields("클래스101", contact = "HANUL@class101.net"), SalesLeadStage.DISCOVERED)
        val byNameAndCompany = service.createSalesLead(fields("(주)클래스101", name = "김하늘"), SalesLeadStage.DISCOVERED)
        val byBusinessNumber = service.createSalesLead(fields("클래스일공일", businessNumber = "123-45-67890"), SalesLeadStage.DISCOVERED)
        val none = service.createSalesLead(fields("와디즈", contact = "doyoon@wadiz.com"), SalesLeadStage.DISCOVERED)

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
        val salesLeadId = service.createSalesLead(fields("클래스101", contact = "hanul@class101.net"), SalesLeadStage.DISCOVERED)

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

    private fun note(salesLeadId: Long, admin: Long, type: SalesTimelineNoteType, date: LocalDate?, content: String) =
        noteService.createNote(
            SalesTimelineNoteTargetType.SALES_LEAD,
            salesLeadId,
            admin,
            AdminSalesTimelineNoteCommand(type, date, emptySet(), content),
        )

    private fun invalidNote(salesLeadId: Long, admin: Long, type: SalesTimelineNoteType, date: LocalDate?, content: String?): String =
        assertThrows(InvalidRequestFieldException::class.java) {
            noteService.createNote(
                SalesTimelineNoteTargetType.SALES_LEAD,
                salesLeadId,
                admin,
                AdminSalesTimelineNoteCommand(type, date, emptySet(), content),
            )
        }.fieldName

    private fun adminMember(): Long {
        val userId = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(userId, UserRole.ADMIN)
        return userId
    }

    private fun companyMember(email: String, organizationName: String, managerName: String, businessNumber: String? = null): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", JOINED_AT)).userId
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
        contactChannel: SalesLeadContactChannel? = null,
        name: String = "담당자",
        businessNumber: String? = null,
        managerUserId: Long? = null,
        memo: String? = null,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        contactChannel = contactChannel,
        contact = contact,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = businessNumber,
        managerUserId = managerUserId,
        memo = memo,
    )

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
