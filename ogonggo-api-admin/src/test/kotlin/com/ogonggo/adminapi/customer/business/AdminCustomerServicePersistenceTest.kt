package com.ogonggo.adminapi.customer.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractCreativeMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractInvoiceMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPurpose
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractAppender
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractCompanyPostingAppendDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractFormAppendDto
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerMemberMatchReason
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.error.CustomerErrorCode
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.error.EntityNotFoundException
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
import java.time.LocalDate
import java.time.LocalDateTime

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin-customer-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminCustomerServicePersistenceTest @Autowired constructor(
    private val service: AdminCustomerService,
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val companyProfileAppender: CompanyProfileAppender,
    private val contractAppender: AdvertisementContractAppender,
    private val contractReader: AdvertisementContractReader,
    private val contractManager: AdvertisementContractManager,
    private val jdbcTemplate: JdbcTemplate,
) {

    /** 광고 계약은 지우지 않으므로 테스트마다 이메일 도메인을 나눠 다른 테스트의 계약을 보지 않는다. */
    private val domain = "c${System.nanoTime()}.kr"

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from customer_member_link")
        jdbcTemplate.update("delete from customer")
        jdbcTemplate.update("delete from company_profiles")
        jdbcTemplate.update("delete from users")
    }

    @Test
    fun `CSV는 새 행을 넣고 담당 관리자는 비운다`() {
        // given
        val csv = """
            회사명,이름,직함,이메일,전화,유입 경로,카테고리,메모
            클래스101,김하늘,팀장,hanul@class101.net,010-1111-2222,인바운드,기업 인하우스,첫 미팅
            와디즈,이도윤,,,,,,
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminCustomerCsvImportResult(createdCount = 2, skippedCount = 0), result)
        val items = service.getCustomers(CustomerManagementSearchCondition(), 0, 10).items
        assertEquals(listOf("와디즈", "클래스101"), items.map { it.companyName })
        val detail = service.getCustomer(items[1].id)
        assertEquals("김하늘", detail.summary.name)
        assertEquals("팀장", detail.summary.title)
        assertEquals("hanul@class101.net", detail.summary.email)
        assertEquals(CustomerSource.INBOUND, detail.summary.source)
        assertEquals(CustomerCategory.IN_HOUSE, detail.summary.category)
        assertEquals("첫 미팅", detail.memo)
        assertNull(detail.summary.manager)
    }

    @Test
    fun `CSV는 이미 있는 고객사나 파일 앞 행과 회사명과 이메일이 같으면 건너뛴다`() {
        // given
        service.createCustomer(fields("클래스101", "김하늘", email = "hanul@class101.net"))
        val csv = """
            회사명,이름,이메일
            클래스101,김하늘 다시,HANUL@class101.net
            와디즈,이도윤,doyoon@wadiz.com
            와디즈,이도윤 다시,Doyoon@Wadiz.com
            와디즈,박서준,seojun@wadiz.com
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminCustomerCsvImportResult(createdCount = 2, skippedCount = 2), result)
        val items = service.getCustomers(CustomerManagementSearchCondition(), 0, 10).items
        assertEquals(listOf("박서준", "이도윤", "김하늘"), items.map { it.name })
    }

    @Test
    fun `CSV는 이메일이 없는 행을 중복으로 보지 않고 이메일이 같아도 회사명이 다르면 다른 사람이다`() {
        // given
        service.createCustomer(fields("클래스101", "김하늘"))
        val csv = """
            회사명,이름,이메일
            클래스101,김하늘,
            클래스101,김하늘,
            와디즈,이도윤,shared@x.com
            셀리맥스,이도윤,shared@x.com
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminCustomerCsvImportResult(createdCount = 4, skippedCount = 0), result)
        assertEquals(5L, service.getCustomers(CustomerManagementSearchCondition(), 0, 10).totalElements)
    }

    @Test
    fun `CSV는 법인 표기와 공백이 달라도 같은 회사로 보고 중복을 건너뛴다`() {
        // given
        service.createCustomer(fields("(주)가나다", "김하늘", email = "hanul@ganada.kr"))
        val csv = """
            회사명,이름,이메일
            가나다,김하늘 다시,hanul@ganada.kr
            주식회사 가 나다,김하늘 또,hanul@ganada.kr
            가나다,박서준,seojun@ganada.kr
        """.trimIndent()

        // when
        val result = service.importCsv(csv.toByteArray())

        // then
        assertEquals(AdminCustomerCsvImportResult(createdCount = 1, skippedCount = 2), result)
        assertEquals(2L, service.getCustomers(CustomerManagementSearchCondition(), 0, 10).totalElements)
    }

    @Test
    fun `CSV는 삭제한 고객사와 같은 회사명과 이메일이어도 넣는다`() {
        // given
        val deleted = service.createCustomer(fields("클래스101", "김하늘", email = "hanul@class101.net"))
        service.deleteCustomer(deleted)

        // when
        val result = service.importCsv("회사명,이름,이메일\n클래스101,김하늘,hanul@class101.net\n".toByteArray())

        // then
        assertEquals(AdminCustomerCsvImportResult(createdCount = 1, skippedCount = 0), result)
    }

    @Test
    fun `CSV에 잘못된 행이 있으면 아무것도 넣지 않고 file 오류로 모든 문제를 알린다`() {
        // given
        val csv = "회사명,이름,이메일\n클래스101,김하늘,hanul@class101.net\n와디즈,,doyoon@wadiz\n,박서준,\n"

        // when
        val exception = assertThrows(InvalidRequestFieldException::class.java) { service.importCsv(csv.toByteArray()) }

        // then
        assertEquals("file", exception.fieldName)
        assertTrue(exception.reason.startsWith("3행 이름: 비어 있습니다."), exception.reason)
        assertTrue(exception.reason.contains("3행 이메일: 'doyoon@wadiz'"), exception.reason)
        assertTrue(exception.reason.contains("4행 회사명: 비어 있습니다."), exception.reason)
        assertEquals(0L, service.getCustomers(CustomerManagementSearchCondition(), 0, 10).totalElements)
    }

    @Test
    fun `딜과 누적 거래액은 사람별로, 계약 이메일이 같거나 연결 회원이 신청한 계약만 센다`() {
        // given
        val yujin = service.createCustomer(fields("리프마케팅", "최유진", email = "Yujin@$domain"))
        val hyunwoo = service.createCustomer(fields("리프마케팅", "조현우", email = "hw@$domain"))
        contract("yujin@$domain", AdvertisementContractStatus.APPROVED, paymentAmount = 5_000_000)
        contract("YUJIN@$domain", AdvertisementContractStatus.APPROVED, paymentAmount = 840_000)
        contract("yujin@$domain", AdvertisementContractStatus.NEGOTIATING, title = "중랑·구로 광고")
        contract("yujin@$domain", AdvertisementContractStatus.REJECTED, paymentAmount = 1_000_000)
        val member = companyMember("owner@$domain", "다른회사", "대표")
        contractAppender.appendForCompanyPosting(
            AdvertisementContractCompanyPostingAppendDto(member, AdvertisementContractPromotionTarget.JOB, 1, "다른회사", "비즈니스 공고", null),
        )

        // when
        service.linkMember(hyunwoo, member)
        val items = service.getCustomers(CustomerManagementSearchCondition(), 0, 10).items.associateBy { it.id }

        // then
        val yujinItem = items.getValue(yujin)
        assertEquals(5_840_000L, yujinItem.totalPaymentAmount)
        assertEquals(1, yujinItem.activeDealCount)
        assertEquals("중랑·구로 광고", yujinItem.latestActiveDeal?.recruitmentTitle)
        val hyunwooItem = items.getValue(hyunwoo)
        assertEquals(0L, hyunwooItem.totalPaymentAmount)
        assertEquals("비즈니스 공고", hyunwooItem.latestActiveDeal?.recruitmentTitle)
    }

    @Test
    fun `가입은 연결 회원이나 법인 표기를 뺀 회사명이 같은 기업 회원으로 보고, 필터 칩과 목록 필터가 같은 기준이다`() {
        // given
        companyMember("hanul@$domain", "주식회사 클래스101", "김하늘")
        val hanul = service.createCustomer(fields("클래스101", "김하늘", email = "hanul@$domain"))
        val seojun = service.createCustomer(fields("클래스 101", "박서준"))
        val other = service.createCustomer(fields("코멘토", "백승아", email = "sa@$domain"))
        contract("sa@$domain", AdvertisementContractStatus.REQUESTED)

        // when
        val counts = service.getFilterCounts(CustomerManagementSearchCondition())
        val joined = service.getCustomers(CustomerManagementSearchCondition(joined = true), 0, 10)
        val notJoined = service.getCustomers(CustomerManagementSearchCondition(joined = false), 0, 10)
        val withDeal = service.getCustomers(CustomerManagementSearchCondition(hasActiveDeal = true), 0, 10)

        // then
        assertEquals(AdminCustomerFilterCountResult(total = 3, joined = 2, notJoined = 1, activeDeal = 1), counts)
        assertEquals(listOf(seojun, hanul), joined.items.map { it.id })
        assertEquals(2L, joined.totalElements)
        assertEquals(listOf(other), notJoined.items.map { it.id })
        assertEquals(listOf(other), withDeal.items.map { it.id })
    }

    @Test
    fun `검색은 회사명·이름·이메일을 부분 일치로, 숫자만인 검색어는 전화번호를 숫자만 견주고 페이지를 나눈다`() {
        // given
        val hanul = service.createCustomer(fields("클래스101", "김하늘", phone = "010-1234-5678"))
        val yujin = service.createCustomer(fields("리프마케팅", "최유진", email = "yujin@leaf.kr"))

        // when & then
        assertEquals(listOf(hanul), search("01012345678"))
        assertEquals(listOf(hanul), search("1234-56"))
        assertEquals(listOf(yujin), search("LEAF"))
        assertEquals(listOf(hanul), search("클래스"))
        assertEquals(emptyList<Long>(), search("101 클래스"))
        val secondPage = service.getCustomers(CustomerManagementSearchCondition(), 1, 1)
        assertEquals(listOf(hanul), secondPage.items.map { it.id })
        assertEquals(2, secondPage.totalPages)
    }

    @Test
    fun `상세는 회원 후보와 같은 회사 담당자를 주고, 연결하면 후보를 비운다`() {
        // given
        val member = companyMember("hanul@$domain", "(주)클래스101", "김하늘")
        val hanul = service.createCustomer(fields("클래스101", "김하늘", email = "hanul@$domain"))
        val seojun = service.createCustomer(fields("클래스101 ", "박서준"))
        service.createCustomer(fields("리프마케팅", "최유진"))

        // when
        val detail = service.getCustomer(hanul)

        // then
        assertEquals(listOf(member), detail.memberCandidates.map { it.member.userId })
        assertEquals(
            listOf(CustomerMemberMatchReason.EMAIL, CustomerMemberMatchReason.NAME_AND_COMPANY, CustomerMemberMatchReason.EMAIL_DOMAIN),
            detail.memberCandidates.single().reasons,
        )
        assertEquals(listOf(seojun), detail.sameCompanyCustomers.map { it.id })

        service.linkMember(hanul, member)
        val linked = service.getCustomer(hanul)
        assertEquals(member, linked.linkedMember?.userId)
        assertTrue(linked.memberCandidates.isEmpty())

        service.unlinkMember(hanul)
        service.unlinkMember(hanul)
        assertNull(service.getCustomer(hanul).linkedMember)

        val notCompany = assertThrows(EntityNotFoundException::class.java) { service.linkMember(hanul, 999_999) }
        assertEquals(UserErrorCode.USER_NOT_FOUND, notCompany.errorCode)
    }

    @Test
    fun `삭제는 반복해도 성공하고 연결을 끊으며, 지운 고객사는 목록·상세에 없다`() {
        // given
        val member = companyMember("hanul@$domain", "클래스101", "김하늘")
        val hanul = service.createCustomer(fields("클래스101", "김하늘"))
        service.linkMember(hanul, member)

        // when
        service.deleteCustomer(hanul)
        service.deleteCustomer(hanul)

        // then
        assertEquals(0, jdbcTemplate.queryForObject("select count(*) from customer_member_link", Int::class.java))
        assertTrue(service.getCustomers(CustomerManagementSearchCondition(), 0, 10).items.isEmpty())
        val missing = assertThrows(EntityNotFoundException::class.java) { service.getCustomer(hanul) }
        assertEquals(CustomerErrorCode.CUSTOMER_NOT_FOUND, missing.errorCode)
    }

    @Test
    fun `담당자는 관리자 회원이어야 하고, 수정은 선택 값을 통째로 바꾸며 담당자로 거를 수 있다`() {
        // given
        val admin = adminMember()
        val customerId = service.createCustomer(fields("클래스101", "김하늘", managerUserId = admin, memo = "결정권자는 박서준"))
        service.createCustomer(fields("리프마케팅", "최유진"))
        val companyMember = companyMember("hanul@$domain", "클래스101", "김하늘")

        // when & then
        assertEquals(listOf(customerId), service.getCustomers(CustomerManagementSearchCondition(managerUserId = admin), 0, 10).items.map { it.id })
        assertEquals(admin, service.getCustomer(customerId).summary.manager?.userId)

        val notAdmin = assertThrows(InvalidRequestFieldException::class.java) {
            service.replaceCustomer(customerId, fields("클래스101", "김하늘", managerUserId = companyMember))
        }
        assertEquals("managerUserId", notAdmin.fieldName)

        service.replaceCustomer(customerId, fields("클래스101", "김하늘", memo = "12월 중순 예산 마감"))
        val replaced = service.getCustomer(customerId)
        assertEquals("12월 중순 예산 마감", replaced.memo)
        assertNull(replaced.summary.manager)
    }

    private fun search(keyword: String): List<Long> =
        service.getCustomers(CustomerManagementSearchCondition(keyword = keyword), 0, 10).items.map { it.id }

    private fun contract(
        email: String,
        status: AdvertisementContractStatus,
        paymentAmount: Int? = null,
        title: String = "광고",
    ) {
        val contractId = contractAppender.appendFromForm(
            AdvertisementContractFormAppendDto(
                userId = null,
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
        val created = contractReader.read(contractId)
        if (status != AdvertisementContractStatus.REQUESTED) contractManager.changeStatus(created, status)
        if (paymentAmount != null) contractManager.changePaymentAmount(contractReader.read(contractId), paymentAmount)
    }

    private fun companyMember(email: String, organizationName: String, managerName: String): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", JOINED_AT)).userId
        companyProfileAppender.append(CompanyProfileAppendDto(userId = userId, organizationName = organizationName, managerName = managerName))
        return userId
    }

    private fun adminMember(): Long {
        val userId = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(userId, UserRole.ADMIN)
        return userId
    }

    private fun fields(
        companyName: String,
        name: String,
        email: String? = null,
        phone: String? = null,
        managerUserId: Long? = null,
        memo: String? = null,
    ): CustomerFieldsDto = CustomerFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        email = email,
        phone = phone,
        source = null,
        category = null,
        managerUserId = managerUserId,
        memo = memo,
    )

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
