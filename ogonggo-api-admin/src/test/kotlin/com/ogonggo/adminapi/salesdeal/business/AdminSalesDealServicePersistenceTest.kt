package com.ogonggo.adminapi.salesdeal.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.error.InvalidRequestFieldsException
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardSearchCondition
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardService
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteCommand
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteService
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractAppender
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractAdminAppendDto
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.salesdeal.implement.SalesDealTableManager
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.UserManager
import com.ogonggo.core.user.implement.dto.UserAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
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
        "spring.datasource.url=jdbc:h2:mem:admin-sales-deal-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminSalesDealServicePersistenceTest @Autowired constructor(
    private val service: AdminSalesDealService,
    private val salesLeadService: AdminSalesLeadService,
    private val noteService: AdminSalesTimelineNoteService,
    private val boardService: AdminSalesBoardService,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesDealTableManager: SalesDealTableManager,
    private val contractAppender: AdvertisementContractAppender,
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val jdbcTemplate: JdbcTemplate,
    private val clock: Clock,
) {

    private var admin: Long = 0
    private var classLead: Long = 0
    private var wadizLead: Long = 0

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_deal")
        jdbcTemplate.update("delete from sales_deal_option")
        jdbcTemplate.update("delete from sales_deal_table")
        jdbcTemplate.update("delete from sales_board_table")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from sales_option")
        jdbcTemplate.update("delete from users")
        jdbcTemplate.update(
            "insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at) " +
                "values ('STAGE', '시작 전', 0, true, current_timestamp, current_timestamp)",
        )
        admin = adminMember()
        classLead = salesLeadService.createSalesLead(lead("클래스101", "김하늘"), SalesLeadKind.LEAD, null)
        wadizLead = salesLeadService.createSalesLead(lead("와디즈", "이도윤"), SalesLeadKind.CUSTOMER, null)
    }

    @Test
    fun `딜을 만들면 맨 앞 단계로 만들고 그 리드 타임라인에 딜이 붙은 오늘 날짜의 만듦 메모를 남긴다`() {
        // when
        val dealId = service.createDeal(admin, create(paymentAmount = 500_000, customFields = mapOf("c_type" to "o_edu", "c_gone" to null)))

        // then
        val deal = service.getDeal(dealId)
        assertEquals("NOT_STARTED", deal.stageId)
        assertEquals(AdminSalesDealPaymentResult(500_000, false, null), deal.payment)
        assertEquals(mapOf("c_type" to "o_edu"), deal.customFields)
        assertEquals("클래스101" to SalesLeadKind.LEAD, deal.salesLead.companyName to deal.salesLead.kind)
        assertEquals("시작 전", deal.salesLead.stage.name)
        val note = notes(classLead).single()
        assertEquals(SalesTimelineNoteType.DEAL_CHANGE, note.noteType)
        assertEquals("딜 '취업 특강' 만듦", note.content)
        assertEquals(dealId to "취업 특강", note.salesDealId to note.salesDealName)
        assertEquals(LocalDate.now(clock) to admin, note.noteDate to note.authorUserId)
    }

    @Test
    fun `만들기는 단계·담당자·기간·사용자 속성을 검사해 처음 어긴 칸을 알리고, 칸이 맞으면 없는 리드를 404로 알린다`() {
        // given
        val notAdmin = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId

        // when & then
        assertEquals("stageId" to "GONE는 고를 수 없는 값입니다.", invalidCreate(create(stageId = "GONE", salesLeadId = 999_999)))
        assertEquals("managerUserId", invalidCreate(create(managerUserId = notAdmin)).first)
        assertEquals(
            "periodEndDate" to "기간 종료일은 시작일보다 앞일 수 없습니다.",
            invalidCreate(create(periodStartDate = LocalDate.of(2026, 7, 2), periodEndDate = LocalDate.of(2026, 7, 1))),
        )
        assertEquals("customFields.c_type", invalidCreate(create(customFields = mapOf("c_type" to "o_nope"))).first)
        assertEquals("customFields.c_unknown", invalidCreate(create(customFields = mapOf("c_unknown" to "값"))).first)
        val missingLead = assertThrows(EntityNotFoundException::class.java) { service.createDeal(admin, create(salesLeadId = 999_999)) }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, missingLead.errorCode)
        assertEquals(emptyList<AdminSalesDealResult>(), service.getDeals().deals)
    }

    @Test
    fun `고치기는 보낸 칸만 바꾸고 결제는 칸끼리 합치며, 바뀐 칸을 한 줄씩 적은 메모를 남긴다`() {
        // given
        val dealId = service.createDeal(admin, create(paymentAmount = 500_000, memo = "첫 메모"))

        // when
        service.updateDeal(
            admin,
            dealId,
            AdminSalesDealUpdateCommand(stageId = "DONE", memo = Sent(null), paid = true, paidDate = Sent(LocalDate.of(2026, 12, 9))),
        )
        service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(stageId = "DONE"))

        // then
        val deal = service.getDeal(dealId)
        assertEquals("DONE" to null, deal.stageId to deal.memo)
        assertEquals(AdminSalesDealPaymentResult(500_000, true, LocalDate.of(2026, 12, 9)), deal.payment)
        assertEquals(
            listOf(
                "딜 '취업 특강'\n단계: 시작 전 → 완료\n결제 완료: 체크\n결제일: 없음 → 2026-12-09\n메모: 첫 메모 → 없음",
                "딜 '취업 특강' 만듦",
            ),
            notes(classLead).map { it.content },
        )
    }

    @Test
    fun `리드를 옮기면 옛 리드와 새 리드 둘 다에 같은 메모를 남기고, 지운 리드로는 옮길 수 없다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val deletedLead = salesLeadService.createSalesLead(lead("지운 회사", "박"), SalesLeadKind.LEAD, null)
        salesLeadService.deleteSalesLead(deletedLead)

        // when
        service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(salesLeadId = wadizLead))

        // then
        val moved = "딜 '취업 특강' 리드: 클래스101 김하늘 → 와디즈 이도윤"
        assertEquals(moved, notes(classLead).first().content)
        assertEquals(listOf(moved), notes(wadizLead).map { it.content })
        assertEquals(wadizLead, service.getDeal(dealId).salesLeadId)
        val toDeleted = assertThrows(EntityNotFoundException::class.java) {
            service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(salesLeadId = deletedLead))
        }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, toDeleted.errorCode)
    }

    @Test
    fun `고치기도 단계와 합친 기간을 검사하고, 없는 딜은 404다`() {
        // given
        val dealId = service.createDeal(admin, create(periodStartDate = LocalDate.of(2026, 7, 1)))

        // when & then
        val reversed = assertThrows(InvalidRequestFieldException::class.java) {
            service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(periodEndDate = Sent(LocalDate.of(2026, 6, 30))))
        }
        assertEquals("periodEndDate", reversed.fieldName)
        val stage = assertThrows(InvalidRequestFieldException::class.java) {
            service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(stageId = "GONE"))
        }
        assertEquals("stageId", stage.fieldName)
        val missing = assertThrows(EntityNotFoundException::class.java) { service.updateDeal(admin, 999_999, AdminSalesDealUpdateCommand()) }
        assertEquals(SalesDealErrorCode.SALES_DEAL_NOT_FOUND, missing.errorCode)
    }

    @Test
    fun `사용자 속성을 합치면 바뀐 값을 선택지 이름으로 적은 메모를 남기고, 맞지 않는 값은 values 칸으로 알린다`() {
        // given
        typeTable()
        val dealId = service.createDeal(admin, create())

        // when
        val merged = service.mergeCustomFields(admin, dealId, mapOf("c_type" to "o_hire"))
        service.mergeCustomFields(admin, dealId, mapOf("c_type" to "o_hire"))

        // then
        assertEquals(AdminSalesDealCustomFieldsResult(dealId, mapOf("c_type" to "o_hire")), merged)
        assertEquals("딜 '취업 특강' 유형: 없음 → 채용 연계", notes(classLead).first().content)
        assertEquals(2, notes(classLead).size)
        val invalid = assertThrows(InvalidRequestFieldException::class.java) {
            service.mergeCustomFields(admin, dealId, mapOf("c_type" to "o_nope"))
        }
        assertEquals("values.c_type", invalid.fieldName)
    }

    @Test
    fun `지우면 지움 메모를 남기고 다시 지워도 메모 없이 성공하며, 여러 건 지우기는 없거나 지운 식별자를 건너뛴다`() {
        // given
        val first = service.createDeal(admin, create(name = "첫 딜"))
        val second = service.createDeal(admin, create(name = "둘째 딜"))
        val third = service.createDeal(admin, create(name = "셋째 딜"))

        // when
        service.deleteDeal(admin, first)
        service.deleteDeal(admin, first)
        val result = service.deleteDeals(admin, listOf(first, second, second, 999_999))

        // then
        assertEquals(AdminSalesDealBulkDeleteResult(deletedCount = 1, skippedCount = 2), result)
        assertEquals(listOf(third), service.getDeals().deals.map { it.id })
        assertEquals(
            listOf("딜 '둘째 딜' 지움", "딜 '첫 딜' 지움"),
            notes(classLead).map { it.content }.filter { it.orEmpty().endsWith("지움") },
        )
        val missing = assertThrows(EntityNotFoundException::class.java) { service.deleteDeal(admin, 999_999) }
        assertEquals(SalesDealErrorCode.SALES_DEAL_NOT_FOUND, missing.errorCode)
    }

    @Test
    fun `지운 리드에 붙은 딜은 목록에서 빠지고 고칠 수 없다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val kept = service.createDeal(admin, create(salesLeadId = wadizLead))
        salesLeadService.deleteSalesLead(classLead)

        // when & then
        assertEquals(listOf(kept), service.getDeals().deals.map { it.id })
        val update = assertThrows(EntityNotFoundException::class.java) {
            service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(name = "새 이름"))
        }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, update.errorCode)
    }

    @Test
    fun `단계 선택지는 처음에 시작 값 8개이고, 쓰는 딜이 있는 단계는 뺄 수 없으며 이름을 바꾸면 메모에 새 이름이 적힌다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val kept = service.getStages().filter { it.id in setOf("NOT_STARTED", "DONE") }

        // when
        val inUse = assertThrows(InvalidValueException::class.java) {
            service.replaceStages(service.getStages().filterNot { it.id == "NOT_STARTED" })
        }
        service.replaceStages(kept.map { if (it.id == "DONE") it.copy(name = " 끝 ") else it })
        service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(stageId = "DONE"))

        // then
        assertEquals(SalesDealErrorCode.SALES_DEAL_STAGE_IN_USE, inUse.errorCode)
        assertEquals(listOf(SalesDealStage("NOT_STARTED", "시작 전", false), SalesDealStage("DONE", "끝", false)), service.getStages())
        assertEquals("딜 '취업 특강' 단계: 시작 전 → 끝", notes(classLead).first().content)
        val invalid = assertThrows(InvalidRequestFieldException::class.java) { service.replaceStages(emptyList()) }
        assertEquals("stages", invalid.fieldName)
    }

    @Test
    fun `딜 표 문서는 저장한 적이 없으면 빈 문서이고, 리드 표 문서와 따로 저장한다`() {
        // given
        val empty = service.getTable()

        // when
        typeTable()
        service.replaceTable(service.getTable().properties.map { it.copy(name = " 유형 ") }, mapOf("order" to listOf("c_type")))

        // then
        assertEquals(emptyList<SalesBoardTableProperty>() to emptyMap<String, Any?>(), empty.properties to empty.view)
        assertEquals(listOf("유형"), service.getTable().properties.map { it.name })
        assertEquals(mapOf("order" to listOf("c_type")), service.getTable().view)
        assertEquals(0, jdbcTemplate.queryForObject("select count(*) from sales_board_table", Int::class.java))
        val invalid = assertThrows(InvalidRequestFieldException::class.java) {
            service.replaceTable(listOf(SalesBoardTableProperty("c_x", " ", SalesBoardTablePropertyType.TEXT, emptyList())), emptyMap())
        }
        assertEquals("properties[0].name", invalid.fieldName)
    }

    @Test
    fun `가져오기는 옛 딜 id가 이미 있거나 앞 행과 겹치는 행을 건너뛰고 나머지를 만들며 메모를 남기지 않는다`() {
        // given
        service.createDeal(admin, create(legacyId = "L1"))
        val notesBefore = notes(classLead).size

        // when
        val result = service.importDeals(
            listOf(
                create(name = "이미 있음", legacyId = "L1"),
                create(name = "새 딜", legacyId = "L2", salesLeadId = wadizLead),
                create(name = "파일 안 중복", legacyId = "L2"),
                create(name = "옛 id 없음"),
            ),
        )

        // then
        assertEquals(AdminSalesDealImportResult(createdCount = 2, skippedCount = 2, skippedLegacyIds = listOf("L1", "L2")), result)
        assertEquals(listOf("취업 특강", "새 딜", "옛 id 없음"), service.getDeals().deals.map { it.name })
        assertEquals(notesBefore, notes(classLead).size)
        assertEquals(emptyList<SalesTimelineNote>(), notes(wadizLead))
    }

    @Test
    fun `가져오기는 한 행이라도 틀리면 아무것도 만들지 않고 모든 문제를 행 순서대로 알린다`() {
        // given
        typeTable()
        salesLeadService.deleteSalesLead(wadizLead)

        // when
        val invalid = assertThrows(InvalidRequestFieldsException::class.java) {
            service.importDeals(
                listOf(
                    create(name = "맞는 행"),
                    create(stageId = "GONE", periodStartDate = LocalDate.of(2026, 7, 2), periodEndDate = LocalDate.of(2026, 7, 1)),
                    create(salesLeadId = wadizLead, customFields = mapOf("c_type" to "o_nope")),
                ),
            )
        }

        // then
        assertEquals(
            listOf("rows[1].stageId", "rows[1].periodEndDate", "rows[2].salesLeadId", "rows[2].customFields.c_type"),
            invalid.errors.map { it.first },
        )
        assertEquals("없는 리드·고객사입니다.", invalid.errors[2].second)
        assertEquals(emptyList<AdminSalesDealResult>(), service.getDeals().deals)
    }

    @Test
    fun `메모에 그 리드의 딜을 붙이면 그때 딜 이름도 남고, 보드 카드와 캘린더에도 실린다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val tomorrow = LocalDate.now(clock).plusDays(1)

        // when
        val note = noteService.createNote(classLead, admin, noteCommand(SalesTimelineNoteType.SCHEDULED, tomorrow, salesDealId = dealId))
        service.updateDeal(admin, dealId, AdminSalesDealUpdateCommand(name = "새 이름"))

        // then
        assertEquals(dealId to "취업 특강", note.salesDealId to note.salesDealName)
        val card = boardService.getCard(classLead)
        // 최근 상황은 날짜가 가장 늦은 메모라 내일의 예정 메모이고, 붙일 때의 딜 이름이 그대로다.
        assertEquals(dealId to "취업 특강", card.latestNote?.salesDealId to card.latestNote?.salesDealName)
        assertEquals(dealId to "취업 특강", card.scheduledNote?.salesDealId to card.scheduledNote?.salesDealName)
        val calendar = boardService.getCalendar(tomorrow, tomorrow, AdminSalesBoardSearchCondition()).notes.single()
        assertEquals(dealId to "취업 특강", calendar.salesDealId to calendar.salesDealName)
    }

    @Test
    fun `다른 리드의 딜이나 지운 딜은 붙일 수 없고, 고칠 때 딜을 보내지 않거나 같은 값이면 그대로이며 null 이면 뗀다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val otherDeal = service.createDeal(admin, create(salesLeadId = wadizLead))
        val note = noteService.createNote(classLead, admin, noteCommand(SalesTimelineNoteType.RECORD, null, salesDealId = dealId))
        service.deleteDeal(admin, dealId)

        // when
        val kept = noteService.replaceNote(classLead, note.id, noteCommand(SalesTimelineNoteType.RECORD, null, content = "고침"))
        val sameDeleted = noteService.replaceNote(classLead, note.id, noteCommand(SalesTimelineNoteType.RECORD, null, salesDealId = dealId, sent = true))
        val detached = noteService.replaceNote(classLead, note.id, noteCommand(SalesTimelineNoteType.RECORD, null, salesDealId = null, sent = true))

        // then
        assertEquals(dealId to "취업 특강", kept.salesDealId to kept.salesDealName)
        assertEquals(dealId, sameDeleted.salesDealId)
        assertEquals(null to null, detached.salesDealId to detached.salesDealName)
        listOf(otherDeal, dealId, 999_999L).forEach { salesDealId ->
            val invalid = assertThrows(InvalidRequestFieldException::class.java) {
                noteService.createNote(classLead, admin, noteCommand(SalesTimelineNoteType.RECORD, null, salesDealId = salesDealId))
            }
            assertEquals("salesDealId" to "이 리드의 딜이 아닙니다.", invalid.fieldName to invalid.reason)
        }
    }

    @Test
    fun `광고 계약을 연결하면 딜에 계약 요약을 싣고 메모를 남기며, 같은 계약 재연결은 그대로이고 해제도 메모를 남긴다`() {
        // given
        val dealId = service.createDeal(admin, create())
        val contractId = contract("배너 광고")

        // when
        service.linkAdvertisementContract(admin, dealId, contractId)
        service.linkAdvertisementContract(admin, dealId, contractId)

        // then
        assertEquals(
            AdminSalesDealContractResult(contractId, "클래스101", "배너 광고", AdvertisementContractStatus.APPROVED),
            service.getDeal(dealId).advertisementContract,
        )
        assertEquals(
            listOf("딜 '취업 특강' 광고 계약: 없음 → #$contractId 클래스101 · 배너 광고", "딜 '취업 특강' 만듦"),
            notes(classLead).map { it.content },
        )

        // when
        service.unlinkAdvertisementContract(admin, dealId)
        service.unlinkAdvertisementContract(admin, dealId)

        // then
        assertNull(service.getDeal(dealId).advertisementContract)
        assertEquals("딜 '취업 특강' 광고 계약: #$contractId 클래스101 · 배너 광고 → 없음", notes(classLead).first().content)
        assertEquals(3, notes(classLead).size)
    }

    @Test
    fun `다른 딜에 붙은 계약과 계약이 붙은 딜은 409, 없는 계약은 404이고, 지운 딜에 붙었던 계약은 다시 연결한다`() {
        // given
        val owner = service.createDeal(admin, create(name = "첫 딜"))
        val other = service.createDeal(admin, create(name = "둘째 딜", salesLeadId = wadizLead))
        val contractId = contract("배너 광고")
        val anotherContractId = contract("카카오 광고")
        service.linkAdvertisementContract(admin, owner, contractId)

        // when
        val linkedToOther = assertThrows(ConflictException::class.java) { service.linkAdvertisementContract(admin, other, contractId) }
        val alreadyLinked = assertThrows(ConflictException::class.java) {
            service.linkAdvertisementContract(admin, owner, anotherContractId)
        }
        val missing = assertThrows(EntityNotFoundException::class.java) { service.linkAdvertisementContract(admin, other, 999_999) }
        service.deleteDeal(admin, owner)
        service.linkAdvertisementContract(admin, other, contractId)

        // then
        assertEquals(SalesDealErrorCode.ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL, linkedToOther.errorCode)
        assertEquals(SalesDealErrorCode.SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED, alreadyLinked.errorCode)
        assertEquals(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_NOT_FOUND, missing.errorCode)
        assertEquals(contractId, service.getDeal(other).advertisementContract?.id)
    }

    @Test
    fun `딜 변경 메모는 사람이 만들거나 고치거나 지울 수 없다`() {
        // given
        service.createDeal(admin, create())
        val dealChange = notes(classLead).single()

        // when & then
        val create = assertThrows(InvalidRequestFieldException::class.java) {
            noteService.createNote(classLead, admin, noteCommand(SalesTimelineNoteType.DEAL_CHANGE, null))
        }
        val replace = assertThrows(InvalidRequestFieldException::class.java) {
            noteService.replaceNote(classLead, checkNotNull(dealChange.id), noteCommand(SalesTimelineNoteType.DEAL_CHANGE, null))
        }
        val delete = assertThrows(InvalidRequestFieldException::class.java) {
            noteService.deleteNote(classLead, checkNotNull(dealChange.id))
        }
        assertEquals("type" to "고를 수 없는 값입니다.", create.fieldName to create.reason)
        assertEquals("type" to "딜 변경 메모는 고칠 수 없습니다.", replace.fieldName to replace.reason)
        assertEquals("type" to "딜 변경 메모는 지울 수 없습니다.", delete.fieldName to delete.reason)
        assertEquals(1, notes(classLead).size)
    }

    private fun contract(title: String): Long = contractAppender.appendForAdmin(
        AdvertisementContractAdminAppendDto(
            userId = null,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            companyName = "클래스101",
            contractName = title,
            recruitmentTitle = title,
            recruitmentUrl = null,
            managerName = null,
            email = null,
            phoneNumber = null,
            paymentAmount = null,
        ),
    )

    private fun noteCommand(
        type: SalesTimelineNoteType,
        date: LocalDate?,
        content: String = "통화",
        salesDealId: Long? = null,
        sent: Boolean = salesDealId != null,
    ) = AdminSalesTimelineNoteCommand(type, date, emptySet(), content, salesDealId, sent)

    private fun invalidCreate(command: AdminSalesDealCreateCommand): Pair<String, String> =
        assertThrows(InvalidRequestFieldException::class.java) { service.createDeal(admin, command) }
            .let { it.fieldName to it.reason }

    private fun notes(salesLeadId: Long): List<SalesTimelineNote> = salesTimelineNoteReader.readAll(salesLeadId)

    private fun create(
        salesLeadId: Long = classLead,
        name: String = "취업 특강",
        stageId: String? = null,
        periodStartDate: LocalDate? = null,
        periodEndDate: LocalDate? = null,
        managerUserId: Long? = null,
        memo: String? = null,
        legacyId: String? = null,
        paymentAmount: Long? = null,
        customFields: Map<String, Any?> = emptyMap(),
    ): AdminSalesDealCreateCommand {
        if (customFields.isNotEmpty()) typeTable()
        return AdminSalesDealCreateCommand(
            salesLeadId = salesLeadId,
            name = name,
            stageId = stageId,
            periodStartDate = periodStartDate,
            periodEndDate = periodEndDate,
            managerUserId = managerUserId,
            memo = memo,
            legacyId = legacyId,
            paymentAmount = paymentAmount,
            paid = false,
            paidDate = null,
            customFields = customFields,
        )
    }

    private fun typeTable() {
        salesDealTableManager.replace(
            listOf(
                SalesBoardTableProperty(
                    "c_type",
                    "유형",
                    SalesBoardTablePropertyType.SELECT,
                    listOf(SalesBoardTablePropertyOption("o_edu", "취업 교육"), SalesBoardTablePropertyOption("o_hire", "채용 연계")),
                ),
            ),
            emptyMap(),
        ) { field, reason -> throw IllegalArgumentException("[$field] $reason") }
    }

    private fun lead(companyName: String, name: String) = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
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

    private fun adminMember(): Long {
        val userId = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(userId, UserRole.ADMIN)
        return userId
    }

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
