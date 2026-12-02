package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadManagementSearchCondition
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberQueryRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadQueryRepository
import org.junit.jupiter.api.Assertions.assertEquals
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
    fun `이메일과 전화는 저장되고 검색어로 찾으며 통째로 바꾸면 보낸 값으로 바뀐다`() {
        // given
        val byEmail = append("클래스101", email = "Hanul@Class101.net", phone = "010-1111-2222")
        val byPhone = append("와디즈", phone = "010-3333-4444")
        append("셀리맥스")

        // when
        val emailHit = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "hanul@class"), 0, 10)
        val phoneHit = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(keyword = "3333-44"), 0, 10)
        salesLeadManager.replace(
            salesLeadReader.read(byPhone.requireId()),
            fields("와디즈", email = "doyoon@wadiz.com", phone = null),
        )
        val replaced = salesLeadReader.read(byPhone.requireId())

        // then
        assertEquals("Hanul@Class101.net", salesLeadReader.read(byEmail.requireId()).email)
        assertEquals("010-1111-2222", salesLeadReader.read(byEmail.requireId()).phone)
        assertEquals(listOf(byEmail.id), emailHit.salesLeads.map { it.id })
        assertEquals(listOf(byPhone.id), phoneHit.salesLeads.map { it.id })
        assertEquals("doyoon@wadiz.com", replaced.email)
        assertEquals(null, replaced.phone)
    }

    @Test
    fun `마지막 컨택일은 삭제하지 않은 기록 중 가장 늦은 날이고 기록이 없으면 비운다`() {
        // given
        val withActivities = append("클래스101")
        salesLeadAppender.appendActivity(withActivities.requireId(), SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 14), "콜드메일"))
        salesLeadAppender.appendActivity(withActivities.requireId(), SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 20), "통화"))
        val deletedLatest = salesLeadAppender.appendActivity(withActivities.requireId(), SalesLeadActivityAppendDto(LocalDate.of(2025, 11, 26), "미팅"))
        salesLeadManager.deleteActivity(deletedLatest, NOW)
        val withoutActivities = append("와디즈")

        // when
        val page = salesLeadReader.readManagementPage(SalesLeadManagementSearchCondition(), 0, 10)

        // then
        assertEquals(LocalDate.of(2025, 11, 20), page.lastContactedDates[withActivities.requireId()])
        assertEquals(null, page.lastContactedDates[withoutActivities.requireId()])
        assertEquals(listOf("통화", "콜드메일"), salesLeadReader.readActivities(withActivities.requireId()).map { it.content })
    }

    @Test
    fun `단계별 수는 모든 단계를 순서대로 주고 삭제한 리드는 세지 않는다`() {
        // given
        append("A")
        append("B", stage = SalesLeadStage.MEETING)
        salesLeadManager.delete(append("C", stage = SalesLeadStage.MEETING), NOW)
        append("D", stage = SalesLeadStage.CONTACT_FAILED)

        // when
        val counts = salesLeadReader.countByStage()

        // then
        assertEquals(SalesLeadStage.entries, counts.keys.toList())
        assertEquals(listOf(1L, 0L, 0L, 1L, 0L, 1L, 0L), counts.values.toList())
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

    @Test
    fun `이미 있는 값은 이메일 칸도 찾고 전화는 숫자만 남겨 주며 삭제한 리드는 보지 않는다`() {
        // given
        append("클래스101", email = "Hanul@Class101.net", phone = "010.1111.2222")
        salesLeadManager.delete(append("와디즈", email = "doyoon@wadiz.com", phone = "010-3333-4444"), NOW)

        // when
        val contacts = salesLeadReader.readExistingContacts(listOf("hanul@class101.net", "DOYOON@wadiz.com", "new@eco.kr"))
        val phones = salesLeadReader.readExistingPhoneDigits()

        // then
        assertEquals(setOf("hanul@class101.net"), contacts)
        assertEquals(setOf("01011112222"), phones)
    }

    private fun append(
        companyName: String,
        name: String? = "담당자",
        contact: String? = null,
        email: String? = null,
        phone: String? = null,
        stage: SalesLeadStage = SalesLeadStage.DISCOVERED,
    ): SalesLead = salesLeadAppender.append(fields(companyName, name, contact, email, phone, stage))

    private fun fields(
        companyName: String,
        name: String? = "담당자",
        contact: String? = null,
        email: String? = null,
        phone: String? = null,
        stage: SalesLeadStage = SalesLeadStage.DISCOVERED,
    ): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName,
        name = name,
        title = null,
        contactChannel = null,
        contact = contact,
        email = email,
        phone = phone,
        source = null,
        category = null,
        websiteUrl = null,
        businessNumber = null,
        stage = stage,
        nextActionDate = null,
        nextAction = null,
        memo = null,
    )

    private fun SalesLead.requireId(): Long = checkNotNull(id)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 30, 10, 0)
    }
}
