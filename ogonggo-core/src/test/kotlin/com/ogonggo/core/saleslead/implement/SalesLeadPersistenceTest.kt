package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractCreativeMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractInvoiceMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPurpose
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadMemberMatchReason
import com.ogonggo.core.saleslead.domain.SalesLeadMemberStatus
import com.ogonggo.core.saleslead.domain.SalesLeadPersonKey
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFilterCountDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadPageDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContactJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadContractQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import com.ogonggo.core.user.domain.CompanyProfile
import com.ogonggo.core.user.domain.User
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration
import java.time.LocalDate
import java.time.LocalDateTime

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    SalesLeadReader::class,
    SalesLeadAppender::class,
    SalesLeadManager::class,
    SalesLeadContactReader::class,
    SalesLeadQueryRepository::class,
    SalesLeadContractQueryRepository::class,
    SalesLeadMemberReader::class,
    SalesLeadMemberLinkManager::class,
    SalesLeadMemberQueryRepository::class,
    SalesOptionReader::class,
)
internal class SalesLeadPersistenceTest @Autowired constructor(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val salesLeadMemberLinkManager: SalesLeadMemberLinkManager,
    private val salesLeadContactReader: SalesLeadContactReader,
    private val salesLeadContactRepository: SalesLeadContactJpaRepository,
    private val salesOptionRepository: SalesOptionJpaRepository,
    private val entityManager: EntityManager,
) {

    private var notStarted: Long = 0
    private var contacted: Long = 0
    private var meeting: Long = 0
    private var etcChannel: Long = 0
    private var postingTargetId: Long = 0

    @BeforeEach
    fun setUpStages() {
        notStarted = stage("시작 전", 0, fixedFirst = true)
        contacted = stage("컨택", 1)
        meeting = stage("미팅·제안", 2)
        etcChannel = option(SalesOptionKind.CONTACT_CHANNEL, "기타")
    }

    @Test
    fun `목록은 삭제하지 않은 리드를 등록 역순으로 주고 단계와 검색어로 거른다`() {
        // given
        val byCompany = append("클래스101", name = "김하늘")
        val byName = append("와디즈", name = "이하늘", stageOptionId = contacted)
        val byContact = append("셀리맥스", name = "한지우", contact = "HANUL@sellymax.com", stageOptionId = contacted)
        val companyOnly = append("하이퍼앰", name = null)
        salesLeadManager.delete(append("클래스101", name = "삭제한 리드"), NOW)

        // when
        val all = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)
        val keyword = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "hanul"), 0, 10)
        val keywordAcrossFields = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "하늘"), 0, 10)
        val byStage = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(stageOptionId = contacted), 0, 10)

        // then
        assertEquals(4, all.totalElements)
        assertEquals(listOf(companyOnly.id, byContact.id, byName.id, byCompany.id), all.ids())
        assertEquals(listOf(byContact.id), keyword.ids())
        assertEquals(listOf(byName.id, byCompany.id), keywordAcrossFields.ids())
        assertEquals(listOf(byContact.id, byName.id), byStage.ids())
    }

    @Test
    fun `같은 사람은 이메일(대소문자 무시)이나 법인 표기를 뺀 회사명과 이름으로 찾고, 지운 행은 보지 않으며 여럿이면 먼저 등록된 행이다`() {
        // given
        val first = append("(주)클래스101", name = "김하늘", email = "Hanul@Class101.net")
        append("클래스101", name = "김하늘")
        val companyOnly = append("와디즈", name = null)
        salesLeadManager.delete(append("셀리맥스", name = "한지우", email = "jiwoo@sellymax.com"), NOW)
        val byEmail = append("다른 회사", name = "다른 이름", email = "doyoon@wadiz.com")

        // when
        val index = salesLeadReader.readPersonIndex()
        fun find(email: String?, companyName: String, name: String?) =
            index.find(SalesLeadPersonKey.of(email, companyName, name))?.id

        // then
        assertEquals(first.id, find(" HANUL@class101.NET ", "아무 회사", null))
        assertEquals(first.id, find(null, "클래스101 주식회사", " 김하늘 "))
        assertEquals(byEmail.id, find("DOYOON@wadiz.com", "와디즈", "이도윤"))
        assertEquals(null, find(null, "와디즈", null))
        assertEquals(null, find(null, "와디즈", "이도윤"))
        assertEquals(null, find("jiwoo@sellymax.com", "셀리맥스", "한지우"))
        assertEquals(null, SalesLeadPersonKey.of(companyOnly).companyAndName)
    }

    @Test
    fun `목록과 단계 수는 카테고리 옵션으로 거른다`() {
        // given
        val platform = option(SalesOptionKind.CATEGORY, "교육 플랫폼")
        val agency = option(SalesOptionKind.CATEGORY, "대행사")
        val class101 = salesLeadAppender.append(fields("클래스101").copy(categoryOptionId = platform), SalesLeadKind.LEAD, contacted)
        salesLeadAppender.append(fields("와디즈").copy(categoryOptionId = agency), SalesLeadKind.LEAD)
        append("하이퍼앰")

        // when
        val page = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(categoryOptionId = platform), 0, 10)
        val stages = salesLeadReader.countByStage(SalesLeadManagementSearchCondition(categoryOptionId = platform))

        // then
        assertEquals(listOf(class101.id), page.ids())
        assertEquals(mapOf(contacted to 1L), stages)
    }

    @Test
    fun `고객사도 리드와 같은 테이블이라 목록·단계 수·조회에 함께 나온다`() {
        // given
        val customer = append("클래스101", kind = SalesLeadKind.CUSTOMER, stageOptionId = meeting)
        val lead = append("와디즈")

        // when
        val page = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)
        val counts = salesLeadReader.countByStage(SalesLeadManagementSearchCondition())
        val read = salesLeadReader.read(customer.requireId())

        // then
        assertEquals(listOf(lead.id, customer.id), page.ids())
        assertEquals(1L, counts[meeting])
        assertEquals(SalesLeadKind.CUSTOMER, read.kind)
    }

    @Test
    fun `단계별 수는 단계 옵션마다 세고 삭제한 리드는 세지 않는다`() {
        // given
        append("A")
        append("B", stageOptionId = meeting)
        salesLeadManager.delete(append("C", stageOptionId = meeting), NOW)

        // when
        val counts = salesLeadReader.countByStage(SalesLeadManagementSearchCondition())

        // then
        assertEquals(mapOf(notStarted to 1L, meeting to 1L), counts)
    }

    @Test
    fun `단계별 수는 단계 조건만 빼고 구분과 가입 여부 같은 나머지 조건을 건다`() {
        // given
        companyMember("hr@class101.net", organizationName = "클래스101")
        append("클래스101", kind = SalesLeadKind.CUSTOMER, stageOptionId = meeting)
        append("와디즈", kind = SalesLeadKind.CUSTOMER, stageOptionId = contacted)
        append("셀리맥스", kind = SalesLeadKind.CUSTOMER, stageOptionId = contacted)
        append("클래스101", kind = SalesLeadKind.LEAD, stageOptionId = meeting)

        // when
        val customers = salesLeadReader.countByStage(
            SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER, stageOptionId = meeting),
        )
        val joinedCustomers = salesLeadReader.countByStage(
            SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER, joined = true),
        )

        // then
        assertEquals(mapOf(meeting to 1L, contacted to 2L), customers)
        assertEquals(mapOf(meeting to 1L), joinedCustomers)
    }

    @Test
    fun `목록은 구분과 담당자로 거른다`() {
        // given
        val customer = append("클래스101", kind = SalesLeadKind.CUSTOMER, managerUserId = 1)
        val otherManager = append("와디즈", kind = SalesLeadKind.CUSTOMER, managerUserId = 2)
        val lead = append("셀리맥스", managerUserId = 1)

        // when
        val customers = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER), 0, 10)
        val byManager = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(managerUserId = 1), 0, 10)
        val both = salesLeadReader.readManagementPage(
            SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER, managerUserId = 1),
            0,
            10,
        )

        // then
        assertEquals(listOf(otherManager.id, customer.id), customers.ids())
        assertEquals(listOf(lead.id, customer.id), byManager.ids())
        assertEquals(listOf(customer.id), both.ids())
    }

    @Test
    fun `가입 여부는 탈퇴하지 않은 연결 회원이나 회사명이 같은 기업 회원으로 보고 쪽을 나눠도 전체 수가 맞다`() {
        // given
        val linkedMember = companyMember("hr@other.com", organizationName = "전혀 다른 회사")
        companyMember("hr@class101.net", organizationName = "클래스101")
        val withdrawnMember = companyMember("hr@wadiz.com", organizationName = "와디즈", withdrawn = true)
        val linked = append("하이퍼앰")
        salesLeadMemberLinkManager.link(linked.requireId(), linkedMember)
        val sameCompany = append("(주) 클래스101")
        val withdrawn = append("와디즈")
        salesLeadMemberLinkManager.link(withdrawn.requireId(), withdrawnMember)
        val notJoined = append("셀리맥스")
        flush()

        // when
        val joinedFirst = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(joined = true), 0, 1)
        val joinedSecond = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(joined = true), 1, 1)
        val notJoinedPage = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(joined = false), 0, 10)

        // then
        assertEquals(2, joinedFirst.totalElements)
        assertEquals(2, joinedFirst.totalPages)
        assertEquals(listOf(sameCompany.id), joinedFirst.ids())
        assertEquals(listOf(linked.id), joinedSecond.ids())
        assertEquals(linkedMember, joinedSecond.items.single().linkedMember?.userId)
        assertEquals(listOf(notJoined.id, withdrawn.id), notJoinedPage.ids())
    }

    @Test
    fun `진행 중 딜 필터는 연결 회원의 신청·협의 중 유료 광고 신청이 있는 행만 주고 가입 여부와 함께 건다`() {
        // given
        val class101Member = companyMember("hr@class101.net", organizationName = "클래스101")
        val withdrawnMember = companyMember("doyoon@wadiz.com", organizationName = "와디즈", withdrawn = true)
        val sellymaxMember = companyMember("jiwoo@sellymax.com", organizationName = "셀리맥스")
        link(append("클래스101", email = "hanul@class101.net"), class101Member)
        contract(class101Member, AdvertisementContractStatus.NEGOTIATING)
        val notJoinedWithDeal = append("와디즈", email = "doyoon@wadiz.com")
        link(notJoinedWithDeal, withdrawnMember)
        contract(withdrawnMember, AdvertisementContractStatus.REQUESTED)
        val rejectedOnly = append("셀리맥스", email = "jiwoo@sellymax.com")
        link(rejectedOnly, sellymaxMember)
        contract(sellymaxMember, AdvertisementContractStatus.REJECTED)
        val emailOnly = append("하이퍼앰", email = "minji@hyperam.com")
        contract(null, AdvertisementContractStatus.REQUESTED, email = "minji@hyperam.com")
        val postingMember = companyMember("sa@comento.kr", organizationName = "코멘토")
        val postingOnly = append("코멘토", email = "sa@comento.kr")
        link(postingOnly, postingMember)
        postingContract(postingMember)
        flush()

        // when
        val withDealFirst = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(hasActiveDeal = true), 0, 1)
        val withoutDeal = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(hasActiveDeal = false), 0, 10)
        val notJoinedWithDealPage = salesLeadReader.readManagementPage(
            SalesLeadManagementSearchCondition(joined = false, hasActiveDeal = true),
            0,
            10,
        )

        // then
        assertEquals(2, withDealFirst.totalElements)
        assertEquals(listOf(notJoinedWithDeal.id), withDealFirst.ids())
        assertEquals(listOf(postingOnly.id, emailOnly.id, rejectedOnly.id), withoutDeal.ids())
        assertEquals(listOf(notJoinedWithDeal.id), notJoinedWithDealPage.ids())
    }

    @Test
    fun `숫자·하이픈·공백만인 검색어는 전화번호를 숫자만 견주고 이메일 칸도 검색어로 찾는다`() {
        // given
        val mobile = append("클래스101", phone = "010-1234-5678")
        val office = append("와디즈", phone = "+82 (02) 555-0101")
        val byEmail = append("셀리맥스", email = "Jiwoo@sellymax.com")

        // when
        val spaced = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "010 1234"), 0, 10)
        val hyphened = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "02-555"), 0, 10)
        val notContinuous = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "1234 9999"), 0, 10)
        val email = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "JIWOO@"), 0, 10)

        // then
        assertEquals(listOf(mobile.id), spaced.ids())
        assertEquals(listOf(office.id), hyphened.ids())
        assertEquals(emptyList<Long>(), notContinuous.ids())
        assertEquals(listOf(byEmail.id), email.ids())
    }

    @Test
    fun `계약은 연결 회원이 신청한 것만 붙고, 이메일만 같은 계약·연결 없는 행·끊은 연결에는 붙지 않으며 딜과 누적 거래액은 유료 광고 신청만 센다`() {
        // given
        val hanulMember = companyMember("hanul@class101.net", organizationName = "클래스101")
        val doyoonMember = companyMember("doyoon@wadiz.com", organizationName = "와디즈")
        val linked = append("클래스101", email = "Hanul@Class101.net")
        link(linked, hanulMember)
        val sameEmailOnly = append("클래스101", name = "김하늘", email = "hanul@class101.net")
        val unlinked = append("와디즈", email = "doyoon@wadiz.com")
        link(unlinked, doyoonMember)
        salesLeadMemberLinkManager.unlink(unlinked.requireId())
        val approved = contract(hanulMember, AdvertisementContractStatus.APPROVED, paymentAmount = 300_000)
        val requested = contract(hanulMember, AdvertisementContractStatus.REQUESTED, paymentAmount = 100_000, email = "other@class101.net")
        contract(null, AdvertisementContractStatus.APPROVED, paymentAmount = 500_000, email = "hanul@class101.net")
        contract(doyoonMember, AdvertisementContractStatus.APPROVED, paymentAmount = 700_000)
        val postingRequested = postingContract(hanulMember)
        val postingApproved = postingContract(hanulMember, approved = true, paymentAmount = 900_000)
        flush()

        // when
        val overviews = salesLeadReader.readOverviews(listOf(sameEmailOnly, linked, unlinked))

        // then
        assertEquals(listOf(sameEmailOnly.id, linked.id, unlinked.id), overviews.map { it.salesLead.id })
        assertEquals(emptyList<Long>(), overviews[0].contracts.map { it.contractId })
        assertEquals(listOf(postingApproved, postingRequested, requested, approved), overviews[1].contracts.map { it.contractId })
        assertEquals(listOf(requested), overviews[1].activeDeals.map { it.contractId })
        assertEquals(300_000L, overviews[1].totalPaymentAmount)
        assertEquals(emptyList<Long>(), overviews[2].contracts.map { it.contractId })
        assertEquals(0L, overviews[2].totalPaymentAmount)
    }

    @Test
    fun `어드민 등록 계약도 유료 계약이라 승인이면 누적 거래액에, 신청·협의 중이면 진행 중 딜에 센다`() {
        // given
        val member = companyMember("hanul@class101.net", organizationName = "클래스101")
        val linked = append("클래스101", email = "hanul@class101.net")
        link(linked, member)
        val approved = adminContract(member, paymentAmount = 400_000)
        val negotiating = adminContract(member, paymentAmount = 200_000, status = AdvertisementContractStatus.NEGOTIATING)
        val paidForm = contract(member, AdvertisementContractStatus.APPROVED, paymentAmount = 300_000)
        flush()

        // when
        val overview = salesLeadReader.readOverviews(listOf(linked)).single()

        // then
        assertEquals(listOf(paidForm, negotiating, approved), overview.contracts.map { it.contractId })
        assertEquals(listOf(negotiating), overview.activeDeals.map { it.contractId })
        assertEquals(700_000L, overview.totalPaymentAmount)
    }

    @Test
    fun `진행 중·완료 계약도 승인 계약이라 누적 거래액에 센다`() {
        // given
        val member = companyMember("hanul@class101.net", organizationName = "클래스101")
        val linked = append("클래스101", email = "hanul@class101.net")
        link(linked, member)
        adminContract(member, paymentAmount = 400_000, status = AdvertisementContractStatus.IN_PROGRESS)
        adminContract(member, paymentAmount = 200_000, status = AdvertisementContractStatus.COMPLETED)
        adminContract(member, paymentAmount = 100_000, status = AdvertisementContractStatus.REJECTED)
        flush()

        // when
        val overview = salesLeadReader.readOverviews(listOf(linked)).single()

        // then
        assertEquals(emptyList<Long>(), overview.activeDeals.map { it.contractId })
        assertEquals(600_000L, overview.totalPaymentAmount)
    }

    @Test
    fun `필터 칩 숫자는 칩 조건을 빼고 구분·검색어 조건만 걸어 센다`() {
        // given
        companyMember("hr@class101.net", organizationName = "클래스101", businessNumber = "1234567890")
        val customerMember = companyMember("ceo@class101.net", organizationName = "클래스101")
        link(append("클래스101", kind = SalesLeadKind.CUSTOMER), customerMember)
        contract(customerMember, AdvertisementContractStatus.NEGOTIATING)
        append("와디즈", kind = SalesLeadKind.CUSTOMER, email = "hr@class101.net")
        append("셀리맥스", kind = SalesLeadKind.CUSTOMER, email = "jiwoo@sellymax.com", businessNumber = "123-45-67890")
        contract(null, AdvertisementContractStatus.NEGOTIATING, email = "jiwoo@sellymax.com")
        append("하이퍼앰", kind = SalesLeadKind.LEAD, email = "hr@class101.net")
        flush()

        // when
        val counts = salesLeadReader.countFilters(
            SalesLeadManagementSearchCondition(kind = SalesLeadKind.CUSTOMER, joined = true, hasActiveDeal = false),
        )

        // then
        assertEquals(
            SalesLeadFilterCountDto(total = 3, joined = 1, notJoined = 2, activeDeal = 1, candidate = 1, companyCandidate = 1),
            counts,
        )
    }

    @Test
    fun `회원 후보의 이메일 근거는 이메일 칸만 보고 연락처 칸의 이메일은 보지 않는다`() {
        // given
        val memberId = companyMember("hr@class101.net", organizationName = "클래스101")
        val byEmail = append("와디즈", email = "HR@class101.net")
        val byContact = append("셀리맥스", contact = "hr@class101.net")
        flush()

        // when
        val emailMatch = salesLeadMemberReader.readMatch(byEmail)
        val contactMatch = salesLeadMemberReader.readMatch(byContact)
        val statuses = salesLeadMemberReader.readAllStatuses()

        // then
        assertEquals(listOf(memberId), emailMatch.candidates.map { it.member.userId })
        assertTrue(SalesLeadMemberMatchReason.EMAIL in emailMatch.candidates.single().reasons)
        assertEquals(SalesLeadMemberStatus.NONE, contactMatch.status)
        assertEquals(SalesLeadMemberStatus.CANDIDATE, statuses[byEmail.id])
        assertEquals(SalesLeadMemberStatus.NONE, statuses[byContact.id])
    }

    @Test
    fun `같은 회사는 구분과 상관없이 회사명이 같은 다른 행을 등록 역순으로 주고 삭제한 행은 뺀다`() {
        // given
        val target = append("클래스101")
        val customer = append("(주) 클래스101", kind = SalesLeadKind.CUSTOMER)
        val lead = append("클래스 101")
        append("와디즈")
        salesLeadManager.delete(append("클래스101"), NOW)

        // when
        val sameCompany = salesLeadReader.readSameCompany(target)

        // then
        assertEquals(listOf(lead.id, customer.id), sameCompany.map { it.id })
    }

    @Test
    fun `단계를 넘기지 않고 만든 리드는 고정 첫 단계다`() {
        // when
        val appended = salesLeadAppender.append(fields("클래스101"), SalesLeadKind.LEAD)
        val imported = salesLeadAppender.appendAll(
            listOf(
                SalesLeadImportDto(2, fields("와디즈"), contact = null, SalesLeadKind.CUSTOMER, stageOptionId = null, record = null, scheduled = null),
                SalesLeadImportDto(3, fields("셀리맥스"), contact = null, SalesLeadKind.LEAD, stageOptionId = contacted, record = null, scheduled = null),
            ),
        )

        // then
        assertEquals(notStarted, salesLeadReader.read(appended.requireId()).stageOptionId)
        assertEquals(listOf(notStarted, contacted), imported.map { it.stageOptionId })
        assertEquals(listOf(SalesLeadKind.CUSTOMER, SalesLeadKind.LEAD), imported.map { it.kind })
    }

    @Test
    fun `출처는 옵션 식별자로 저장하고 전체 교체에서 넘기지 않으면 지운다`() {
        // given
        val source = option(SalesOptionKind.SOURCE, "콜드콜")
        val lead = salesLeadAppender.append(fields("클래스101").copy(sourceOptionId = source), SalesLeadKind.LEAD)
        flush()
        val saved = salesLeadReader.read(lead.requireId())
        val savedSource = saved.sourceOptionId

        // when
        salesLeadManager.replace(saved, fields("클래스101"))
        flush()

        // then
        assertEquals(source, savedSource)
        assertEquals(null, salesLeadReader.read(lead.requireId()).sourceOptionId)
    }

    @Test
    fun `사용자 속성 값은 JSON 칸에 저장해 다시 읽고 합칠 때 지운 키는 남지 않는다`() {
        // given
        val lead = append("클래스101")
        salesLeadManager.mergeCustomFields(
            lead,
            mapOf("c_priority" to "o_high", "c_budget" to 1200000, "c_checked" to true, "c_tags" to listOf("o_a", "o_b")),
            CUSTOM_FIELD_TABLE,
            ::fail,
        )
        flush()

        // when
        val saved = salesLeadReader.read(lead.requireId())
        val savedValues = saved.customFieldValues()
        salesLeadManager.mergeCustomFields(saved, mapOf("c_checked" to null, "c_memo" to "예산 확인"), CUSTOM_FIELD_TABLE, ::fail)
        flush()

        // then
        assertEquals(
            mapOf("c_priority" to "o_high", "c_budget" to 1200000, "c_checked" to true, "c_tags" to listOf("o_a", "o_b")),
            savedValues,
        )
        assertEquals(
            mapOf("c_priority" to "o_high", "c_budget" to 1200000, "c_tags" to listOf("o_a", "o_b"), "c_memo" to "예산 확인"),
            salesLeadReader.read(lead.requireId()).customFieldValues(),
        )
        assertEquals(emptyMap<String, Any>(), salesLeadReader.read(append("와디즈").requireId()).customFieldValues())
    }

    @Test
    fun `사용자 속성 값이 표 문서에 맞지 않으면 아무 키도 합치지 않는다`() {
        // given
        val lead = append("클래스101")
        salesLeadManager.mergeCustomFields(lead, mapOf("c_memo" to "첫 미팅"), CUSTOM_FIELD_TABLE, ::fail)
        flush()
        val saved = salesLeadReader.read(lead.requireId())

        // when
        val field = try {
            salesLeadManager.mergeCustomFields(saved, mapOf("c_memo" to "바꾼 메모", "c_budget" to "많음"), CUSTOM_FIELD_TABLE) { field, _ ->
                throw InvalidCustomField(field)
            }
            null
        } catch (exception: InvalidCustomField) {
            exception.field
        }
        flush()

        // then
        assertEquals("values.c_budget", field)
        assertEquals(mapOf("c_memo" to "첫 미팅"), salesLeadReader.read(lead.requireId()).customFieldValues())
    }

    private class InvalidCustomField(val field: String) : RuntimeException()

    private fun fail(field: String, reason: String): Nothing = throw AssertionError("$field $reason")

    private fun append(
        companyName: String,
        name: String? = "담당자",
        contact: String? = null,
        kind: SalesLeadKind = SalesLeadKind.LEAD,
        stageOptionId: Long? = null,
        email: String? = null,
        phone: String? = null,
        businessNumber: String? = null,
        managerUserId: Long? = null,
    ): SalesLead {
        val salesLead = salesLeadAppender.append(
            fields(companyName, name).copy(
                email = email,
                phone = phone,
                businessNumber = businessNumber,
                managerUserId = managerUserId,
            ),
            kind,
            stageOptionId,
        )
        // 그 밖의 연락처는 추가 연락수단 줄로 둔다(LC-3706).
        contact?.let { salesLeadContactRepository.save(SalesLeadContact(salesLead.requireId(), etcChannel, it, 0)) }
        return salesLead
    }

    private fun fields(companyName: String, name: String? = "담당자") = SalesLeadFieldsDto(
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

    /** 기업 회원과 기업 정보를 만들고 회원 식별자를 준다. */
    private fun companyMember(
        email: String,
        organizationName: String,
        withdrawn: Boolean = false,
        businessNumber: String? = null,
    ): Long {
        val user = User.ofCompany(email = email, encodedPassword = "encoded", joinedAt = NOW)
        if (withdrawn) user.withdraw(NOW)
        entityManager.persist(user)
        val userId = checkNotNull(user.id)
        entityManager.persist(
            CompanyProfile(
                userId = userId,
                organizationName = organizationName,
                managerName = "김담당",
                businessNumberType = businessNumber?.let { CompanyBusinessNumberType.BUSINESS_REGISTRATION },
                businessNumber = businessNumber,
            ),
        )
        return userId
    }

    /** 광고 신청 폼 계약을 만들고 계약 식별자를 준다. [userId]가 null이면 비회원 신청이다. */
    private fun contract(
        userId: Long?,
        status: AdvertisementContractStatus,
        paymentAmount: Int? = null,
        email: String = "manager@example.com",
    ): Long {
        val contract = AdvertisementContract(
            source = AdvertisementContractSource.APPLICATION_FORM,
            status = status,
            userId = userId,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            targetId = null,
            companyName = "렛츠커리어",
            contractName = "브랜드 마케팅 인턴 모집",
            recruitmentTitle = "브랜드 마케팅 인턴 모집",
            recruitmentUrl = "https://example.com/recruit",
            recruitmentDeadline = LocalDate.of(2026, 12, 20),
            purpose = AdvertisementContractPurpose.FAST_APPLICANTS,
            budgetAmount = null,
            categories = emptySet(),
            scheduleRequest = null,
            advertisementRequest = null,
            managerName = "김담당",
            email = email,
            phoneNumber = "010-1234-5678",
            businessNumberType = null,
            businessNumber = null,
            invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE,
            creativeMethod = AdvertisementContractCreativeMethod.REQUEST_PRODUCTION,
        )
        contract.changePaymentAmount(paymentAmount)
        entityManager.persist(contract)
        return checkNotNull(contract.id)
    }

    /** 어드민 등록 계약을 만들고 계약 식별자를 준다. 어드민 계약은 승인으로 시작한다. */
    private fun adminContract(userId: Long, paymentAmount: Int?, status: AdvertisementContractStatus? = null): Long {
        val contract = AdvertisementContract.createByAdmin(
            userId = userId,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            companyName = "렛츠커리어",
            contractName = "세일즈가 만든 광고",
            recruitmentTitle = "세일즈가 만든 광고",
            recruitmentUrl = null,
            managerName = null,
            email = null,
            phoneNumber = null,
            paymentAmount = paymentAmount,
        )
        status?.let(contract::changeStatus)
        entityManager.persist(contract)
        return checkNotNull(contract.id)
    }

    /** 비즈니스 공고 등록 계약을 만들고 계약 식별자를 준다. [approved]면 공고 검수 승인을 따라 승인이다. */
    private fun postingContract(userId: Long, approved: Boolean = false, paymentAmount: Int? = null): Long {
        val contract = AdvertisementContract.ofCompanyPosting(
            userId = userId,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            targetId = ++postingTargetId,
            companyName = "렛츠커리어",
            recruitmentTitle = "등록한 공고",
            recruitmentDeadline = null,
        )
        if (approved) contract.followReview(ContentReviewStatus.APPROVED)
        contract.changePaymentAmount(paymentAmount)
        entityManager.persist(contract)
        return checkNotNull(contract.id)
    }

    private fun link(salesLead: SalesLead, userId: Long) = salesLeadMemberLinkManager.link(salesLead.requireId(), userId)

    private fun flush() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun SalesLeadPageDto.ids(): List<Long?> = items.map { it.salesLead.id }

    private fun stage(name: String, sortOrder: Int, fixedFirst: Boolean = false): Long =
        checkNotNull(salesOptionRepository.save(SalesOption(SalesOptionKind.STAGE, name, sortOrder, fixedFirst)).id)

    private fun option(kind: SalesOptionKind, name: String): Long =
        checkNotNull(salesOptionRepository.save(SalesOption(kind, name, 0, fixedFirst = false)).id)

    private fun SalesLead.requireId(): Long = checkNotNull(id)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 30, 10, 0)

        val CUSTOM_FIELD_TABLE = SalesBoardTable(
            listOf(
                SalesBoardTableProperty(
                    "c_priority",
                    "우선순위",
                    SalesBoardTablePropertyType.SELECT,
                    listOf(SalesBoardTablePropertyOption("o_high", "높음")),
                ),
                SalesBoardTableProperty("c_budget", "예산", SalesBoardTablePropertyType.NUMBER, emptyList()),
                SalesBoardTableProperty("c_checked", "예산 확인", SalesBoardTablePropertyType.CHECKBOX, emptyList()),
                SalesBoardTableProperty(
                    "c_tags",
                    "태그",
                    SalesBoardTablePropertyType.MULTI_SELECT,
                    listOf(SalesBoardTablePropertyOption("o_a", "가"), SalesBoardTablePropertyOption("o_b", "나")),
                ),
                SalesBoardTableProperty("c_memo", "메모", SalesBoardTablePropertyType.TEXT, emptyList()),
            ),
            emptyMap(),
        )
    }
}
