package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import com.ogonggo.core.user.implement.CompanyProfileAppender
import com.ogonggo.core.user.implement.UserAppender
import com.ogonggo.core.user.implement.dto.CompanyAccountAppendDto
import com.ogonggo.core.user.implement.dto.CompanyProfileAppendDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.time.LocalDateTime

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin-sales-lead-member-import;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminSalesLeadMemberImportServicePersistenceTest @Autowired constructor(
    private val service: AdminSalesLeadMemberImportService,
    private val salesLeadService: AdminSalesLeadService,
    private val userAppender: UserAppender,
    private val companyProfileAppender: CompanyProfileAppender,
    private val jdbcTemplate: JdbcTemplate,
) {

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_timeline_note_channel")
        jdbcTemplate.update("delete from sales_timeline_note")
        jdbcTemplate.update("delete from sales_lead_member_link")
        jdbcTemplate.update("delete from sales_lead_contact")
        jdbcTemplate.update("delete from sales_lead")
        jdbcTemplate.update("delete from sales_option")
        jdbcTemplate.update("delete from company_profiles")
        jdbcTemplate.update("delete from users")
        jdbcTemplate.update(
            "insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at) " +
                "values ('STAGE', '시작 전', 0, true, current_timestamp, current_timestamp)",
        )
    }

    @Test
    fun `리드에 없는 비즈니스 회원은 지우지 않은 행과 연결된 회원과 탈퇴 회원을 빼고 가입 역순으로 주며 비슷한 리드를 함께 준다`() {
        // given
        val linked = companyMember("hr@class101.net", "클래스101", "김하늘", joinedDay = 1)
        val linkedToDeleted = companyMember("doyoon@wadiz.com", "와디즈", "이도윤", joinedDay = 2)
        val withdrawn = companyMember("jiwoo@sellymax.com", "셀리맥스", "한지우", joinedDay = 3)
        val byName = companyMember("yujin@leaf.kr", "(주)리프마케팅", "최유진", joinedDay = 4)
        val byEmail = companyMember("login@hyperam.kr", "하이퍼앰", "박하나", joinedDay = 5, notificationEmail = "Hana@Hyperam.kr")
        val none = companyMember("eco@eco.kr", "에코마케팅", "정다운", joinedDay = 6)
        val class101 = create("클래스101", "김하늘")
        salesLeadService.linkMember(class101, linked)
        val wadiz = create("와디즈", "이도윤")
        salesLeadService.linkMember(wadiz, linkedToDeleted)
        salesLeadService.deleteSalesLead(wadiz)
        jdbcTemplate.update("update users set status = 'WITHDRAWN' where id = ?", withdrawn)
        val leaf = create("리프마케팅", "최유진")
        val hyperam = create("하이퍼앰 주식회사", "다른 사람", email = "hana@hyperam.kr")

        // when
        val page = service.getUnlinkedMembers(keyword = null, page = 0, size = 10)

        // then
        assertEquals(listOf(none, byEmail, byName, linkedToDeleted), page.items.map { it.userId })
        assertEquals(listOf(null, hyperam, leaf, null), page.items.map { it.similarSalesLeadId })
        assertEquals(4L, page.totalElements)
    }

    @Test
    fun `리드에 없는 비즈니스 회원은 기업명·담당자 이름·이메일로 찾고 쪽을 나눈다`() {
        // given
        val hanul = companyMember("hr@class101.net", "클래스101", "김하늘", joinedDay = 1)
        val doyoon = companyMember("doyoon@wadiz.com", "와디즈", "이도윤", joinedDay = 2, notificationEmail = "sales@wadiz.com")
        companyMember("eco@eco.kr", "에코마케팅", "정다운", joinedDay = 3)

        // when
        val byCompany = service.getUnlinkedMembers("CLASS", 0, 10)
        val byName = service.getUnlinkedMembers("하늘", 0, 10)
        val byNotificationEmail = service.getUnlinkedMembers("sales@", 0, 10)
        val secondPage = service.getUnlinkedMembers(null, 1, 2)

        // then
        assertEquals(listOf(hanul), byCompany.items.map { it.userId })
        assertEquals(listOf(hanul), byName.items.map { it.userId })
        assertEquals(listOf(doyoon), byNotificationEmail.items.map { it.userId })
        assertEquals(listOf(hanul), secondPage.items.map { it.userId })
        assertEquals(3L to 2, secondPage.totalElements to secondPage.totalPages)
    }

    @Test
    fun `회원을 리드로 옮기면 비슷한 행에는 연결만 하고 없으면 회원 값으로 리드를 만들어 연결하며 연결된·없는·탈퇴 회원은 건너뛴다`() {
        // given
        val similar = companyMember("yujin@leaf.kr", "(주)리프마케팅", "최유진", joinedDay = 1)
        val fresh = companyMember(
            "login@class101.net",
            "클래스101",
            "김하늘",
            joinedDay = 2,
            notificationEmail = "hr@class101.net",
            managerTitle = "팀장",
            managerPhone = "010-1234-5678",
            homepageUrl = "https://class101.net",
        )
        val alreadyLinked = companyMember("doyoon@wadiz.com", "와디즈", "이도윤", joinedDay = 3)
        val withdrawn = companyMember("jiwoo@sellymax.com", "셀리맥스", "한지우", joinedDay = 4)
        jdbcTemplate.update("update users set status = 'WITHDRAWN' where id = ?", withdrawn)
        val leaf = create("리프마케팅", "최유진")
        salesLeadService.linkMember(create("와디즈", "이도윤"), alreadyLinked)

        // when
        val result = service.importMembers(listOf(similar, fresh, alreadyLinked, withdrawn, 999_999L))

        // then
        assertEquals(AdminSalesLeadMemberImportResult(createdCount = 1, linkedCount = 1, skippedCount = 3), result)
        assertEquals(similar, salesLeadService.getSalesLead(leaf).linkedMember?.userId)
        val created = salesLeadService.getSalesLeads(SalesLeadManagementSearchCondition(keyword = "클래스101"), 0, 10).items.single()
        assertEquals(
            listOf("클래스101", "김하늘", "팀장", "hr@class101.net", "010-1234-5678", "https://class101.net", "1234567890"),
            created.let { listOf(it.companyName, it.name, it.title, it.email, it.phone, it.websiteUrl, it.businessNumber) },
        )
        assertEquals(SalesLeadKind.LEAD to "시작 전", created.kind to created.stage.name)
        assertEquals(null to null, created.source to created.category)
        assertEquals(fresh, salesLeadService.getSalesLead(created.id).linkedMember?.userId)
        assertEquals(3L, salesLeadService.getSalesLeads(SalesLeadManagementSearchCondition(), 0, 10).totalElements)
        assertEquals(emptyList<Long>(), service.getUnlinkedMembers(null, 0, 10).items.map { it.userId })
    }

    private fun create(companyName: String, name: String, email: String? = null): Long = salesLeadService.createSalesLead(
        SalesLeadFieldsDto(
            companyName = companyName,
            name = name,
            title = null,
            email = email,
            phone = null,
            sourceOptionId = null,
            categoryOptionId = null,
            websiteUrl = null,
            businessNumber = null,
            managerUserId = null,
            memo = null,
        ),
        SalesLeadKind.LEAD,
        null,
    )

    private fun companyMember(
        email: String,
        organizationName: String,
        managerName: String,
        joinedDay: Int,
        notificationEmail: String? = null,
        managerTitle: String? = null,
        managerPhone: String? = null,
        homepageUrl: String? = null,
    ): Long {
        val userId = userAppender.appendCompany(CompanyAccountAppendDto(email, "encoded", JOINED_AT.plusDays(joinedDay.toLong()))).userId
        companyProfileAppender.append(
            CompanyProfileAppendDto(
                userId = userId,
                organizationName = organizationName,
                managerName = managerName,
                businessNumberType = CompanyBusinessNumberType.BUSINESS_REGISTRATION,
                businessNumber = "1234567890",
                managerTitle = managerTitle,
                managerPhone = managerPhone,
                homepageUrl = homepageUrl,
            ),
        )
        notificationEmail?.let { jdbcTemplate.update("update company_profiles set notification_email = ? where user_id = ?", it, userId) }
        return userId
    }

    private companion object {
        val JOINED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 1, 0, 0)
    }
}
