package com.ogonggo.adminapi.advertisementcontract.business

import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealContractProductResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealContractResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCreateCommand
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealService
import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadService
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductPosition
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductAppender
import com.ogonggo.core.advertisementproduct.implement.dto.AdvertisementProductSaveDto
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.implement.CompanyProfileAppender
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.UserManager
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
import com.ogonggo.core.user.implement.dto.CompanyProfileAppendDto
import com.ogonggo.core.user.implement.dto.UserAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.time.LocalDate
import java.time.LocalDateTime

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin-advertisement-contract-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminAdvertisementContractServicePersistenceTest @Autowired constructor(
    private val service: AdminAdvertisementContractService,
    private val salesDealService: AdminSalesDealService,
    private val salesLeadService: AdminSalesLeadService,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val productAppender: AdvertisementProductAppender,
    private val userAppender: UserAppender,
    private val userManager: UserManager,
    private val companyProfileAppender: CompanyProfileAppender,
    private val jdbcTemplate: JdbcTemplate,
) {

    private var admin: Long = 0
    private var lead: Long = 0
    private var product: Long = 0

    @BeforeEach
    fun setUp() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_deal")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from sales_option")
        jdbcTemplate.update(
            "insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at) " +
                "values ('STAGE', '시작 전', 0, true, current_timestamp, current_timestamp)",
        )
        admin = userAppender.append(UserAppendDto(letsCareerUserId = System.nanoTime(), joinedAt = JOINED_AT)).userId
        userManager.changeRole(admin, UserRole.ADMIN)
        lead = salesLeadService.createSalesLead(leadFields(), SalesLeadKind.CUSTOMER, null)
        product = productAppender.append(
            AdvertisementProductSaveDto(
                category = AdvertisementProductCategory.BANNER,
                position = AdvertisementProductPosition.JOB_HOME_TOP_BANNER,
                name = "채용공고 홈 상단 배너",
                price = 300_000,
            ),
        )
    }

    @Test
    fun `딜을 주면 승인 상태 어드민 계약에 상품을 붙이고 리드의 연결 회원을 넣고 딜에 연결해 메모를 남기며, 딜은 계약의 결제와 상품 기간을 싣는다`() {
        // given
        val member = companyMember()
        salesLeadService.linkMember(lead, member)
        val dealId = salesDealService.createDeal(admin, deal())

        // when
        val contractId = service.createContract(admin, create(salesDealId = dealId, products = listOf(product(START, END))))

        // then
        val contract = service.getContract(contractId)
        assertEquals(AdvertisementContractSource.ADMIN to AdvertisementContractStatus.APPROVED, contract.source to contract.status)
        assertEquals(member, contract.userId)
        assertEquals(AdvertisementContractPromotionTarget.JOB, contract.promotionTarget)
        assertEquals(listOf(Triple(product, START, END)), contract.products.map { Triple(it.productId, it.startDate, it.endDate) })
        assertEquals(contractId, jdbcTemplate.queryForObject("select advertisement_contract_id from sales_deal where id = ?", Long::class.java, dealId))
        assertEquals(
            AdminSalesDealContractResult(
                id = contractId,
                companyName = "클래스101",
                contractName = "취업 특강 배너",
                recruitmentTitle = null,
                status = AdvertisementContractStatus.APPROVED,
                paymentAmount = 500_000,
                paid = false,
                paidDate = null,
                products = listOf(AdminSalesDealContractProductResult("채용공고 홈 상단 배너", START, END)),
            ),
            salesDealService.getDeal(dealId).advertisementContract,
        )
        assertEquals(
            "딜 '취업 특강' 광고 계약: 없음 → #$contractId 클래스101 · 취업 특강 배너",
            salesTimelineNoteReader.readAll(lead).maxBy { checkNotNull(it.id) }.content,
        )
    }

    @Test
    fun `딜이 없으면 회원 없이 만들고, 계약이 붙은 딜이면 409이고 계약을 만들지 않는다`() {
        // given
        val dealId = salesDealService.createDeal(admin, deal())
        service.createContract(admin, create(salesDealId = dealId))
        val before = contractCount()

        // when
        val standalone = service.createContract(admin, create(salesDealId = null))
        val conflict = assertThrows(ConflictException::class.java) { service.createContract(admin, create(salesDealId = dealId)) }

        // then
        assertNull(service.getContract(standalone).userId)
        assertEquals(SalesDealErrorCode.SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED, conflict.errorCode)
        assertEquals(before + 1, contractCount())
    }

    private fun contractCount(): Long =
        checkNotNull(jdbcTemplate.queryForObject("select count(*) from advertisement_contracts", Long::class.java))

    private fun create(salesDealId: Long?, products: List<AdminAdvertisementContractProductCommand> = emptyList()) =
        AdminAdvertisementContractCreateCommand(
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            companyName = "클래스101",
            contractName = "취업 특강 배너",
            recruitmentTitle = null,
            recruitmentUrl = null,
            managerName = null,
            email = null,
            phoneNumber = null,
            paymentAmount = 500_000,
            paid = false,
            paidDate = null,
            products = products,
            salesDealId = salesDealId,
        )

    private fun product(startDate: LocalDate, endDate: LocalDate) = AdminAdvertisementContractProductCommand(product, startDate, endDate)

    private fun deal() = AdminSalesDealCreateCommand(
        salesLeadId = lead,
        name = "취업 특강",
        stageId = null,
        managerUserId = null,
        memo = null,
        legacyId = null,
        customFields = emptyMap(),
    )

    private fun leadFields() = SalesLeadFieldsDto(
        companyName = "클래스101",
        name = "김하늘",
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

    private fun companyMember(): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto("hanul-${System.nanoTime()}@class101.net", "encoded", JOINED_AT)).userId
        companyProfileAppender.append(
            CompanyProfileAppendDto(
                userId = userId,
                organizationName = "클래스101",
                managerName = "김하늘",
                businessNumberType = null,
                businessNumber = null,
            ),
        )
        return userId
    }

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
        val START: LocalDate = LocalDate.of(2026, 12, 14)
        val END: LocalDate = LocalDate.of(2026, 12, 20)
    }
}
