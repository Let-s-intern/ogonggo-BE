package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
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
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.salesboardtable.implement.SalesBoardTableManager
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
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
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val companyProfileAppender: CompanyProfileAppender,
    private val contractAppender: AdvertisementContractAppender,
    private val contractReader: AdvertisementContractReader,
    private val contractManager: AdvertisementContractManager,
    private val productAppender: AdvertisementProductAppender,
    private val productReader: AdvertisementProductReader,
    private val jdbcTemplate: JdbcTemplate,
    private val salesBoardTableManager: SalesBoardTableManager,
    private val clock: Clock,
) {

    /** 광고 계약은 지우지 않으므로 테스트마다 이메일 도메인을 나눠 다른 테스트의 계약을 보지 않는다. */
    private val domain = "l${System.nanoTime()}.kr"

    private var notStarted: Long = 0
    private var contacted: Long = 0
    private var meeting: Long = 0

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead_contact")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from sales_option")
        jdbcTemplate.update("delete from sales_board_table")
        jdbcTemplate.update("delete from company_profiles")
        jdbcTemplate.update("delete from users")
        notStarted = option("STAGE", "시작 전", 0, fixedFirst = true)
        contacted = option("STAGE", "컨택", 1)
        meeting = option("STAGE", "미팅·제안", 2)
    }

    @Test
    fun `CSV는 정책을 주지 않으면 같은 사람이 이미 있거나 파일 앞 행과 같은 사람인 행을 건너뛰고, 컨택 기록은 기록 메모로 다음 액션은 예정 메모로 넣는다`() {
        // given
        val admin = adminMember()
        option("CONTACT_CHANNEL", "기타", 0)
        create(fields("(주)클래스101", name = "김하늘"))
        create(fields("리프마케팅", email = "Yujin@Leaf.kr"), kind = SalesLeadKind.CUSTOMER)
        val csv = """
            회사명,이름,연락처,이메일,구분,단계,컨택일,컨택 기록,다음 액션일,다음 액션
            클래스101,김하늘,HANUL@class101.net,,,,2025-11-20,이미 있는 연락처,,
            리프마케팅,최유진,,yujin@leaf.kr,고객사,,,,,
            와디즈,이도윤,,doyoon@wadiz.com,고객사,미팅·제안,2025-11-14,소개서 요청함,2099-01-05,
            와디즈,이도윤,,Doyoon@Wadiz.com,,,2025-11-18,파일 안 중복,,
            하이퍼앰,,,,,,,,,제안서 보내기
        """.trimIndent()

        // when
        val result = service.importCsv(admin, csv.toByteArray())

        // then
        assertEquals(
            AdminSalesLeadCsvImportResult(createdCount = 2, overwrittenCount = 0, skippedCount = 3, skippedRowNumbers = listOf(2, 3, 5)),
            result,
        )
        val leads = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items
        assertEquals(listOf("하이퍼앰", "와디즈", "리프마케팅", "(주)클래스101"), leads.map { it.companyName })
        val wadiz = service.getSalesLead(leads[1].id)
        assertEquals(SalesLeadKind.CUSTOMER, wadiz.summary.kind)
        assertEquals(AdminSalesOptionRefResult(meeting, "미팅·제안"), wadiz.summary.stage)
        assertEquals("doyoon@wadiz.com", wadiz.summary.email)
        assertEquals(
            listOf(SalesTimelineNoteType.SCHEDULED to "다음 액션", SalesTimelineNoteType.RECORD to "소개서 요청함"),
            wadiz.timelineNotes.map { it.type to it.content },
        )
        assertEquals(admin, wadiz.timelineNotes.first().author?.userId)
        assertEquals(LocalDate.of(2099, 1, 5), wadiz.summary.nextScheduledNote?.date)
        val hyperam = service.getSalesLead(leads[0].id)
        assertEquals(SalesLeadKind.LEAD, hyperam.summary.kind)
        assertEquals(notStarted, hyperam.summary.stage.id)
        assertTrue(hyperam.timelineNotes.isEmpty())
        assertEquals("다음 액션: 제안서 보내기", hyperam.memo)
    }

    @Test
    fun `같은 파일을 다시 넣으면 SKIP은 만들지 않고, OVERWRITE는 값이 있는 칸만 바꾸며 메모를 겹쳐 넣지 않고, CREATE는 새로 만든다`() {
        // given
        val admin = adminMember()
        option("CONTACT_CHANNEL", "기타", 0)
        val header = "회사명,이름,이메일,직함,연락처,구분,단계,컨택일,컨택 기록\n"
        val original = header +
            "클래스101,김하늘,hanul@class101.net,팀장,kakao-hanul,,,2025-11-20,첫 통화\n" +
            "와디즈,이도윤,,,,,,,\n"
        service.importCsv(admin, original.toByteArray())
        val (wadizId, class101Id) = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.map { it.id }
        val changed = header +
            "(주)클래스101,김하늘,,,KAKAO-HANUL,고객사,미팅·제안,2025-11-20,첫 통화\n" +
            "와디즈,이도윤,,,linkedin.com/in/doyoon,,,2025-11-21,두 번째 통화\n"

        // when
        val skip = service.importCsv(admin, original.toByteArray(), AdminSalesLeadCsvDuplicatePolicy.SKIP)
        val overwrite = service.importCsv(admin, changed.toByteArray(), AdminSalesLeadCsvDuplicatePolicy.OVERWRITE)
        val create = service.importCsv(admin, original.toByteArray(), AdminSalesLeadCsvDuplicatePolicy.CREATE)

        // then
        assertEquals(AdminSalesLeadCsvImportResult(0, 0, 2, listOf(2, 3)), skip)
        assertEquals(AdminSalesLeadCsvImportResult(0, 2, 0, emptyList()), overwrite)
        assertEquals(AdminSalesLeadCsvImportResult(2, 0, 0, emptyList()), create)
        assertEquals(4L, service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).totalElements)
        val class101 = service.getSalesLead(class101Id)
        assertEquals(
            listOf("(주)클래스101", "김하늘", "hanul@class101.net", "팀장"),
            class101.summary.let { listOf(it.companyName, it.name, it.email, it.title) },
        )
        assertEquals(SalesLeadKind.CUSTOMER to meeting, class101.summary.kind to class101.summary.stage.id)
        assertEquals(listOf("kakao-hanul"), class101.summary.additionalContacts.map { it.value })
        assertEquals(
            listOf(SalesTimelineNoteType.RECORD to "CSV 가져오기로 바꿈", SalesTimelineNoteType.RECORD to "첫 통화"),
            class101.timelineNotes.filter { it.type != SalesTimelineNoteType.STAGE_CHANGE }.map { it.type to it.content },
        )
        assertTrue(class101.timelineNotes.none { it.type == SalesTimelineNoteType.STAGE_CHANGE })
        val wadiz = service.getSalesLead(wadizId)
        assertEquals(listOf("linkedin.com/in/doyoon"), wadiz.summary.additionalContacts.map { it.value })
        assertEquals(listOf("두 번째 통화"), wadiz.timelineNotes.map { it.content })
    }

    @Test
    fun `CSV의 출처 열은 출처의 지우지 않은 옵션 이름으로 찾고 응답에 id·이름으로 나온다`() {
        // given
        val coldCall = option("SOURCE", "콜드콜", 0)
        val csv = "회사명,출처\n클래스101, 콜드콜 \n와디즈,\n"

        // when
        service.importCsv(adminMember(), csv.toByteArray())

        // then
        val (wadiz, class101) = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items
        assertEquals(AdminSalesOptionRefResult(coldCall, "콜드콜"), class101.source)
        assertNull(wadiz.source)
    }

    @Test
    fun `CSV의 첫 연락 수단 열이 다른 종류 옵션 이름이면 행 오류다`() {
        // given
        option("CONTACT_CHANNEL", "이메일", 0)
        option("SOURCE", "콜드 메일", 0)

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) {
            service.importCsv(adminMember(), "회사명,출처\n클래스101,이메일\n".toByteArray())
        }

        // then
        assertEquals("2행 첫 연락 수단: '이메일'은(는) 없는 첫 연락 수단입니다. (콜드 메일)", exception.reason)
    }

    @Test
    fun `출처는 옵션 id로 넣고 바꾸며 목록·상세에 id·이름으로 나오고 비우면 null이다`() {
        // given
        val coldCall = option("SOURCE", "콜드콜", 0)
        val research = option("SOURCE", "리서치", 1)
        val salesLeadId = create(fields("클래스101", sourceOptionId = coldCall))
        val otherId = create(fields("와디즈", sourceOptionId = coldCall))

        // when
        val created = service.getSalesLead(salesLeadId).summary
        service.replaceSalesLead(salesLeadId, fields("클래스101", sourceOptionId = research), null)
        service.replaceSalesLead(otherId, fields("와디즈"), null)
        val (other, replaced) = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items

        // then
        assertEquals(AdminSalesOptionRefResult(coldCall, "콜드콜"), created.source)
        assertEquals(AdminSalesOptionRefResult(research, "리서치"), replaced.source)
        assertNull(other.source)
    }

    @Test
    fun `추가 연락수단은 넣은 순서대로 목록·상세에 나오고, 수정에서 보내지 않으면 그대로 두며 보내면 통째로 바꾼다`() {
        // given
        val linkedIn = option("CONTACT_CHANNEL", "링크드인", 0)
        val kakao = option("CONTACT_CHANNEL", "카카오톡", 1)
        val salesLeadId = create(
            fields("클래스101"),
            additionalContacts = listOf(SalesLeadContactDto(kakao, "hanul"), SalesLeadContactDto(linkedIn, "https://linkedin.com/in/hanul")),
        )

        // when
        val created = service.getSalesLead(salesLeadId).summary.additionalContacts
        service.replaceSalesLead(salesLeadId, fields("클래스101", title = "팀장"), additionalContacts = null)
        val kept = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.single().additionalContacts
        service.replaceSalesLead(salesLeadId, fields("클래스101"), listOf(SalesLeadContactDto(linkedIn, "https://linkedin.com/in/kim")))
        val replaced = service.getSalesLead(salesLeadId).summary.additionalContacts
        service.replaceSalesLead(salesLeadId, fields("클래스101"), emptyList())

        // then
        val expected = listOf(AdminSalesOptionRefResult(kakao, "카카오톡") to "hanul", AdminSalesOptionRefResult(linkedIn, "링크드인") to "https://linkedin.com/in/hanul")
        assertEquals(expected, created.map { it.channel to it.value })
        assertEquals(expected, kept.map { it.channel to it.value })
        assertEquals(listOf(linkedIn to "https://linkedin.com/in/kim"), replaced.map { it.channel.id to it.value })
        assertEquals(emptyList<Any>(), service.getSalesLead(salesLeadId).summary.additionalContacts)
    }

    @Test
    fun `추가 연락수단에 없는 id·지운 id·다른 종류 id를 넣거나 바꾸면 고를 수 없는 옵션이고 아무것도 바뀌지 않는다`() {
        // given
        val linkedIn = option("CONTACT_CHANNEL", "링크드인", 0)
        val deleted = option("CONTACT_CHANNEL", "옛 연락수단", 1, deleted = true)
        val source = option("SOURCE", "콜드콜", 0)
        val salesLeadId = create(fields("클래스101"), additionalContacts = listOf(SalesLeadContactDto(linkedIn, "a")))
        val invalid = listOf(999_999L, deleted, source).map { listOf(SalesLeadContactDto(linkedIn, "b"), SalesLeadContactDto(it, "c")) }

        // when
        val createErrors = invalid.map {
            assertThrows(InvalidValueException::class.java) { create(fields("와디즈"), additionalContacts = it) }.errorCode
        }
        val replaceErrors = invalid.map {
            assertThrows(InvalidValueException::class.java) {
                service.replaceSalesLead(salesLeadId, fields("클래스101", title = "팀장"), it)
            }.errorCode
        }

        // then
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, createErrors)
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, replaceErrors)
        val unchanged = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10)
        assertEquals(1, unchanged.totalElements)
        assertEquals(null to listOf("a"), unchanged.items.single().let { it.title to it.additionalContacts.map { line -> line.value } })
    }

    @Test
    fun `출처에 없는 id·지운 id·다른 종류 id를 넣거나 바꾸면 고를 수 없는 옵션이다`() {
        // given
        val source = option("SOURCE", "콜드콜", 0)
        val deletedSource = option("SOURCE", "옛 출처", 1, deleted = true)
        val contactChannel = option("CONTACT_CHANNEL", "이메일", 0)
        val salesLeadId = create(fields("클래스101", sourceOptionId = source))
        val invalidFields = listOf(999_999L, deletedSource, contactChannel).map { fields("와디즈", sourceOptionId = it) }

        // when
        val createErrors = invalidFields.map { assertThrows(InvalidValueException::class.java) { create(it) }.errorCode }
        val replaceErrors = invalidFields.map {
            assertThrows(InvalidValueException::class.java) { service.replaceSalesLead(salesLeadId, it, null) }.errorCode
        }

        // then
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, createErrors)
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, replaceErrors)
        val unchanged = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10)
        assertEquals(1, unchanged.totalElements)
        assertEquals(source, unchanged.items.single().source?.id)
    }

    @Test
    fun `카테고리는 옵션 id로 넣고 바꾸며 목록·상세에 id·이름으로 나오고 목록·단계 수를 카테고리로 거른다`() {
        // given
        val platform = option("CATEGORY", "교육 플랫폼", 0)
        val agency = option("CATEGORY", "대행사", 1)
        val salesLeadId = create(fields("클래스101", categoryOptionId = platform), stageOptionId = contacted)
        create(fields("와디즈", categoryOptionId = agency))

        // when
        val created = service.getSalesLead(salesLeadId).summary.category
        val filtered = service.getSalesLeads(SalesLeadManagementSearchCondition(categoryOptionId = platform), 0, 10).items
        val stageCounts = service.getStageCounts(SalesLeadManagementSearchCondition(categoryOptionId = platform))
        service.replaceSalesLead(salesLeadId, fields("클래스101"), null)

        // then
        assertEquals(AdminSalesOptionRefResult(platform, "교육 플랫폼"), created)
        assertEquals(listOf(salesLeadId), filtered.map { it.id })
        assertEquals(1L, stageCounts.total)
        assertNull(service.getSalesLead(salesLeadId).summary.category)
    }

    @Test
    fun `카테고리에 없는 id·지운 id·다른 종류 id를 넣거나 바꾸면 고를 수 없는 옵션이다`() {
        // given
        val platform = option("CATEGORY", "교육 플랫폼", 0)
        val deleted = option("CATEGORY", "옛 카테고리", 1, deleted = true)
        val source = option("SOURCE", "콜드콜", 0)
        val salesLeadId = create(fields("클래스101", categoryOptionId = platform))
        val invalidFields = listOf(999_999L, deleted, source).map { fields("와디즈", categoryOptionId = it) }

        // when
        val createErrors = invalidFields.map { assertThrows(InvalidValueException::class.java) { create(it) }.errorCode }
        val replaceErrors = invalidFields.map {
            assertThrows(InvalidValueException::class.java) { service.replaceSalesLead(salesLeadId, it, null) }.errorCode
        }

        // then
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, createErrors)
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, replaceErrors)
        assertEquals(platform, service.getSalesLead(salesLeadId).summary.category?.id)
    }

    @Test
    fun `여러 건 삭제는 한 건 삭제와 같게 지우고 연결 회원은 지운 행에만 남으며, 없거나 이미 지운 id와 겹친 id는 건너뛴다`() {
        // given
        val single = create(fields("클래스101", name = "김하늘"))
        val bulk = create(fields("와디즈", name = "이도윤"))
        val kept = create(fields("리프마케팅", name = "최유진"))
        val alreadyDeleted = create(fields("셀리맥스", name = "한지우"))
        val hanul = companyMember("hr@class101.net", "클래스101", "김하늘")
        val doyoon = companyMember("doyoon@wadiz.com", "와디즈", "이도윤")
        service.linkMember(single, hanul)
        service.linkMember(bulk, doyoon)
        service.deleteSalesLead(alreadyDeleted)

        // when
        service.deleteSalesLead(single)
        val result = service.deleteSalesLeads(listOf(bulk, bulk, 999_999L, alreadyDeleted))

        // then
        assertEquals(AdminSalesLeadBulkDeleteResult(deletedCount = 1, skippedCount = 2), result)
        assertEquals(listOf(kept), service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.map { it.id })
        listOf(single, bulk).forEach { salesLeadId ->
            val notFound = assertThrows(EntityNotFoundException::class.java) { service.getSalesLead(salesLeadId) }
            assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, notFound.errorCode)
        }
        assertEquals(listOf(1, 1), listOf(single, bulk).map(::linkCount))
        assertEquals(
            0,
            jdbcTemplate.queryForObject(
                "select count(*) from sales_lead_member_link k join sales_lead l on l.id = k.sales_lead_id " +
                    "where k.user_id in (?, ?) and k.status = 'LINKED' and l.deleted_at is null",
                Int::class.java,
                hanul,
                doyoon,
            ),
        )
    }

    @Test
    fun `메모 채널에 없는 id·지운 id·다른 종류 id를 넣거나 바꾸면 고를 수 없는 옵션이다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"))
        val call = option("NOTE_CHANNEL", "통화", 0)
        val deleted = option("NOTE_CHANNEL", "옛 채널", 1, deleted = true)
        val source = option("SOURCE", "콜드콜", 0)
        val record = noteService.createNote(
            salesLeadId,
            admin,
            AdminSalesTimelineNoteCommand(SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 20), setOf(call), "통화"),
        )

        // when
        val errors = listOf(999_999L, deleted, source).flatMap { invalid ->
            val command = AdminSalesTimelineNoteCommand(SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 21), setOf(call, invalid), "x")
            listOf(
                assertThrows(InvalidValueException::class.java) { noteService.createNote(salesLeadId, admin, command) }.errorCode,
                assertThrows(InvalidValueException::class.java) { noteService.replaceNote(salesLeadId, record.id, command) }.errorCode,
            )
        }

        // then
        assertEquals(List(6) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, errors)
        val notes = service.getSalesLead(salesLeadId).timelineNotes
        assertEquals(listOf("통화"), notes.map { it.content })
        assertEquals(listOf(AdminSalesOptionRefResult(call, "통화")), notes.single().channels)
    }

    @Test
    fun `CSV에 잘못된 행이 있으면 아무것도 넣지 않고 file 오류로 모든 문제를 알린다`() {
        // given
        val csv = "회사명,단계\n클래스101,컨택\n와디즈,계약\n,보류\n"

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) { service.importCsv(adminMember(), csv.toByteArray()) }

        // then
        assertEquals("file", exception.fieldName)
        assertTrue(exception.reason.startsWith("3행 단계: '계약'"), exception.reason)
        assertTrue(exception.reason.contains("4행 회사명: 비어 있습니다."), exception.reason)
        assertEquals(0L, service.getStageCounts(SalesLeadManagementSearchCondition()).total)
    }

    @Test
    fun `추가는 단계를 주지 않으면 고정 첫 단계이고, 지운 단계·다른 종류 옵션·없는 식별자는 고를 수 없다`() {
        // given
        val deleted = option("STAGE", "옛 단계", 3, deleted = true)
        val source = option("SOURCE", "콜드 메일", 0)

        // when
        val withoutStage = create(fields("클래스101"))
        val withStage = create(fields("와디즈"), kind = SalesLeadKind.CUSTOMER, stageOptionId = meeting)
        val errors = listOf(deleted, source, 999_999L).map { stageOptionId ->
            assertThrows(InvalidValueException::class.java) { create(fields("하이퍼앰"), stageOptionId = stageOptionId) }.errorCode
        }

        // then
        assertEquals(AdminSalesOptionRefResult(notStarted, "시작 전"), service.getSalesLead(withoutStage).summary.stage)
        val customer = service.getSalesLead(withStage).summary
        assertEquals(SalesLeadKind.CUSTOMER to meeting, customer.kind to customer.stage.id)
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, errors)
        assertEquals(2, service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).totalElements)
    }

    @Test
    fun `통째로 바꾸면 보내지 않은 선택 값은 지워지고 구분·단계는 그대로이며, 담당자는 관리자여야 한다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(
            fields("클래스101", email = "hanul@class101.net", managerUserId = admin),
            kind = SalesLeadKind.CUSTOMER,
            stageOptionId = meeting,
            additionalContacts = listOf(SalesLeadContactDto(option("CONTACT_CHANNEL", "링크드인", 0), "linkedin.com/in/hanul")),
        )
        val companyMember = companyMember("hanul@class101.net", "클래스101", "김하늘")

        // when
        service.replaceSalesLead(salesLeadId, fields("클래스101", phone = "010-1234-5678"), emptyList())
        val notAdmin = assertThrows(InvalidRequestFieldException::class.java) {
            service.replaceSalesLead(salesLeadId, fields("클래스101", managerUserId = companyMember), emptyList())
        }

        // then
        val replaced = service.getSalesLead(salesLeadId).summary
        assertEquals(SalesLeadKind.CUSTOMER to meeting, replaced.kind to replaced.stage.id)
        assertTrue(replaced.additionalContacts.isEmpty())
        assertNull(replaced.email)
        assertEquals("010-1234-5678", replaced.phone)
        assertNull(replaced.manager)
        assertEquals("managerUserId", notAdmin.fieldName)
    }

    @Test
    fun `단계를 바꾸면 옵션 이름으로 상태변경 메모가 남고, 같은 단계면 아무것도 남지 않으며 구분은 그대로다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"))

        // when
        service.changeStage(salesLeadId, admin, contacted, "첫 메일 보냄")
        service.changeStage(salesLeadId, admin, contacted, "같은 단계")

        // then
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(AdminSalesOptionRefResult(contacted, "컨택"), detail.summary.stage)
        assertEquals(SalesLeadKind.LEAD, detail.summary.kind)
        val note = detail.timelineNotes.single()
        assertEquals(SalesTimelineNoteType.STAGE_CHANGE, note.type)
        assertEquals("시작 전" to "컨택", note.fromStage to note.toStage)
        assertEquals("첫 메일 보냄", note.content)
        assertEquals(LocalDate.now(clock), note.date)
        assertEquals(admin, note.author?.userId)
        assertEquals(LocalDate.now(clock), detail.summary.lastContactedDate)
    }

    @Test
    fun `없는 단계·지운 단계·다른 종류 옵션으로는 단계를 바꿀 수 없고 아무것도 남지 않는다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"))
        val deleted = option("STAGE", "옛 단계", 3, deleted = true)
        val channel = option("NOTE_CHANNEL", "통화", 0)

        // when
        val errors = listOf(999_999L, deleted, channel).map { stageOptionId ->
            assertThrows(InvalidValueException::class.java) { service.changeStage(salesLeadId, admin, stageOptionId, null) }.errorCode
        }

        // then
        assertEquals(List(3) { SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE }, errors)
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(notStarted, detail.summary.stage.id)
        assertTrue(detail.timelineNotes.isEmpty())
    }

    @Test
    fun `구분을 바꾸면 id·단계·메모·회원 연결은 그대로이고 기록 메모가 남으며, 되돌릴 수 있고 같은 구분이면 그대로다`() {
        // given
        val admin = adminMember()
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘")
        val salesLeadId = create(fields("클래스101", email = "hanul@class101.net"), stageOptionId = meeting)
        service.linkMember(salesLeadId, hanul)
        note(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 20), "제안서 보냄")

        // when
        service.changeKind(salesLeadId, admin, SalesLeadKind.CUSTOMER)
        service.changeKind(salesLeadId, admin, SalesLeadKind.CUSTOMER)
        val customer = service.getSalesLead(salesLeadId)
        service.changeKind(salesLeadId, admin, SalesLeadKind.LEAD)
        val reverted = service.getSalesLead(salesLeadId)

        // then
        assertEquals(SalesLeadKind.CUSTOMER, customer.summary.kind)
        assertEquals(salesLeadId to meeting, customer.summary.id to customer.summary.stage.id)
        assertEquals(hanul, customer.linkedMember?.userId)
        assertEquals(listOf("고객사로 바꿈", "제안서 보냄"), customer.timelineNotes.map { it.content })
        val kindNote = customer.timelineNotes.first()
        assertEquals(SalesTimelineNoteType.RECORD, kindNote.type)
        assertEquals(LocalDate.now(clock), kindNote.date)
        assertEquals(admin, kindNote.author?.userId)
        assertTrue(kindNote.channels.isEmpty())

        assertEquals(SalesLeadKind.LEAD, reverted.summary.kind)
        assertEquals(listOf("리드로 되돌림", "고객사로 바꿈", "제안서 보냄"), reverted.timelineNotes.map { it.content })
        assertEquals(hanul, reverted.linkedMember?.userId)

        service.deleteSalesLead(salesLeadId)
        val deleted = assertThrows(EntityNotFoundException::class.java) { service.changeKind(salesLeadId, admin, SalesLeadKind.CUSTOMER) }
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, deleted.errorCode)
    }

    @Test
    fun `목록·필터 칩·단계별 수는 구분 조건을 받고, 단계별 수는 단계 옵션 순서로 0까지 채운다`() {
        // given
        val lead = create(fields("클래스101"), stageOptionId = contacted)
        val customer = create(fields("리프마케팅"), kind = SalesLeadKind.CUSTOMER, stageOptionId = contacted)
        val otherCustomer = create(fields("와디즈"), kind = SalesLeadKind.CUSTOMER)
        val customers = SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER)

        // when
        val listed = service.getSalesLeads(customers, 0, 10)
        val leads = service.getSalesLeads(SalesLeadManagementSearchCondition(kind = SalesLeadKind.LEAD), 0, 10)
        val counts = service.getFilterCounts(customers)
        val stageCounts = service.getStageCounts(customers.copy(stageOptionId = meeting))

        // then
        assertEquals(listOf(otherCustomer, customer), listed.items.map { it.id })
        assertEquals(listOf(lead), leads.items.map { it.id })
        assertEquals(2, counts.total)
        assertEquals(2L, stageCounts.total)
        assertEquals(
            listOf(
                AdminSalesLeadStageCount(notStarted, "시작 전", 1),
                AdminSalesLeadStageCount(contacted, "컨택", 1),
                AdminSalesLeadStageCount(meeting, "미팅·제안", 0),
            ),
            stageCounts.counts,
        )
    }

    @Test
    fun `가입은 연결 회원이나 법인 표기를 뺀 회사명이 같은 기업 회원으로 보고, 필터 칩과 목록 필터가 같은 기준이다`() {
        // given
        val hanulMember = companyMember("hanul@$domain", "주식회사 클래스101", "김하늘")
        val hanul = create(fields("클래스101", name = "김하늘", email = "hanul@$domain"), kind = SalesLeadKind.CUSTOMER)
        service.linkMember(hanul, hanulMember)
        contract(hanulMember, AdvertisementContractStatus.REQUESTED)
        val seojun = create(fields("클래스 101", name = "박서준"), kind = SalesLeadKind.CUSTOMER)
        val other = create(fields("코멘토", name = "백승아", email = "sa@$domain"))
        contract(null, AdvertisementContractStatus.REQUESTED, email = "sa@$domain")

        // when
        val counts = service.getFilterCounts(SalesLeadManagementSearchCondition())
        val joined = service.getSalesLeads(SalesLeadManagementSearchCondition(joined = true), 0, 10)
        val notJoined = service.getSalesLeads(SalesLeadManagementSearchCondition(joined = false), 0, 10)
        val withDeal = service.getSalesLeads(SalesLeadManagementSearchCondition(hasActiveDeal = true), 0, 10)

        // then: 김하늘은 연결했고 후보는 같은 회사 이메일 도메인(백승아) 하나다. 백승아의 계약은 이메일만 같아 딜이 아니다.
        assertEquals(
            AdminSalesLeadFilterCountResult(total = 3, joined = 2, notJoined = 1, activeDeal = 1, candidate = 1, companyCandidate = 0),
            counts,
        )
        assertEquals(listOf(seojun, hanul), joined.items.map { it.id })
        assertEquals(2L, joined.totalElements)
        assertEquals(listOf(other), notJoined.items.map { it.id })
        assertEquals(listOf(hanul), withDeal.items.map { it.id })
    }

    @Test
    fun `리드라도 연결 회원이 신청한 계약은 상세에 계약·진행 중 딜·거래액으로 보이고, 이메일만 같은 계약은 보이지 않는다`() {
        // given
        val yujinMember = companyMember("yujin@$domain", "리프마케팅", "최유진")
        val yujin = create(fields("리프마케팅", name = "최유진", email = "Yujin@$domain"))
        service.linkMember(yujin, yujinMember)
        contract(yujinMember, AdvertisementContractStatus.APPROVED, paymentAmount = 5_000_000, title = "승인된 광고")
        contract(yujinMember, AdvertisementContractStatus.NEGOTIATING, title = "협의 중 광고")
        contract(null, AdvertisementContractStatus.APPROVED, paymentAmount = 1_000_000, title = "이메일만 같은 광고", email = "yujin@$domain")

        // when
        val detail = service.getSalesLead(yujin)
        val item = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.single()

        // then
        assertEquals(SalesLeadKind.LEAD, detail.summary.kind)
        assertEquals(setOf("승인된 광고", "협의 중 광고"), detail.advertisementContracts.map { it.recruitmentTitle }.toSet())
        assertEquals(listOf("협의 중 광고"), detail.activeDeals.map { it.recruitmentTitle })
        assertEquals(5_000_000L, detail.summary.totalPaymentAmount)
        assertEquals(1 to "협의 중 광고", item.activeDealCount to item.latestActiveDeal?.recruitmentTitle)
    }

    @Test
    fun `상세의 계약은 경로와 상품 게시 기간·상품 수를 싣고, 목록의 최근 진행 중 딜도 같은 값을 싣는다`() {
        // given
        val start = LocalDate.of(2026, 12, 1)
        val member = companyMember("minji@$domain", "하이퍼앰", "정민지")
        val minji = create(fields("하이퍼앰", name = "정민지", email = "minji@$domain"), kind = SalesLeadKind.CUSTOMER)
        service.linkMember(minji, member)
        postingContract(member, "등록한 공고")
        val paid = contract(member, AdvertisementContractStatus.NEGOTIATING, title = "유료 광고")
        addProduct(paid, start.plusDays(10), start.plusDays(20))
        addProduct(paid, start, start.plusDays(14))

        // when
        val detail = service.getSalesLead(minji)
        val item = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.single()

        // then
        val contracts = detail.advertisementContracts.associateBy { it.recruitmentTitle }
        val paidResult = contracts.getValue("유료 광고")
        assertEquals(AdvertisementContractSource.APPLICATION_FORM, paidResult.source)
        assertEquals(start to start.plusDays(20), paidResult.startDate to paidResult.endDate)
        assertEquals(2, paidResult.productCount)
        val postingResult = contracts.getValue("등록한 공고")
        assertEquals(AdvertisementContractSource.COMPANY_POSTING, postingResult.source)
        assertEquals(Triple(null, null, 0), Triple(postingResult.startDate, postingResult.endDate, postingResult.productCount))
        assertEquals(paidResult, detail.activeDeals.single { it.contractId == paid })
        assertEquals(paidResult, item.latestActiveDeal)
    }

    @Test
    fun `채용공고 등록만 있는 행은 진행 중 딜 0·누적 거래액 0이고 딜 필터·칩에서 빠지며, 거래액은 유료 승인 계약의 결제 금액만 더한다`() {
        // given
        val postingMember = companyMember("seoyeon@$domain", "뤼튼", "한서연")
        val postingOnly = create(fields("뤼튼", name = "한서연", email = "seoyeon@$domain"), kind = SalesLeadKind.CUSTOMER)
        service.linkMember(postingOnly, postingMember)
        postingContract(postingMember, "검수 중인 공고")
        postingContract(postingMember, "승인된 공고", approved = true)
        val paidMember = companyMember("jiho@$domain", "스파르타", "오지호")
        val paid = create(fields("스파르타", name = "오지호", email = "jiho@$domain"), kind = SalesLeadKind.CUSTOMER)
        service.linkMember(paid, paidMember)
        contract(paidMember, AdvertisementContractStatus.APPROVED, paymentAmount = 3_000_000, title = "승인된 유료 광고")
        contract(paidMember, AdvertisementContractStatus.APPROVED, paymentAmount = 2_000_000, title = "두 번째 유료 광고")
        val postingWithPayment = postingContract(paidMember, "결제 금액이 적힌 공고", approved = true)
        contractManager.changePayment(contractReader.read(postingWithPayment), 9_000_000, paid = false, paidDate = null)

        // when
        val postingDetail = service.getSalesLead(postingOnly)
        val paidDetail = service.getSalesLead(paid)
        val withDeal = service.getSalesLeads(SalesLeadManagementSearchCondition(hasActiveDeal = true), 0, 10)
        val counts = service.getFilterCounts(SalesLeadManagementSearchCondition())

        // then
        assertEquals(setOf("검수 중인 공고", "승인된 공고"), postingDetail.advertisementContracts.map { it.recruitmentTitle }.toSet())
        assertTrue(postingDetail.activeDeals.isEmpty())
        assertEquals(0 to 0L, postingDetail.summary.activeDealCount to postingDetail.summary.totalPaymentAmount)
        assertNull(postingDetail.summary.latestActiveDeal)
        assertEquals(5_000_000L, paidDetail.summary.totalPaymentAmount)
        assertEquals(3, paidDetail.advertisementContracts.size)
        assertTrue(withDeal.items.isEmpty())
        assertEquals(0, counts.activeDeal)
    }

    @Test
    fun `상세는 회사가 같은 다른 리드·고객사 담당자를 구분과 함께 등록 역순으로 준다`() {
        // given
        val hanul = create(fields("클래스101", name = "김하늘"))
        val seojun = create(fields("(주)클래스101", name = "박서준", title = "팀장"), kind = SalesLeadKind.CUSTOMER)
        val jiwoo = create(fields("클래스101 ", name = "한지우"))
        create(fields("리프마케팅", name = "최유진"))

        // when
        val detail = service.getSalesLead(hanul)

        // then
        assertEquals(
            listOf(
                AdminSalesLeadColleagueResult(jiwoo, SalesLeadKind.LEAD, "한지우", null),
                AdminSalesLeadColleagueResult(seojun, SalesLeadKind.CUSTOMER, "박서준", "팀장"),
            ),
            detail.sameCompanyPeople,
        )
    }

    @Test
    fun `메모는 날짜 내림차순이고, 마지막 컨택일은 구분과 관계없이 가장 늦은 메모 날짜, 다음 예정은 오늘 이후 가장 이른 예정이다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"))
        val record = note(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 14), "메일 발송")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2025, 11, 20), "지난 예정")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 3, 1), "먼 예정")
        note(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 1, 10), "가까운 예정")

        val call = option("NOTE_CHANNEL", "통화", 0)
        val mail = option("NOTE_CHANNEL", "이메일", 1)

        // when
        val replaced = noteService.replaceNote(
            salesLeadId,
            record.id,
            AdminSalesTimelineNoteCommand(
                SalesTimelineNoteType.RECORD,
                LocalDate.of(2025, 11, 25),
                setOf(mail, call),
                "통화로 미팅 잡음",
            ),
        )

        // then
        assertEquals(listOf(AdminSalesOptionRefResult(call, "통화"), AdminSalesOptionRefResult(mail, "이메일")), replaced.channels)
        val detail = service.getSalesLead(salesLeadId)
        assertEquals(listOf("먼 예정", "가까운 예정", "통화로 미팅 잡음", "지난 예정"), detail.timelineNotes.map { it.content })
        assertEquals(replaced.channels, detail.timelineNotes[2].channels)
        assertEquals(LocalDate.of(2099, 3, 1), detail.summary.lastContactedDate)
        assertEquals("가까운 예정", detail.summary.nextScheduledNote?.content)
        val summary = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.single()
        assertEquals(detail.summary.nextScheduledNote, summary.nextScheduledNote)
    }

    @Test
    fun `고객사 구분 행에도 리드 메모 경로로 메모를 추가·수정·삭제한다`() {
        // given
        val admin = adminMember()
        val customer = create(fields("리프마케팅"), kind = SalesLeadKind.CUSTOMER)

        // when
        val created = note(customer, admin, SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 2, 1), "재계약 미팅")
        val replaced = noteService.replaceNote(
            customer,
            created.id,
            AdminSalesTimelineNoteCommand(SalesTimelineNoteType.SCHEDULED, LocalDate.of(2099, 2, 3), emptySet(), "재계약 미팅 미룸"),
        )
        val afterReplace = service.getSalesLead(customer)
        noteService.deleteNote(customer, created.id)

        // then
        assertEquals("재계약 미팅 미룸", replaced.content)
        assertEquals(listOf("재계약 미팅 미룸"), afterReplace.timelineNotes.map { it.content })
        assertEquals(LocalDate.of(2099, 2, 3), afterReplace.summary.nextScheduledNote?.date)
        val deleted = service.getSalesLead(customer)
        assertEquals(SalesLeadKind.CUSTOMER, deleted.summary.kind)
        assertTrue(deleted.timelineNotes.isEmpty())
    }

    @Test
    fun `메모 규칙 - 상태변경은 직접 못 쓰고, 기록·예정은 내용이, 예정은 날짜가 있어야 하며, 구분은 못 바꾼다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"))
        val record = note(salesLeadId, admin, SalesTimelineNoteType.RECORD, null, "날짜 없는 기록")

        // when
        val stageChange = invalidNote(salesLeadId, admin, SalesTimelineNoteType.STAGE_CHANGE, LocalDate.of(2025, 11, 1), "x")
        val noContent = invalidNote(salesLeadId, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 1), null)
        val noDate = invalidNote(salesLeadId, admin, SalesTimelineNoteType.SCHEDULED, null, "예정")
        val changedType = assertThrows(InvalidRequestFieldException::class.java) {
            noteService.replaceNote(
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
    fun `다른 행의 메모는 고치거나 지울 수 없고, 지운 메모는 고칠 수 없으며, 삭제는 반복해도 된다`() {
        // given
        val admin = adminMember()
        val owner = create(fields("클래스101"))
        val other = create(fields("와디즈"), kind = SalesLeadKind.CUSTOMER)
        val record = note(owner, admin, SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 20), "통화")
        val command = AdminSalesTimelineNoteCommand(SalesTimelineNoteType.RECORD, LocalDate.of(2025, 11, 21), emptySet(), "수정")

        // when
        val wrongLead = assertThrows(EntityNotFoundException::class.java) { noteService.replaceNote(other, record.id, command) }
        val wrongLeadDelete = assertThrows(EntityNotFoundException::class.java) { noteService.deleteNote(other, record.id) }
        noteService.deleteNote(owner, record.id)
        noteService.deleteNote(owner, record.id)
        val deleted = assertThrows(EntityNotFoundException::class.java) { noteService.replaceNote(owner, record.id, command) }

        // then
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, wrongLead.errorCode)
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, wrongLeadDelete.errorCode)
        assertEquals(SalesTimelineNoteErrorCode.SALES_TIMELINE_NOTE_NOT_FOUND, deleted.errorCode)
        val detail = service.getSalesLead(owner)
        assertTrue(detail.timelineNotes.isEmpty())
        assertNull(detail.summary.lastContactedDate)
    }

    @Test
    fun `삭제한 행은 찾을 수 없고 삭제는 반복해도 되며 메모도 쓸 수 없다`() {
        // given
        val admin = adminMember()
        val salesLeadId = create(fields("클래스101"), kind = SalesLeadKind.CUSTOMER)

        // when
        service.deleteSalesLead(salesLeadId)
        service.deleteSalesLead(salesLeadId)
        val deleted = assertThrows(EntityNotFoundException::class.java) { service.getSalesLead(salesLeadId) }
        val noteOnDeleted = assertThrows(EntityNotFoundException::class.java) {
            note(salesLeadId, admin, SalesTimelineNoteType.RECORD, null, "기록")
        }

        // then
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, deleted.errorCode)
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, noteOnDeleted.errorCode)
    }

    @Test
    fun `회원 후보는 이메일·이름과 회사·도메인이면 사람 후보, 사업자등록번호만 같으면 회사 후보이고 탈퇴 회원은 보지 않는다`() {
        // given
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘", businessNumber = "1234567890")
        val withdrawn = companyMember("doyoon@wadiz.com", "와디즈", "이도윤")
        jdbcTemplate.update("update users set status = 'WITHDRAWN' where id = ?", withdrawn)
        val byEmail = create(fields("클래스101", email = "HANUL@class101.net"))
        val byNameAndCompany = create(fields("(주)클래스101", name = "김하늘"), kind = SalesLeadKind.CUSTOMER)
        val byBusinessNumber = create(fields("클래스일공일", businessNumber = "123-45-67890"))
        val none = create(fields("와디즈", email = "doyoon@wadiz.com"))

        // when
        val statuses = service.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).items.associate { it.id to it.memberStatus }
        val counts = service.getFilterCounts(SalesLeadManagementSearchCondition())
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
        assertEquals(2 to 1, counts.candidate to counts.companyCandidate)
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
    fun `고객사 구분 행도 회원을 연결하면 후보를 비우고, 끊으면 다시 후보가 되며, 후보 아님으로 두면 후보에서 빠진다`() {
        // given
        val hanul = companyMember("hanul@class101.net", "주식회사 클래스101", "김하늘")
        val other = companyMember("ceo@another.com", "다른회사", "박대표")
        val salesLeadId = create(fields("클래스101", email = "hanul@class101.net"), kind = SalesLeadKind.CUSTOMER)

        // when & then
        service.linkMember(salesLeadId, other)
        service.linkMember(salesLeadId, hanul)
        val linked = service.getSalesLead(salesLeadId)
        assertEquals(SalesLeadMemberStatus.LINKED, linked.summary.memberStatus)
        assertEquals(hanul, linked.linkedMember?.userId)
        assertTrue(linked.memberCandidates.isEmpty())
        assertEquals(0, service.getFilterCounts(SalesLeadManagementSearchCondition()).candidate)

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

    @Test
    fun `사용자 속성 값은 보낸 키만 합치고 null 은 지우며 상세에 customFields 로 다시 읽힌다`() {
        // given
        customFieldTable()
        val salesLeadId = create(fields("클래스101"))
        val before = service.getSalesLead(salesLeadId).customFields

        // when
        val first = service.mergeCustomFields(
            salesLeadId,
            mapOf("c_priority" to "o_high", "c_budget" to 1200000, "c_checked" to true, "c_tags" to listOf("o_a", "o_b")),
        )
        val second = service.mergeCustomFields(salesLeadId, mapOf("c_checked" to null, "c_due" to "2026-12-31", "c_removed" to null))

        // then
        assertEquals(emptyMap<String, Any>(), before)
        assertEquals(4, first.customFields.size)
        val expected = mapOf("c_priority" to "o_high", "c_budget" to 1200000, "c_tags" to listOf("o_a", "o_b"), "c_due" to "2026-12-31")
        assertEquals(AdminSalesLeadCustomFieldsResult(salesLeadId, expected), second)
        assertEquals(expected, service.getSalesLead(salesLeadId).customFields)
    }

    @Test
    fun `사용자 속성 값은 표 문서에 없는 속성이나 타입이 틀린 값이면 400 이고 아무 키도 바뀌지 않으며, 없거나 지운 행은 404 다`() {
        // given
        customFieldTable()
        val salesLeadId = create(fields("클래스101"))
        service.mergeCustomFields(salesLeadId, mapOf("c_priority" to "o_high"))
        val deleted = create(fields("와디즈"))
        service.deleteSalesLead(deleted)

        // when
        val unknown = assertThrows(InvalidRequestFieldException::class.java) {
            service.mergeCustomFields(salesLeadId, mapOf("c_priority" to "o_low", "c_unknown" to "값"))
        }
        val wrongType = assertThrows(InvalidRequestFieldException::class.java) {
            service.mergeCustomFields(salesLeadId, mapOf("c_priority" to null, "c_budget" to "많음"))
        }
        val unknownOption = assertThrows(InvalidRequestFieldException::class.java) {
            service.mergeCustomFields(salesLeadId, mapOf("c_priority" to "o_missing"))
        }
        val notFound = listOf(999_999L, deleted).map { id ->
            assertThrows(EntityNotFoundException::class.java) { service.mergeCustomFields(id, mapOf("c_priority" to "o_high")) }.errorCode
        }

        // then
        assertEquals(listOf("values.c_unknown", "values.c_budget", "values.c_priority"), listOf(unknown, wrongType, unknownOption).map { it.fieldName })
        assertEquals(mapOf("c_priority" to "o_high"), service.getSalesLead(salesLeadId).customFields)
        assertEquals(listOf(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, SalesLeadErrorCode.SALES_LEAD_NOT_FOUND), notFound)
    }

    private fun customFieldTable() {
        salesBoardTableManager.replace(
            listOf(
                SalesBoardTableProperty(
                    "c_priority",
                    "우선순위",
                    SalesBoardTablePropertyType.SELECT,
                    listOf(SalesBoardTablePropertyOption("o_high", "높음"), SalesBoardTablePropertyOption("o_low", "낮음")),
                ),
                SalesBoardTableProperty("c_budget", "예산", SalesBoardTablePropertyType.NUMBER, emptyList()),
                SalesBoardTableProperty("c_checked", "예산 확인", SalesBoardTablePropertyType.CHECKBOX, emptyList()),
                SalesBoardTableProperty("c_due", "마감일", SalesBoardTablePropertyType.DATE, emptyList()),
                SalesBoardTableProperty(
                    "c_tags",
                    "태그",
                    SalesBoardTablePropertyType.MULTI_SELECT,
                    listOf(SalesBoardTablePropertyOption("o_a", "가"), SalesBoardTablePropertyOption("o_b", "나")),
                ),
            ),
            emptyMap(),
        ) { field, reason -> throw AssertionError("$field $reason") }
    }

    private fun create(
        fields: SalesLeadFieldsDto,
        kind: SalesLeadKind = SalesLeadKind.LEAD,
        stageOptionId: Long? = null,
        additionalContacts: List<SalesLeadContactDto> = emptyList(),
    ): Long = service.createSalesLead(fields, kind, stageOptionId, additionalContacts)

    private fun note(salesLeadId: Long, admin: Long, type: SalesTimelineNoteType, date: LocalDate?, content: String) =
        noteService.createNote(salesLeadId, admin, AdminSalesTimelineNoteCommand(type, date, emptySet(), content))

    private fun invalidNote(salesLeadId: Long, admin: Long, type: SalesTimelineNoteType, date: LocalDate?, content: String?): String =
        assertThrows(InvalidRequestFieldException::class.java) {
            noteService.createNote(salesLeadId, admin, AdminSalesTimelineNoteCommand(type, date, emptySet(), content))
        }.fieldName

    /** 세일즈 옵션은 시작 값 SQL로 들어가므로 테스트도 SQL로 넣는다. 고정 첫 단계는 API로 만들 수 없다. */
    private fun option(kind: String, name: String, sortOrder: Int, fixedFirst: Boolean = false, deleted: Boolean = false): Long {
        jdbcTemplate.update(
            "insert into sales_option (kind, name, sort_order, fixed_first, deleted_at, created_at, updated_at) " +
                "values (?, ?, ?, ?, ${if (deleted) "current_timestamp" else "null"}, current_timestamp, current_timestamp)",
            kind,
            name,
            sortOrder,
            fixedFirst,
        )
        return checkNotNull(jdbcTemplate.queryForObject("select max(id) from sales_option", Long::class.java))
    }

    /** 광고 신청 폼 계약. [userId]가 null이면 비회원 신청이다. */
    private fun contract(
        userId: Long?,
        status: AdvertisementContractStatus,
        paymentAmount: Int? = null,
        title: String = "광고",
        email: String = "manager@$domain",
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
                budgetAmount = null,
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
        if (paymentAmount != null) contractManager.changePayment(contractReader.read(contractId), paymentAmount, paid = false, paidDate = null)
        return contractId
    }

    /**
     * 비즈니스 회원이 공고를 등록하면 생기는 계약. [approved]면 공고 검수 승인을 따라 승인이다.
     * 계약은 지우지 않아 공고 식별자를 테스트마다 다르게 둔다.
     */
    private fun postingContract(userId: Long, title: String, approved: Boolean = false): Long {
        val targetId = System.nanoTime()
        val contractId = contractAppender.appendForCompanyPosting(
            AdvertisementContractCompanyPostingAppendDto(
                userId = userId,
                promotionTarget = AdvertisementContractPromotionTarget.JOB,
                targetId = targetId,
                companyName = "샘플기업",
                recruitmentTitle = title,
                recruitmentDeadline = null,
            ),
        )
        if (approved) contractManager.followReview(AdvertisementContractPromotionTarget.JOB, targetId, ContentReviewStatus.APPROVED)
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

    private fun linkCount(salesLeadId: Long): Int =
        checkNotNull(jdbcTemplate.queryForObject("select count(*) from sales_lead_member_link where sales_lead_id = ?", Int::class.java, salesLeadId))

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
        email: String? = null,
        phone: String? = null,
        name: String = "담당자",
        title: String? = null,
        businessNumber: String? = null,
        managerUserId: Long? = null,
        sourceOptionId: Long? = null,
        categoryOptionId: Long? = null,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = title,
        email = email,
        phone = phone,
        sourceOptionId = sourceOptionId,
        categoryOptionId = categoryOptionId,
        websiteUrl = null,
        businessNumber = businessNumber,
        managerUserId = managerUserId,
        memo = null,
    )

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
