package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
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
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractCompanyPostingAppendDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractFormAppendDto
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductAppender
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductReader
import com.ogonggo.core.advertisementproduct.implement.dto.AdvertisementProductSaveDto
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.UserManager
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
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

    /** 회원은 지우지 않으므로 테스트마다 이메일 도메인을 나눠 회원 이메일이 겹치지 않게 한다. */
    private val domain = "b${System.nanoTime()}.kr"

    private val today: LocalDate get() = LocalDate.now(clock)

    private var notStarted: Long = 0
    private var contacted: Long = 0
    private var meeting: Long = 0

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from sales_option")
        jdbcTemplate.update("delete from sales_board_table")
        // 넣는 순서와 정렬 순서를 다르게 두어 칸이 정렬 순서를 따르는지 본다.
        meeting = stageOption("미팅·제안", 2)
        contacted = stageOption("컨택", 1)
        notStarted = stageOption("시작 전", 0, fixedFirst = true)
    }

    @Test
    fun `칸은 단계 옵션 순서(고정 첫 단계 맨 앞)이고 리드·고객사 모두 자기 단계 칸에 놓이며, 칸마다 건수와 계약 금액 합을 준다`() {
        // given
        val admin = adminMember()
        val coldMail = option("SOURCE", "콜드 메일", 0)
        val lead = salesLeadService.createSalesLead(
            fields("와디즈", "이도윤", email = "doyoon@$domain", sourceOptionId = coldMail),
            SalesLeadKind.LEAD,
            meeting,
        )
        val hanul = salesLeadService.createSalesLead(
            fields("클래스101", "김하늘", email = "hanul@$domain", managerUserId = admin),
            SalesLeadKind.CUSTOMER,
            null,
        )
        val yujin = salesLeadService.createSalesLead(fields("리프마케팅", "최유진"), SalesLeadKind.CUSTOMER, null)
        salesLeadService.changeStage(yujin, admin, meeting, null)
        val doyoonMember = companyMember("doyoon@$domain")
        val hanulMember = companyMember("hanul@$domain")
        salesLeadService.linkMember(lead, doyoonMember)
        salesLeadService.linkMember(hanul, hanulMember)
        contract(doyoonMember, AdvertisementContractStatus.NEGOTIATING, budgetAmount = 1_000_000)
        val hanulContract = contract(hanulMember, AdvertisementContractStatus.APPROVED, paymentAmount = 5_000_000, title = "중랑 광고")
        contract(hanulMember, AdvertisementContractStatus.REJECTED, paymentAmount = 9_000_000)
        addProduct(hanulContract, today.minusDays(10), today.minusDays(1))
        addProduct(hanulContract, today, today.plusDays(20))
        note(hanul, admin, SalesTimelineNoteType.RECORD, today.minusDays(3), "첫 통화")
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(1), "제안서 보내기")
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(2), "미팅")

        // when
        val board = service.getBoard(AdminSalesBoardSearchCondition())

        // then
        assertEquals(3, board.total)
        assertEquals(listOf(hanul, yujin, lead), board.cards.map { it.id })
        assertEquals(
            listOf(
                AdminSalesBoardColumnResult(notStarted, "시작 전", fixedFirst = true, count = 1, amount = 5_000_000),
                AdminSalesBoardColumnResult(contacted, "컨택", fixedFirst = false, count = 0, amount = 0),
                AdminSalesBoardColumnResult(meeting, "미팅·제안", fixedFirst = false, count = 2, amount = 1_000_000),
            ),
            board.columns,
        )

        val leadCard = board.cards.single { it.id == lead }
        assertEquals(SalesLeadKind.LEAD, leadCard.kind)
        assertEquals(AdminSalesOptionRefResult(meeting, "미팅·제안"), leadCard.stage)
        assertEquals(AdminSalesOptionRefResult(coldMail, "콜드 메일"), leadCard.source)
        assertEquals(1_000_000, leadCard.contract?.amount)
        assertEquals(false, leadCard.contract?.amountConfirmed)
        assertNull(leadCard.lastContactedDate)

        val hanulCard = board.cards.single { it.id == hanul }
        assertEquals(SalesLeadKind.CUSTOMER, hanulCard.kind)
        assertEquals(notStarted, hanulCard.stage.id)
        assertNull(hanulCard.source)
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

        val yujinCard = board.cards.single { it.id == yujin }
        assertEquals(today, yujinCard.stageEnteredDate)
        assertEquals(SalesTimelineNoteType.STAGE_CHANGE, yujinCard.latestNote?.type)
    }

    @Test
    fun `다가올 예정이 없으면 가장 최근에 지난 예정을 기한 지남으로 준다`() {
        // given
        val admin = adminMember()
        val hanul = salesLeadService.createSalesLead(fields("클래스101", "김하늘"), SalesLeadKind.CUSTOMER, null)
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(5), "오래된 예정")
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(2), "지난 예정")

        // when
        val card = service.getBoard(AdminSalesBoardSearchCondition()).cards.single()

        // then
        assertEquals("지난 예정", card.scheduledNote?.content)
        assertEquals(true, card.scheduledNote?.overdue)
    }

    @Test
    fun `필터는 칸·구분·첫 연락 수단·카테고리·담당자·검색어·분기로 거른다`() {
        // given
        val admin = adminMember()
        val coldCall = option("SOURCE", "콜드콜", 0)
        val linkedInDm = option("SOURCE", "링크드인 DM", 1)
        val agency = option("CATEGORY", "대행사", 0)
        val lead = salesLeadService.createSalesLead(
            fields("와디즈", "이하늘", sourceOptionId = coldCall, categoryOptionId = agency),
            SalesLeadKind.LEAD,
            null,
        )
        val hanul = salesLeadService.createSalesLead(
            fields("클래스101", "김하늘", sourceOptionId = linkedInDm, managerUserId = admin),
            SalesLeadKind.CUSTOMER,
            null,
        )
        val yujin = salesLeadService.createSalesLead(fields("리프마케팅", "최유진"), SalesLeadKind.CUSTOMER, meeting)
        note(yujin, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 2, 1), "재계약")

        // when & then
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(stageOptionId = meeting)))
        assertEquals(listOf(lead), ids(AdminSalesBoardSearchCondition(kind = SalesLeadKind.LEAD)))
        assertEquals(setOf(hanul, yujin), ids(AdminSalesBoardSearchCondition(kind = SalesLeadKind.CUSTOMER)).toSet())
        assertEquals(listOf(lead), ids(AdminSalesBoardSearchCondition(sourceOptionId = coldCall)))
        assertEquals(listOf(hanul), ids(AdminSalesBoardSearchCondition(sourceOptionId = linkedInDm, kind = SalesLeadKind.CUSTOMER)))
        assertEquals(emptyList<Long>(), ids(AdminSalesBoardSearchCondition(sourceOptionId = 999_999L)))
        assertEquals(listOf(lead), ids(AdminSalesBoardSearchCondition(categoryOptionId = agency)))
        assertEquals(listOf(hanul), ids(AdminSalesBoardSearchCondition(managerUserId = admin)))
        assertEquals(setOf(lead, hanul), ids(AdminSalesBoardSearchCondition(keyword = "하늘")).toSet())
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(keyword = "리프")))
        assertEquals(listOf(yujin), ids(AdminSalesBoardSearchCondition(quarter = AdminSalesBoardQuarter(2099, 1))))
        val thisQuarter = AdminSalesBoardQuarter(today.year, (today.monthValue - 1) / 3 + 1)
        assertEquals(3, ids(AdminSalesBoardSearchCondition(quarter = thisQuarter)).size)
    }

    @Test
    fun `리드 카드를 옮기면 단계만 바뀌고 구분은 리드로 남으며 옵션 이름으로 상태변경 메모가 남고, 같은 칸이면 그대로다`() {
        // given
        val admin = adminMember()
        val lead = salesLeadService.createSalesLead(fields("와디즈", "이도윤"), SalesLeadKind.LEAD, contacted)
        note(lead, admin, SalesTimelineNoteType.RECORD, today.minusDays(1), "콜드메일 회신")

        // when
        service.moveCard(lead, admin, meeting, "미팅 잡음")
        service.moveCard(lead, admin, meeting, null)

        // then
        val card = service.getCard(lead)
        assertEquals(SalesLeadKind.LEAD, card.kind)
        assertEquals(AdminSalesOptionRefResult(meeting, "미팅·제안"), card.stage)
        assertEquals(today, card.stageEnteredDate)
        assertEquals(1, card.recordCount)
        assertEquals("미팅 잡음", card.latestNote?.content)
        val notes = salesLeadService.getSalesLead(lead).timelineNotes.filter { it.type == SalesTimelineNoteType.STAGE_CHANGE }
        assertEquals(listOf("컨택" to "미팅·제안"), notes.map { it.fromStage to it.toStage })
        assertEquals(listOf(lead), service.getBoard(AdminSalesBoardSearchCondition()).cards.map { it.id })
    }

    @Test
    fun `고객사 카드도 같은 규칙으로 옮기고, 없는 단계 옵션이나 지운 행은 옮길 수 없다`() {
        // given
        val admin = adminMember()
        val hanul = salesLeadService.createSalesLead(fields("클래스101", "김하늘"), SalesLeadKind.CUSTOMER, null)

        // when
        service.moveCard(hanul, admin, contacted, "계약서 보냄")
        val unavailable = assertThrows(InvalidValueException::class.java) { service.moveCard(hanul, admin, 999_999, null) }
        salesLeadService.deleteSalesLead(hanul)
        val missing = assertThrows(EntityNotFoundException::class.java) { service.moveCard(hanul, admin, meeting, null) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE, unavailable.errorCode)
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, missing.errorCode)
        assertEquals(0, service.getBoard(AdminSalesBoardSearchCondition()).total)
    }

    @Test
    fun `캘린더는 기간 안의 모든 종류 메모와 기간과 겹치는 광고 기간을 준다`() {
        // given
        val admin = adminMember()
        val hanul = salesLeadService.createSalesLead(fields("클래스101", "김하늘", email = "hanul@$domain"), SalesLeadKind.CUSTOMER, null)
        val from = today.minusDays(7)
        val to = today.plusDays(7)
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.minusDays(1), "지난 예정")
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(3), "미팅")
        note(hanul, admin, SalesTimelineNoteType.SCHEDULED, today.plusDays(30), "기간 밖")
        note(hanul, admin, SalesTimelineNoteType.RECORD, today.minusDays(2), "통화함")
        salesLeadService.changeStage(hanul, admin, meeting, null)
        val hanulMember = companyMember("hanul@$domain")
        salesLeadService.linkMember(hanul, hanulMember)
        val contractId = contract(hanulMember, AdvertisementContractStatus.APPROVED, title = "중랑 광고")
        addProduct(contractId, today.minusDays(30), today.minusDays(8))
        addProduct(contractId, today.minusDays(10), today.minusDays(7))
        addProduct(contractId, today.plusDays(7), today.plusDays(40))
        val rejected = contract(hanulMember, AdvertisementContractStatus.REJECTED)
        addProduct(rejected, today, today.plusDays(1))

        // when
        val calendar = service.getCalendar(from, to, AdminSalesBoardSearchCondition())

        // then
        assertEquals(listOf("통화함", "지난 예정", null, "미팅"), calendar.notes.map { it.content })
        assertEquals(
            listOf(
                SalesTimelineNoteType.RECORD,
                SalesTimelineNoteType.SCHEDULED,
                SalesTimelineNoteType.STAGE_CHANGE,
                SalesTimelineNoteType.SCHEDULED,
            ),
            calendar.notes.map { it.type },
        )
        // 지난 날짜여도 기록은 기한 지남이 아니다. 기한은 예정에만 있다.
        assertEquals(listOf(false, true, false, false), calendar.notes.map { it.overdue })
        assertEquals("시작 전" to "미팅·제안", calendar.notes[2].fromStage to calendar.notes[2].toStage)
        val ref = AdminSalesBoardCardRefResult(hanul, SalesLeadKind.CUSTOMER, "클래스101", "김하늘", AdminSalesOptionRefResult(meeting, "미팅·제안"))
        assertTrue(calendar.notes.all { it.card == ref })
        assertEquals(
            listOf(today.minusDays(10) to today.minusDays(7), today.plusDays(7) to today.plusDays(40)),
            calendar.advertisementPeriods.map { it.startDate to it.endDate },
        )
        assertTrue(calendar.advertisementPeriods.all { it.recruitmentTitle == "중랑 광고" && it.card == ref })
        assertFalse(service.getCalendar(from, to, AdminSalesBoardSearchCondition(keyword = "없는회사")).notes.isNotEmpty())
        assertTrue(service.getCalendar(from, to, AdminSalesBoardSearchCondition(kind = SalesLeadKind.LEAD)).notes.isEmpty())
    }

    @Test
    fun `카드의 대표 계약과 칸 금액은 유료 광고 신청만 보고, 캘린더 광고 기간은 채용공고 등록 계약도 싣는다`() {
        // given
        val postingMember = companyMember("seoyeon@$domain")
        val postingOnly = salesLeadService.createSalesLead(fields("뤼튼", "한서연"), SalesLeadKind.CUSTOMER, meeting)
        salesLeadService.linkMember(postingOnly, postingMember)
        val posting = postingContract(postingMember, "등록한 공고")
        addProduct(posting, today, today.plusDays(10))
        val paidMember = companyMember("jiho@$domain")
        val paid = salesLeadService.createSalesLead(fields("스파르타", "오지호"), SalesLeadKind.CUSTOMER, meeting)
        salesLeadService.linkMember(paid, paidMember)
        val paidContract = contract(paidMember, AdvertisementContractStatus.APPROVED, paymentAmount = 4_000_000, title = "유료 광고")
        postingContract(paidMember, "나중에 등록한 공고")

        // when
        val board = service.getBoard(AdminSalesBoardSearchCondition())
        val calendar = service.getCalendar(today, today.plusDays(7), AdminSalesBoardSearchCondition())

        // then
        assertNull(board.cards.single { it.id == postingOnly }.contract)
        val paidCard = checkNotNull(board.cards.single { it.id == paid }.contract)
        assertEquals(paidContract to AdvertisementContractSource.APPLICATION_FORM, paidCard.contractId to paidCard.source)
        assertEquals(4_000_000L, board.columns.single { it.stageOptionId == meeting }.amount)
        val period = calendar.advertisementPeriods.single()
        assertEquals(posting to postingOnly, period.contractId to period.card.id)
    }

    @Test
    fun `캘린더 기간은 to가 from보다 앞이거나 62일을 넘으면 400이다`() {
        val from = LocalDate.of(2026, 12, 1)

        assertEquals("to", calendarError(from, from.minusDays(1)))
        assertEquals("to", calendarError(from, from.plusDays(62)))
        service.getCalendar(from, from.plusDays(61), AdminSalesBoardSearchCondition())
    }

    @Test
    fun `표 문서는 저장한 적이 없으면 빈 문서이고, 저장하면 이름의 앞뒤 공백을 지워 다시 읽으며 다시 저장하면 통째로 바뀐다`() {
        // given
        val empty = service.getTable()
        val priority = SalesBoardTableProperty(
            "c_priority",
            " 우선순위 ",
            SalesBoardTablePropertyType.SELECT,
            listOf(SalesBoardTablePropertyOption("o_high", "높음 ")),
        )
        val view = mapOf("order" to listOf("c_priority"), "filters" to listOf(mapOf("id" to "f_1", "key" to "c_priority", "operator" to "isEmpty")))

        // when
        service.replaceTable(listOf(priority), view)
        val saved = service.getTable()
        service.replaceTable(emptyList(), emptyMap())

        // then
        assertEquals(AdminSalesBoardTableResult(emptyList(), emptyMap()), empty)
        assertEquals("우선순위", saved.properties.single().name)
        assertEquals("높음", saved.properties.single().options.single().name)
        assertEquals(view, saved.view)
        assertEquals(AdminSalesBoardTableResult(emptyList(), emptyMap()), service.getTable())
    }

    @Test
    fun `표 문서 규칙을 어기면 칸 이름을 담은 400 이고 저장한 문서는 그대로다`() {
        // given
        val property = SalesBoardTableProperty("c_a", "속성", SalesBoardTablePropertyType.TEXT, emptyList())
        service.replaceTable(listOf(property), emptyMap())

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) {
            service.replaceTable(listOf(property, property.copy(name = "다른 속성")), emptyMap())
        }

        // then
        assertEquals("properties[1].id", exception.fieldName)
        assertEquals(listOf(property), service.getTable().properties)
    }

    @Test
    fun `카드는 사용자 속성 값을 customFields 로 주고 값이 없는 카드는 빈 객체이며 옮긴 뒤의 카드도 같다`() {
        // given
        service.replaceTable(
            listOf(
                SalesBoardTableProperty(
                    "c_priority",
                    "우선순위",
                    SalesBoardTablePropertyType.SELECT,
                    listOf(SalesBoardTablePropertyOption("o_high", "높음")),
                ),
                SalesBoardTableProperty("c_checked", "예산 확인", SalesBoardTablePropertyType.CHECKBOX, emptyList()),
            ),
            emptyMap(),
        )
        val admin = adminMember()
        val withValues = salesLeadService.createSalesLead(fields("클래스101", "김하늘"), SalesLeadKind.LEAD, null)
        val withoutValues = salesLeadService.createSalesLead(fields("와디즈", "이도윤"), SalesLeadKind.CUSTOMER, null)
        salesLeadService.mergeCustomFields(withValues, mapOf("c_priority" to "o_high", "c_checked" to true))

        // when
        val cards = service.getBoard(AdminSalesBoardSearchCondition()).cards.associateBy { it.id }
        service.moveCard(withValues, admin, contacted, null)
        val moved = service.getCard(withValues)

        // then
        assertEquals(mapOf("c_priority" to "o_high", "c_checked" to true), cards.getValue(withValues).customFields)
        assertEquals(emptyMap<String, Any>(), cards.getValue(withoutValues).customFields)
        assertEquals(mapOf("c_priority" to "o_high", "c_checked" to true), moved.customFields)
    }

    private fun calendarError(from: LocalDate, to: LocalDate): String =
        assertThrows(InvalidRequestFieldException::class.java) {
            service.getCalendar(from, to, AdminSalesBoardSearchCondition())
        }.fieldName

    private fun ids(condition: AdminSalesBoardSearchCondition): List<Long> = service.getBoard(condition).cards.map { it.id }

    private fun note(salesLeadId: Long, admin: Long, type: SalesTimelineNoteType, date: LocalDate, content: String) =
        noteService.createNote(salesLeadId, admin, AdminSalesTimelineNoteCommand(type, date, emptySet(), content))

    /** 세일즈 옵션은 시작 값 SQL로 들어가므로 테스트도 SQL로 넣는다. 고정 첫 단계는 API로 만들 수 없다. */
    private fun stageOption(name: String, sortOrder: Int, fixedFirst: Boolean = false): Long =
        option("STAGE", name, sortOrder, fixedFirst)

    /** 세일즈 옵션은 시작 값 SQL로 들어가므로 테스트도 SQL로 넣는다. */
    private fun option(kind: String, name: String, sortOrder: Int, fixedFirst: Boolean = false): Long {
        jdbcTemplate.update(
            "insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at) " +
                "values (?, ?, ?, ?, current_timestamp, current_timestamp)",
            kind,
            name,
            sortOrder,
            fixedFirst,
        )
        return checkNotNull(jdbcTemplate.queryForObject("select max(id) from sales_option", Long::class.java))
    }

    /** 연결 회원이 광고 신청 폼으로 낸 계약. */
    private fun contract(
        userId: Long,
        status: AdvertisementContractStatus,
        paymentAmount: Int? = null,
        budgetAmount: Int? = null,
        title: String = "광고",
    ): Long {
        val contractId = contractAppender.appendFromForm(
            AdvertisementContractFormAppendDto(
                userId = userId,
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
                email = "manager@$domain",
                phoneNumber = "010-1234-5678",
                invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE,
                creativeMethod = AdvertisementContractCreativeMethod.REQUEST_PRODUCTION,
            ),
        )
        if (status != AdvertisementContractStatus.REQUESTED) contractManager.changeStatus(contractReader.read(contractId), status)
        if (paymentAmount != null) contractManager.changePayment(contractReader.read(contractId), paymentAmount, paid = false, paidDate = null)
        return contractId
    }

    /** 비즈니스 회원이 공고를 등록하면 생기는 계약(신청 상태). 계약은 지우지 않아 공고 식별자를 테스트마다 다르게 둔다. */
    private fun postingContract(userId: Long, title: String): Long = contractAppender.appendForCompanyPosting(
        AdvertisementContractCompanyPostingAppendDto(
            userId = userId,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            targetId = System.nanoTime(),
            companyName = "샘플기업",
            recruitmentTitle = title,
            recruitmentDeadline = null,
        ),
    )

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

    private fun companyMember(email: String): Long =
        userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", JOINED_AT)).userId

    private fun adminMember(): Long {
        val userId = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(userId, UserRole.ADMIN)
        return userId
    }

    private fun fields(
        companyName: String,
        name: String,
        email: String? = null,
        sourceOptionId: Long? = null,
        managerUserId: Long? = null,
        categoryOptionId: Long? = null,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        email = email,
        phone = null,
        sourceOptionId = sourceOptionId,
        categoryOptionId = categoryOptionId,
        websiteUrl = null,
        businessNumber = null,
        managerUserId = managerUserId,
        memo = null,
    )

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
