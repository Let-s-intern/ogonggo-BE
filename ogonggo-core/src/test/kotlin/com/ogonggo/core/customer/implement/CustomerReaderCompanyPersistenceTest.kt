package com.ogonggo.core.customer.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractCreativeMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractInvoiceMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPurpose
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractAppender
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractFormAppendDto
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractJpaRepository
import com.ogonggo.core.customer.domain.CustomerCompanySortType
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.customer.persistence.CustomerQueryRepository
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.user.implement.CompanyProfileAppender
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
import com.ogonggo.core.user.implement.dto.CompanyProfileAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration
import java.time.LocalDate
import java.time.LocalDateTime

@DataJpaTest(showSql = false)
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    CustomerReader::class,
    CustomerAppender::class,
    CustomerManager::class,
    CustomerQueryRepository::class,
    UserAppender::class,
    CompanyProfileAppender::class,
    AdvertisementContractAppender::class,
    AdvertisementContractManager::class,
)
internal class CustomerReaderCompanyPersistenceTest @Autowired constructor(
    private val reader: CustomerReader,
    private val appender: CustomerAppender,
    private val manager: CustomerManager,
    private val userAppender: UserAppender,
    private val companyProfileAppender: CompanyProfileAppender,
    private val contractAppender: AdvertisementContractAppender,
    private val contractManager: AdvertisementContractManager,
    private val contractRepository: AdvertisementContractJpaRepository,
) {

    @Test
    fun `표기가 다른 같은 회사는 한 회사로 묶고 대표 표기는 가장 많이 적힌 표기다`() {
        // given
        add("(주)가나다", "김하늘")
        add("가나다", "박서준")
        add("가 나 다", "최유진")
        add("가나다", "백승아")
        add("라마바", "이도윤")

        // when
        val companies = readCompanies().items

        // then
        assertEquals(listOf("가나다", "라마바"), companies.map { it.companyKey })
        val ganada = companies.first()
        assertEquals("가나다", ganada.companyName)
        assertEquals(4, ganada.contactCount)
        assertEquals(listOf("백승아", "최유진", "박서준", "김하늘"), ganada.contacts.map { it.name })
    }

    @Test
    fun `표기 횟수가 같으면 대표 표기는 먼저 등록된 표기다`() {
        // given
        add("(주)테스트", "김하늘")
        add("테스트", "박서준")

        // when
        val company = readCompanies().items.single()

        // then
        assertEquals("(주)테스트", company.companyName)
        assertEquals(2, company.contactCount)
    }

    @Test
    fun `법인 표기만 있는 회사명은 다른 회사와 묶지 않고 담당자마다 따로 둔다`() {
        // given
        add("(주)", "김하늘")
        add("주식회사", "박서준")

        // when
        val companies = readCompanies().items

        // then
        assertEquals(2, companies.size)
        assertTrue(companies.all { it.contactCount == 1 })
    }

    @Test
    fun `같은 회원에 두 담당자를 연결해도 같은 계약은 한 번만 합산한다`() {
        // given
        val member = companyMember("owner@leaf.kr", "리프마케팅")
        val yujin = add("리프마케팅", "최유진", email = "yujin@leaf.kr")
        val hyunwoo = add("리프마케팅", "조현우", email = "hw@leaf.kr")
        manager.linkMember(yujin, member)
        manager.linkMember(hyunwoo, member)
        contract("other@leaf.kr", member, AdvertisementContractStatus.APPROVED, 5_000_000)
        contract("YUJIN@leaf.kr", null, AdvertisementContractStatus.APPROVED, 840_000)
        contract("hw@leaf.kr", member, AdvertisementContractStatus.NEGOTIATING, 100_000)

        // when
        val company = readCompanies().items.single()

        // then
        assertEquals(5_840_000L, company.totalPaymentAmount)
        assertEquals(1, company.activeDealCount)
    }

    @Test
    fun `승인되지 않은 계약은 합계에서 빠지고 신청과 협의 중 계약만 진행 중 딜이다`() {
        // given
        add("리프마케팅", "최유진", email = "yujin@leaf.kr")
        contract("yujin@leaf.kr", null, AdvertisementContractStatus.APPROVED, 1_000_000)
        contract("yujin@leaf.kr", null, AdvertisementContractStatus.REQUESTED, 700_000)
        contract("yujin@leaf.kr", null, AdvertisementContractStatus.NEGOTIATING, 600_000)
        contract("yujin@leaf.kr", null, AdvertisementContractStatus.REJECTED, 500_000)

        // when
        val company = readCompanies().items.single()

        // then
        assertEquals(1_000_000L, company.totalPaymentAmount)
        assertEquals(2, company.activeDealCount)
    }

    @Test
    fun `검색어와 담당자 조건에 맞는 담당자만 담당자 요약에 나오고, 맞는 담당자가 없는 회사는 빠진다`() {
        // given
        val admin = 77L
        add("클래스101", "김하늘", managerUserId = admin)
        add("클래스101", "박서준")
        add("리프마케팅", "최유진")

        // when
        val byName = readCompanies(CustomerManagementSearchCondition(keyword = "박서준")).items
        val byManager = readCompanies(CustomerManagementSearchCondition(managerUserId = admin)).items
        val byCompany = readCompanies(CustomerManagementSearchCondition(keyword = "클래스")).items

        // then
        assertEquals(listOf("클래스101"), byName.map { it.companyName })
        assertEquals(listOf("박서준"), byName.single().contacts.map { it.name })
        assertEquals(2, byName.single().contactCount)
        assertEquals(listOf("김하늘"), byManager.single().contacts.map { it.name })
        assertEquals(listOf("박서준", "김하늘"), byCompany.single().contacts.map { it.name })
        assertTrue(readCompanies(CustomerManagementSearchCondition(keyword = "없는 사람")).items.isEmpty())
    }

    @Test
    fun `가입은 담당자 중 한 명만 연결 회원이 있어도 회사 가입이고, 가입과 딜 조건은 회사에 건다`() {
        // given
        val member = companyMember("hanul@x.kr", "다른이름")
        val hanul = add("클래스101", "김하늘", email = "hanul@x.kr")
        add("클래스101", "박서준")
        manager.linkMember(hanul, member)
        add("코멘토", "백승아", email = "sa@comento.kr")
        add("셀리맥스", "이도윤", email = "dy@cellimax.kr")
        contract("sa@comento.kr", null, AdvertisementContractStatus.REQUESTED, null)

        // when
        val all = readCompanies().items.associateBy { it.companyName }
        val joined = readCompanies(CustomerManagementSearchCondition(joined = true)).items
        val notJoined = readCompanies(CustomerManagementSearchCondition(joined = false)).items
        val withDeal = readCompanies(CustomerManagementSearchCondition(hasActiveDeal = true)).items
        val withoutDeal = readCompanies(CustomerManagementSearchCondition(hasActiveDeal = false)).items
        val joinedAndDeal = readCompanies(CustomerManagementSearchCondition(joined = true, hasActiveDeal = true)).items

        // then
        assertTrue(all.getValue("클래스101").joined)
        assertEquals(listOf("클래스101"), joined.map { it.companyName })
        assertEquals(2, joined.single().contacts.size)
        assertEquals(listOf("셀리맥스", "코멘토"), notJoined.map { it.companyName })
        assertEquals(listOf("코멘토"), withDeal.map { it.companyName })
        assertEquals(listOf("셀리맥스", "클래스101"), withoutDeal.map { it.companyName })
        assertTrue(joinedAndDeal.isEmpty())
    }

    @Test
    fun `삭제한 담당자는 회사 단위 목록과 합계에서 빠지고 담당자가 모두 삭제되면 회사도 사라진다`() {
        // given
        val yujin = add("리프마케팅", "최유진", email = "yujin@leaf.kr")
        val hyunwoo = add("리프마케팅", "조현우", email = "hw@leaf.kr")
        contract("yujin@leaf.kr", null, AdvertisementContractStatus.APPROVED, 900_000)
        contract("hw@leaf.kr", null, AdvertisementContractStatus.APPROVED, 100_000)

        // when
        manager.delete(reader.read(yujin), NOW)
        val afterOne = readCompanies().items.single()
        manager.delete(reader.read(hyunwoo), NOW)

        // then
        assertEquals(1, afterOne.contactCount)
        assertEquals(listOf("조현우"), afterOne.contacts.map { it.name })
        assertEquals(100_000L, afterOne.totalPaymentAmount)
        assertTrue(readCompanies().items.isEmpty())
    }

    @Test
    fun `회사명순은 법인 표기를 뺀 이름 순이고 총 결제액순은 큰 금액부터 같으면 회사명순이다`() {
        // given
        add("(주)다다", "김하늘", email = "a@x.kr")
        add("나나", "박서준", email = "b@x.kr")
        add("가가", "최유진", email = "c@x.kr")
        add("라라", "백승아", email = "d@x.kr")
        contract("a@x.kr", null, AdvertisementContractStatus.APPROVED, 300_000)
        contract("b@x.kr", null, AdvertisementContractStatus.APPROVED, 900_000)
        contract("d@x.kr", null, AdvertisementContractStatus.APPROVED, 300_000)

        // when
        val byName = readCompanies(sort = CustomerCompanySortType.COMPANY_NAME).items
        val byPayment = readCompanies(sort = CustomerCompanySortType.TOTAL_PAYMENT_DESC).items

        // then
        assertEquals(listOf("가가", "나나", "(주)다다", "라라"), byName.map { it.companyName })
        assertEquals(listOf("나나", "(주)다다", "라라", "가가"), byPayment.map { it.companyName })
    }

    @Test
    fun `페이지는 회사 단위로 나누고 경계에서 남은 회사만 준다`() {
        // given
        listOf("가가", "나나", "다다", "라라", "마마").forEach { add(it, "담당자") }
        add("가가", "두번째")

        // when
        val first = readCompanies(page = 0, size = 2)
        val last = readCompanies(page = 2, size = 2)
        val beyond = readCompanies(page = 3, size = 2)

        // then
        assertEquals(listOf("가가", "나나"), first.items.map { it.companyName })
        assertEquals(5L, first.totalElements)
        assertEquals(3, first.totalPages)
        assertEquals(listOf("마마"), last.items.map { it.companyName })
        assertTrue(beyond.items.isEmpty())
        assertEquals(5L, beyond.totalElements)
    }

    @Test
    fun `칩 숫자는 회사 단위로 세고 가입과 미가입의 합이 전체이며 가입과 딜 조건은 무시한다`() {
        // given
        companyMember("a@x.kr", "클래스101")
        add("클래스101", "김하늘", email = "hanul@x.kr")
        add("클래스101", "박서준")
        add("코멘토", "백승아", email = "sa@comento.kr")
        add("셀리맥스", "이도윤")
        contract("sa@comento.kr", null, AdvertisementContractStatus.NEGOTIATING, null)
        contract("hanul@x.kr", null, AdvertisementContractStatus.REQUESTED, null)

        // when
        val counts = reader.countCompanyFilters(CustomerManagementSearchCondition())
        val filtered = reader.countCompanyFilters(CustomerManagementSearchCondition(joined = false, hasActiveDeal = false))
        val searched = reader.countCompanyFilters(CustomerManagementSearchCondition(keyword = "클래스"))

        // then
        assertEquals(3, counts.total)
        assertEquals(1, counts.joined)
        assertEquals(2, counts.notJoined)
        assertEquals(counts.total, counts.joined + counts.notJoined)
        assertEquals(2, counts.activeDeal)
        assertEquals(counts, filtered)
        assertEquals(1, searched.total)
        assertEquals(1, searched.joined)
        assertEquals(1, searched.activeDeal)
        assertFalse(counts.activeDeal > counts.total)
    }

    private fun readCompanies(
        condition: CustomerManagementSearchCondition = CustomerManagementSearchCondition(),
        sort: CustomerCompanySortType = CustomerCompanySortType.COMPANY_NAME,
        page: Int = 0,
        size: Int = 20,
    ) = reader.readCompanyPage(condition, sort, page, size)

    private fun add(companyName: String, name: String, email: String? = null, managerUserId: Long? = null): Long =
        appender.append(
            CustomerFieldsDto(
                companyName = companyName,
                name = name,
                title = null,
                email = email,
                phone = null,
                source = null,
                category = null,
                managerUserId = managerUserId,
                memo = null,
            ),
        ).id!!

    private fun companyMember(email: String, organizationName: String): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", NOW)).userId
        companyProfileAppender.append(CompanyProfileAppendDto(userId = userId, organizationName = organizationName, managerName = "담당"))
        return userId
    }

    private fun contract(email: String, userId: Long?, status: AdvertisementContractStatus, paymentAmount: Int?) {
        val contractId = contractAppender.appendFromForm(
            AdvertisementContractFormAppendDto(
                userId = userId,
                promotionTarget = AdvertisementContractPromotionTarget.JOB,
                companyName = "샘플기업",
                recruitmentTitle = "광고",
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
        if (status != AdvertisementContractStatus.REQUESTED) {
            contractManager.changeStatus(contractRepository.findById(contractId).get(), status)
        }
        if (paymentAmount != null) {
            contractManager.changePaymentAmount(contractRepository.findById(contractId).get(), paymentAmount)
        }
    }

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 2, 0, 0)
    }
}
