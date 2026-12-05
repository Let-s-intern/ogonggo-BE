package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.adminapi.customer.business.AdminCustomerService
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractCreativeMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractInvoiceMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractProductPeriod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPurpose
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractAppender
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractFormAppendDto
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductAppender
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductReader
import com.ogonggo.core.advertisementproduct.implement.dto.AdvertisementProductSaveDto
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.UserManager
import com.ogonggo.core.user.implement.dto.UserAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
        "spring.datasource.url=jdbc:h2:mem:admin-sales-board-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminSalesBoardServicePersistenceTest @Autowired constructor(
    private val service: AdminSalesBoardService,
    private val salesLeadService: AdminSalesLeadService,
    private val customerService: AdminCustomerService,
    private val noteService: AdminSalesTimelineNoteService,
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val contractAppender: AdvertisementContractAppender,
    private val contractReader: AdvertisementContractReader,
    private val contractManager: AdvertisementContractManager,
    private val productAppender: AdvertisementProductAppender,
    private val productReader: AdvertisementProductReader,
    private val jdbcTemplate: JdbcTemplate,
    private val clock: Clock,
) {

    /** 광고 계약은 지우지 않으므로 테스트마다 이메일 도메인을 나눠 다른 테스트의 계약을 보지 않는다. */
    private val domain = "b${System.nanoTime()}.kr"

    private val today: LocalDate get() = LocalDate.now(clock)

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from customer_member_link")
        jdbcTemplate.update("delete from customer")
    }

    @Test
    fun `보드는 리드를 컨택 시작 칸에 두고, 칸마다 건수와 계약 금액 합을 주며 마지막 컨택일 늦은 순이다`() {
        // given
        val admin = adminMember()
        val lead = salesLeadService.createSalesLead(leadFields("와디즈", "이도윤", email = "doyoon@$domain"), SalesLeadStage.MEETING)
        val hanul = customerService.createCustomer(customerFields("클래스101", "김하늘", email = "hanul@$domain", managerUserId = admin))
        val yujin = customerService.createCustomer(customerFields("리프마케팅", "최유진"))
        customerService.changeStage(yujin, admin, CustomerStage.AWAITING_CONTRACT, null)
        contract("doyoon@$domain", AdvertisementContractStatus.NEGOTIATING, budgetAmount = 1_000_000)
        val hanulContract = contract("hanul@$domain", AdvertisementContractStatus.APPROVED, paymentAmount = 5_000_000, title = "중랑 광고")
        contract("hanul@$domain", AdvertisementContractStatus.REJECTED, paymentAmount = 9_000_000)
        addProduct(hanulContract, today.minusDays(10), today.minusDays(1))
        addProduct(hanulContract, today, today.plusDays(20))
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.RECORD, today.minusDays(3), "첫 통화")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(1), "제안서 보내기")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(2), "미팅")

        // when
        val board = service.getBoard(AdminSalesBoardSearchCondition())

        // then
        assertEquals(3, board.total)
        assertEquals(listOf(hanul, yujin, lead), board.cards.map { it.id })
        assertEquals(CustomerStage.entries, board.columns.map { it.stage })
        val contactStarted = board.columns.single { it.stage == CustomerStage.CONTACT_STARTED }
        assertEquals(2 to 6_000_000L, contactStarted.count to contactStarted.amount)
        assertEquals(1, board.columns.single { it.stage == CustomerStage.AWAITING_CONTRACT }.count)

        val leadCard = board.cards.single { it.targetType == SalesTimelineNoteTargetType.SALES_LEAD }
        assertEquals(CustomerStage.CONTACT_STARTED, leadCard.stage)
        assertEquals(SalesLeadStage.MEETING, leadCard.leadStage)
        assertEquals(CustomerSource.COLD_EMAIL, leadCard.source)
        assertEquals(1_000_000, leadCard.contract?.amount)
        assertEquals(false, leadCard.contract?.amountConfirmed)
        assertNull(leadCard.lastContactedDate)

        val hanulCard = board.cards.single { it.id == hanul && it.targetType == SalesTimelineNoteTargetType.CUSTOMER }
        assertNull(hanulCard.leadStage)
        assertEquals(admin, hanulCard.manager?.userId)
        assertEquals(1, hanulCard.recordCount)
        assertEquals(today.plusDays(2), hanulCard.lastContactedDate)
        assertEquals("미팅", hanulCard.scheduledNote?.content)
        assertEquals(false, hanulCard.scheduledNote?.overdue)
        val contract = checkNotNull(hanulCard.contract)
        assertEquals("중랑 광고", contract.recruitmentTitle)
        assertEquals(AdvertisementContractSource.APPLICATION_FORM, contract.source)
        assertEquals(5_000_000 to true, contract.amount to contract.amountConfirmed)
        assertEquals(today.minusDays(10) to today.plusDays(20), contract.startDate to contract.endDate)
        assertEquals(2 to 1, contract.productCount to contract.endedProductCount)

        val yujinCard = board.cards.single { it.id == yujin && it.targetType == SalesTimelineNoteTargetType.CUSTOMER }
        assertEquals(today, yujinCard.stageEnteredDate)
        assertEquals(SalesTimelineNoteType.STAGE_CHANGE, yujinCard.latestNote?.type)
    }

    @Test
    fun `다가올 예정이 없으면 가장 최근에 지난 예정을 기한 지남으로 준다`() {
        // given
        val admin = adminMember()
        val hanul = customerService.createCustomer(customerFields("클래스101", "김하늘"))
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(5), "오래된 예정")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(2), "지난 예정")

        // when
        val card = service.getBoard(AdminSalesBoardSearchCondition()).cards.single()

        // then
        assertEquals("지난 예정", card.scheduledNote?.content)
        assertEquals(true, card.scheduledNote?.overdue)
    }

    @Test
    fun `필터는 칸·종류·컨택 채널·담당자·검색어·분기로 거른다`() {
        // given
        val admin = adminMember()
        val lead = salesLeadService.createSalesLead(leadFields("와디즈", "이하늘", source = SalesLeadSource.COLD_CALL), SalesLeadStage.DISCOVERED)
        val hanul = customerService.createCustomer(
            customerFields("클래스101", "김하늘", source = CustomerSource.LINKEDIN_DM, managerUserId = admin),
        )
        val yujin = customerService.createCustomer(customerFields("리프마케팅", "최유진"))
        customerService.changeStage(yujin, admin, CustomerStage.IN_BUSINESS, null)
        note(SalesTimelineNoteTargetType.CUSTOMER, yujin, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 2, 1), "재계약")

        // when & then
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(stage = CustomerStage.IN_BUSINESS)))
        assertEquals(listOf(lead), ids(AdminSalesBoardSearchCondition(targetType = SalesTimelineNoteTargetType.SALES_LEAD)))
        assertEquals(listOf(lead), ids(AdminSalesBoardSearchCondition(source = CustomerSource.COLD_CALL)))
        assertEquals(listOf(hanul), ids(AdminSalesBoardSearchCondition(managerUserId = admin)))
        assertEquals(setOf(lead, hanul), ids(AdminSalesBoardSearchCondition(keyword = "하늘")).toSet())
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(keyword = "리프")))
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(quarter = AdminSalesBoardQuarter(2099, 1))))
        val thisQuarter = AdminSalesBoardQuarter(today.year, (today.monthValue - 1) / 3 + 1)
        assertEquals(3, ids(AdminSalesBoardSearchCondition(quarter = thisQuarter)).size)
    }

    @Test
    fun `고객사 카드를 옮기면 단계를 바꾸고 상태변경 메모를 남기며 같은 칸이면 그대로다`() {
        // given
        val admin = adminMember()
        val hanul = customerService.createCustomer(customerFields("클래스101", "김하늘"))

        // when
        val key = service.moveCard(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, CustomerStage.AWAITING_CONTRACT, "계약서 보냄")
        service.moveCard(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, CustomerStage.AWAITING_CONTRACT, null)

        // then
        assertEquals(AdminSalesBoardCardKey(SalesTimelineNoteTargetType.CUSTOMER, hanul), key)
        val card = service.getCard(key.targetType, key.id)
        assertEquals(CustomerStage.AWAITING_CONTRACT, card.stage)
        assertEquals("계약서 보냄", card.latestNote?.content)
        val notes = customerService.getCustomer(hanul).timelineNotes
        assertEquals(1, notes.size)
        assertEquals("CONTACT_STARTED" to "AWAITING_CONTRACT", notes.single().fromStage to notes.single().toStage)
    }

    @Test
    fun `리드 카드를 컨택 시작 칸에 두면 그대로고, 다른 칸으로 옮기면 고객사로 보내 그 단계로 바꾼다`() {
        // given
        val admin = adminMember()
        val lead = salesLeadService.createSalesLead(leadFields("와디즈", "이도윤", email = "doyoon@$domain"), SalesLeadStage.CONTACTED)
        note(SalesTimelineNoteTargetType.SALES_LEAD, lead, admin, SalesTimelineNoteType.RECORD, today.minusDays(1), "콜드메일 회신")

        // when
        val stay = service.moveCard(SalesTimelineNoteTargetType.SALES_LEAD, lead, admin, CustomerStage.CONTACT_STARTED, null)
        val moved = service.moveCard(SalesTimelineNoteTargetType.SALES_LEAD, lead, admin, CustomerStage.IN_DISCUSSION, "미팅 잡음")

        // then
        assertEquals(AdminSalesBoardCardKey(SalesTimelineNoteTargetType.SALES_LEAD, lead), stay)
        assertEquals(SalesTimelineNoteTargetType.CUSTOMER, moved.targetType)
        val board = service.getBoard(AdminSalesBoardSearchCondition())
        val card = board.cards.single()
        assertEquals(moved.id, card.id)
        assertEquals(SalesTimelineNoteTargetType.CUSTOMER, card.targetType)
        assertEquals(CustomerStage.IN_DISCUSSION, card.stage)
        assertNull(card.leadStage)
        assertEquals(today, card.stageEnteredDate)
        assertEquals(1, card.recordCount)
        val missing = assertThrows(EntityNotFoundException::class.java) {
            service.moveCard(SalesTimelineNoteTargetType.SALES_LEAD, lead, admin, CustomerStage.CONTACT_STARTED, null)
        }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, missing.errorCode)
    }

    @Test
    fun `캘린더는 기간 안의 예정·상태변경 메모와 기간과 겹치는 광고 기간을 준다`() {
        // given
        val admin = adminMember()
        val hanul = customerService.createCustomer(customerFields("클래스101", "김하늘", email = "hanul@$domain"))
        val from = today.minusDays(7)
        val to = today.plusDays(7)
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(1), "지난 예정")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(3), "미팅")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(30), "기간 밖")
        note(SalesTimelineNoteTargetType.CUSTOMER, hanul, admin, SalesTimelineNoteType.RECORD, today.minusDays(2), "기록은 빠짐")
        customerService.changeStage(hanul, admin, CustomerStage.IN_BUSINESS, null)
        val contractId = contract("hanul@$domain", AdvertisementContractStatus.APPROVED, title = "중랑 광고")
        addProduct(contractId, today.minusDays(30), today.minusDays(8))
        addProduct(contractId, today.minusDays(10), today.minusDays(7))
        addProduct(contractId, today.plusDays(7), today.plusDays(40))
        val rejected = contract("hanul@$domain", AdvertisementContractStatus.REJECTED)
        addProduct(rejected, today, today.plusDays(1))

        // when
        val calendar = service.getCalendar(from, to, AdminSalesBoardSearchCondition())

        // then
        assertEquals(listOf("지난 예정", null, "미팅"), calendar.notes.map { it.content })
        assertEquals(listOf(true, false, false), calendar.notes.map { it.overdue })
        assertEquals(SalesTimelineNoteType.STAGE_CHANGE, calendar.notes[1].type)
        assertTrue(calendar.notes.all { it.card.id == hanul && it.card.stage == CustomerStage.IN_BUSINESS })
        assertEquals(
            listOf(today.minusDays(10) to today.minusDays(7), today.plusDays(7) to today.plusDays(40)),
            calendar.advertisementPeriods.map { it.startDate to it.endDate },
        )
        assertTrue(calendar.advertisementPeriods.all { it.recruitmentTitle == "중랑 광고" })
        assertFalse(service.getCalendar(from, to, AdminSalesBoardSearchCondition(keyword = "없는회사")).notes.isNotEmpty())
    }

    @Test
    fun `캘린더 기간은 to가 from보다 앞이거나 62일을 넘으면 400이다`() {
        val from = LocalDate.of(2026, 12, 1)

        assertEquals("to", calendarError(from, from.minusDays(1)))
        assertEquals("to", calendarError(from, from.plusDays(62)))
        service.getCalendar(from, from.plusDays(61), AdminSalesBoardSearchCondition())
    }

    private fun calendarError(from: LocalDate, to: LocalDate): String =
        assertThrows(InvalidRequestFieldException::class.java) {
            service.getCalendar(from, to, AdminSalesBoardSearchCondition())
        }.fieldName

    private fun ids(condition: AdminSalesBoardSearchCondition): List<Long> = service.getBoard(condition).cards.map { it.id }

    private fun note(
        targetType: SalesTimelineNoteTargetType,
        targetId: Long,
        admin: Long,
        type: SalesTimelineNoteType,
        date: LocalDate,
        content: String,
    ) = noteService.createNote(targetType, targetId, admin, AdminSalesTimelineNoteCommand(type, date, emptySet(), content))

    private fun contract(
        email: String,
        status: AdvertisementContractStatus,
        paymentAmount: Int? = null,
        budgetAmount: Int? = null,
        title: String = "광고",
    ): Long {
        val contractId = contractAppender.appendFromForm(
            AdvertisementContractFormAppendDto(
                userId = null,
                promotionTarget = AdvertisementContractPromotionTarget.JOB,
                companyName = "샘플기업",
                recruitmentTitle = title,
                recruitmentUrl = "https://example.com/recruit",
                recruitmentDeadline = LocalDate.of(2026, 12, 31),
                purpose = AdvertisementContractPurpose.FAST_APPLICANTS,
                budgetAmount = budgetAmount,
                categories = emptySet(),
                scheduleRequest = null,
                advertisementRequest = null,
                managerName = "담당자",
                email = email,
                phoneNumber = "010-1234-5678",
                invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE,
                creativeMethod = AdvertisementContractCreativeMethod.REQUEST_PRODUCTION,
            ),
        )
        if (status != AdvertisementContractStatus.REQUESTED) contractManager.changeStatus(contractReader.read(contractId), status)
        if (paymentAmount != null) contractManager.changePaymentAmount(contractReader.read(contractId), paymentAmount)
        return contractId
    }

    private fun addProduct(contractId: Long, startDate: LocalDate, endDate: LocalDate) {
        val productId = productAppender.append(
            AdvertisementProductSaveDto(category = AdvertisementProductCategory.BANNER, position = null, name = "배너", price = 300_000),
        )
        contractManager.addProduct(
            contractReader.read(contractId),
            productReader.read(productId),
            AdvertisementContractProductPeriod(startDate, endDate),
        )
    }

    private fun adminMember(): Long {
        val userId = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(userId, UserRole.ADMIN)
        return userId
    }

    private fun leadFields(
        companyName: String,
        name: String,
        email: String? = null,
        source: SalesLeadSource? = SalesLeadSource.COLD_EMAIL,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        contactChannel = email?.let { SalesLeadContactChannel.EMAIL },
        contact = email,
        source = source,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        managerUserId = null,
        memo = null,
    )

    private fun customerFields(
        companyName: String,
        name: String,
        email: String? = null,
        source: CustomerSource? = null,
        managerUserId: Long? = null,
    ): CustomerFieldsDto = CustomerFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        email = email,
        phone = null,
        source = source,
        category = null,
        managerUserId = managerUserId,
        memo = null,
    )

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
