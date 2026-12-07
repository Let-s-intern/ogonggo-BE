package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.persistence.SalesLeadContactJpaRepository
import jakarta.persistence.EntityManager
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
@Import(SalesLeadContactReader::class, SalesLeadContactManager::class)
internal class SalesLeadContactPersistenceTest @Autowired constructor(
    private val salesLeadContactReader: SalesLeadContactReader,
    private val salesLeadContactManager: SalesLeadContactManager,
    private val salesLeadContactRepository: SalesLeadContactJpaRepository,
    private val entityManager: EntityManager,
) {

    @Test
    fun `추가 연락수단은 넘긴 순서대로 저장하고 행마다 순서대로 읽으며 줄이 없는 행은 빈 목록이다`() {
        // when
        salesLeadContactManager.replaceAll(1L, listOf(contact(LINKEDIN, "https://linkedin.com/in/hanul"), contact(KAKAO, "hanul")), NOW)
        salesLeadContactManager.replaceAll(2L, listOf(contact(KAKAO, "doyoon")), NOW)
        flush()

        // then
        val contacts = salesLeadContactReader.readAll(listOf(1L, 2L, 3L))
        assertEquals(
            mapOf(
                1L to listOf(LINKEDIN to "https://linkedin.com/in/hanul", KAKAO to "hanul"),
                2L to listOf(KAKAO to "doyoon"),
                3L to emptyList(),
            ),
            contacts.mapValues { (_, lines) -> lines.map { it.channelOptionId to it.value } },
        )
        assertEquals(listOf(0, 1), contacts.getValue(1L).map { it.sortOrder })
    }

    @Test
    fun `목록을 바꾸면 같은 자리의 줄은 고쳐 쓰고 넘친 줄은 지우며 지운 줄은 읽지 않는다`() {
        // given
        salesLeadContactManager.replaceAll(1L, listOf(contact(LINKEDIN, "a"), contact(KAKAO, "b"), contact(KAKAO, "c")), NOW)
        flush()

        // when
        salesLeadContactManager.replaceAll(1L, listOf(contact(KAKAO, "b2")), NOW)
        flush()
        salesLeadContactManager.replaceAll(1L, listOf(contact(KAKAO, "b2"), contact(LINKEDIN, "d")), NOW)
        flush()

        // then
        assertEquals(listOf(KAKAO to "b2", LINKEDIN to "d"), salesLeadContactReader.readAll(listOf(1L)).getValue(1L).map { it.channelOptionId to it.value })
        val all = salesLeadContactRepository.findAll()
        assertEquals(4, all.size)
        assertEquals(2, all.count { it.deletedAt != null })
    }

    @Test
    fun `빈 목록으로 바꾸면 모든 줄을 지우고 21줄은 넣을 수 없다`() {
        // given
        salesLeadContactManager.replaceAll(1L, listOf(contact(LINKEDIN, "a")), NOW)
        flush()

        // when
        salesLeadContactManager.replaceAll(1L, emptyList(), NOW)
        flush()

        // then
        assertEquals(emptyList<SalesLeadContact>(), salesLeadContactReader.readAll(listOf(1L)).getValue(1L))
        assertThrows(IllegalArgumentException::class.java) {
            salesLeadContactManager.replaceAll(1L, List(SalesLeadContact.MAX_PER_SALES_LEAD + 1) { contact(KAKAO, "id$it") }, NOW)
        }
    }

    @Test
    fun `추가 연락수단 값은 비울 수 없고 255자를 넘을 수 없다`() {
        assertThrows(IllegalArgumentException::class.java) { SalesLeadContact(1L, KAKAO, " ", 0) }
        assertThrows(IllegalArgumentException::class.java) {
            SalesLeadContact(1L, KAKAO, "a".repeat(SalesLeadContact.MAX_VALUE_LENGTH + 1), 0)
        }
        SalesLeadContact(1L, KAKAO, "a".repeat(SalesLeadContact.MAX_VALUE_LENGTH), 0)
    }

    private fun contact(channelOptionId: Long, value: String) = SalesLeadContactDto(channelOptionId, value)

    private fun flush() {
        entityManager.flush()
        entityManager.clear()
    }

    private companion object {
        const val LINKEDIN = 31L
        const val KAKAO = 32L
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    }
}
