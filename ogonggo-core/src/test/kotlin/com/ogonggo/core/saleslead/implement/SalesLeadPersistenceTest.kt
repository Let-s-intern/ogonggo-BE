package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContractQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration
import java.time.LocalDateTime

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    SalesLeadReader::class,
    SalesLeadAppender::class,
    SalesLeadManager::class,
    SalesLeadQueryRepository::class,
    SalesLeadContractQueryRepository::class,
    SalesLeadMemberReader::class,
    SalesLeadMemberQueryRepository::class,
    SalesOptionReader::class,
)
internal class SalesLeadPersistenceTest @Autowired constructor(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
    private val salesOptionRepository: SalesOptionJpaRepository,
) {

    private var notStarted: Long = 0
    private var contacted: Long = 0
    private var meeting: Long = 0

    @BeforeEach
    fun setUpStages() {
        notStarted = stage("시작 전", 0, fixedFirst = true)
        contacted = stage("컨택", 1)
        meeting = stage("미팅·제안", 2)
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
        assertEquals(listOf(companyOnly.id, byContact.id, byName.id, byCompany.id), all.salesLeads.map { it.id })
        assertEquals(listOf(byContact.id), keyword.salesLeads.map { it.id })
        assertEquals(listOf(byName.id, byCompany.id), keywordAcrossFields.salesLeads.map { it.id })
        assertEquals(listOf(byContact.id, byName.id), byStage.salesLeads.map { it.id })
    }

    @Test
    fun `고객사도 리드와 같은 테이블이라 목록·단계 수·조회에 함께 나온다`() {
        // given
        val customer = append("클래스101", kind = SalesLeadKind.CUSTOMER, stageOptionId = meeting)
        val lead = append("와디즈")

        // when
        val page = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)
        val counts = salesLeadReader.countByStage()
        val read = salesLeadReader.read(customer.requireId())

        // then
        assertEquals(listOf(lead.id, customer.id), page.salesLeads.map { it.id })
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
        val counts = salesLeadReader.countByStage()

        // then
        assertEquals(mapOf(notStarted to 1L, meeting to 1L), counts)
    }

    @Test
    fun `단계를 넘기지 않고 만든 리드는 고정 첫 단계다`() {
        // when
        val appended = salesLeadAppender.append(fields("클래스101"), SalesLeadKind.LEAD)
        val imported = salesLeadAppender.appendAll(
            listOf(
                SalesLeadImportDto(fields("와디즈"), SalesLeadKind.CUSTOMER, stageOptionId = null, record = null, scheduled = null),
                SalesLeadImportDto(fields("셀리맥스"), SalesLeadKind.LEAD, stageOptionId = contacted, record = null, scheduled = null),
            ),
        )

        // then
        assertEquals(notStarted, salesLeadReader.read(appended.requireId()).stageOptionId)
        assertEquals(listOf(notStarted, contacted), imported.map { it.stageOptionId })
        assertEquals(listOf(SalesLeadKind.CUSTOMER, SalesLeadKind.LEAD), imported.map { it.kind })
    }

    @Test
    fun `이미 있는 연락처는 대소문자를 가리지 않고 찾고 삭제한 리드는 보지 않는다`() {
        // given
        append("클래스101", contact = "Hanul@Class101.net")
        salesLeadManager.delete(append("와디즈", contact = "doyoon@wadiz.com"), NOW)

        // when
        val existing = salesLeadReader.readExistingContacts(listOf("hanul@class101.net", "DOYOON@wadiz.com", "new@eco.kr"))

        // then
        assertEquals(setOf("hanul@class101.net"), existing)
    }

    private fun append(
        companyName: String,
        name: String? = "담당자",
        contact: String? = null,
        kind: SalesLeadKind = SalesLeadKind.LEAD,
        stageOptionId: Long? = null,
    ): SalesLead = salesLeadAppender.append(fields(companyName, name, contact), kind, stageOptionId)

    private fun fields(companyName: String, name: String? = "담당자", contact: String? = null) = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        contactChannel = null,
        contact = contact,
        email = null,
        phone = null,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        managerUserId = null,
        memo = null,
    )

    private fun stage(name: String, sortOrder: Int, fixedFirst: Boolean = false): Long =
        checkNotNull(salesOptionRepository.save(SalesOption(SalesOptionKind.STAGE, name, sortOrder, fixedFirst)).id)

    private fun SalesLead.requireId(): Long = checkNotNull(id)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 30, 10, 0)
    }
}
