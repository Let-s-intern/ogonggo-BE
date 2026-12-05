package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.error.SalesLeadErrorCode
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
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
    SalesLeadMemberReader::class,
    SalesLeadMemberQueryRepository::class,
)
internal class SalesLeadPersistenceTest @Autowired constructor(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadAppender: SalesLeadAppender,
    private val salesLeadManager: SalesLeadManager,
) {

    @Test
    fun `목록은 삭제하지 않은 리드를 등록 역순으로 주고 단계와 검색어로 거른다`() {
        // given
        val byCompany = append("클래스101", name = "김하늘")
        val byName = append("와디즈", name = "이하늘", stage = SalesLeadStage.CONTACTED)
        val byContact = append("셀리맥스", name = "한지우", contact = "HANUL@sellymax.com", stage = SalesLeadStage.CONTACTED)
        val companyOnly = append("하이퍼앰", name = null)
        salesLeadManager.delete(append("클래스101", name = "삭제한 리드"), NOW)

        // when
        val all = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)
        val keyword = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "hanul"), 0, 10)
        val keywordAcrossFields = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "하늘"), 0, 10)
        val contacted = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(stage = SalesLeadStage.CONTACTED), 0, 10)

        // then
        assertEquals(4, all.totalElements)
        assertEquals(listOf(companyOnly.id, byContact.id, byName.id, byCompany.id), all.salesLeads.map { it.id })
        assertEquals(listOf(byContact.id), keyword.salesLeads.map { it.id })
        assertEquals(listOf(byName.id, byCompany.id), keywordAcrossFields.salesLeads.map { it.id })
        assertEquals(listOf(byContact.id, byName.id), contacted.salesLeads.map { it.id })
    }

    @Test
    fun `고객사로 보낸 리드는 목록·단계 수·조회에서 빠지지만 연락처 중복 검사에는 남는다`() {
        // given
        val converted = append("클래스101", contact = "hanul@class101.net", stage = SalesLeadStage.MEETING)
        salesLeadManager.convert(converted, 77L)
        val remaining = append("와디즈")

        // when
        val page = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)
        val counts = salesLeadReader.countByStage()
        val missing = assertThrows(EntityNotFoundException::class.java) { salesLeadReader.read(converted.requireId()) }
        val existing = salesLeadReader.readExistingContacts(listOf("HANUL@class101.net"))

        // then
        assertEquals(listOf(remaining.id), page.salesLeads.map { it.id })
        assertEquals(0L, counts[SalesLeadStage.MEETING])
        assertEquals(SalesLeadErrorCode.SALES_LEAD_NOT_FOUND, missing.errorCode)
        assertEquals(setOf("hanul@class101.net"), existing)
    }

    @Test
    fun `단계별 수는 모든 단계를 순서대로 주고 삭제한 리드는 세지 않는다`() {
        // given
        append("A")
        append("B", stage = SalesLeadStage.MEETING)
        salesLeadManager.delete(append("C", stage = SalesLeadStage.MEETING), NOW)

        // when
        val counts = salesLeadReader.countByStage()

        // then
        assertEquals(SalesLeadStage.entries, counts.keys.toList())
        assertEquals(listOf(1L, 0L, 0L, 1L, 0L), counts.values.toList())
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
        stage: SalesLeadStage = SalesLeadStage.DISCOVERED,
    ): SalesLead = salesLeadAppender.append(
        SalesLeadFieldsDto(
            companyName = companyName,
            name = name,
            title = null,
            contactChannel = null,
            contact = contact,
            source = null,
            category = null,
            websiteUrl = null,
            businessNumber = null,
            managerUserId = null,
            memo = null,
        ),
        stage,
    )

    private fun SalesLead.requireId(): Long = checkNotNull(id)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 30, 10, 0)
    }
}
