package com.ogonggo.core.salesoption.implement

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.persistence.SalesLeadContactJpaRepository
import com.ogonggo.core.saleslead.persistence.SalesLeadJpaRepository
import com.ogonggo.core.salesoption.domain.SalesOption
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import com.ogonggo.core.salesoption.persistence.SalesOptionJpaRepository
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteJpaRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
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
    SalesOptionReader::class,
    SalesOptionAppender::class,
    SalesOptionManager::class,
)
internal class SalesOptionPersistenceTest @Autowired constructor(
    private val salesOptionReader: SalesOptionReader,
    private val salesOptionAppender: SalesOptionAppender,
    private val salesOptionManager: SalesOptionManager,
    private val salesOptionRepository: SalesOptionJpaRepository,
    private val salesLeadRepository: SalesLeadJpaRepository,
    private val salesLeadContactRepository: SalesLeadContactJpaRepository,
    private val salesTimelineNoteRepository: SalesTimelineNoteJpaRepository,
) {

    @Test
    fun `추가한 옵션은 그 종류의 맨 뒤에 붙는다`() {
        // given
        val coldMail = salesOptionAppender.append(SalesOptionKind.SOURCE, "콜드 메일")
        val coldCall = salesOptionAppender.append(SalesOptionKind.SOURCE, "콜드콜")

        // when
        val research = salesOptionAppender.append(SalesOptionKind.SOURCE, " 리서치 ")

        // then
        assertEquals(listOf(0, 1, 2), listOf(coldMail, coldCall, research).map { it.sortOrder })
        assertEquals("리서치", research.name)
        assertEquals(listOf("콜드 메일", "콜드콜", "리서치"), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.name })
    }

    @Test
    fun `전체 목록은 종류 정의 순서, 그 안에서 정렬 순서다`() {
        // given
        salesOptionAppender.append(SalesOptionKind.CONTACT_CHANNEL, "이메일")
        salesOptionAppender.append(SalesOptionKind.SOURCE, "콜드 메일")
        fixedFirstStage()
        salesOptionAppender.append(SalesOptionKind.STAGE, "컨택")

        // when
        val all = salesOptionReader.readAll()

        // then
        assertEquals(listOf("시작 전", "컨택", "콜드 메일", "이메일"), all.map { it.name })
    }

    @Test
    fun `순서 변경은 넘긴 순서대로 다시 매긴다`() {
        // given
        val (a, b, c) = appendSources("A", "B", "C")

        // when
        val reordered = salesOptionManager.reorder(SalesOptionKind.SOURCE, listOf(c.requireId(), a.requireId(), b.requireId()))

        // then
        assertEquals(listOf("C", "A", "B"), reordered.map { it.name })
        assertEquals(listOf("C", "A", "B"), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.name })
        assertEquals(listOf(0, 1, 2), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.sortOrder })
    }

    @Test
    fun `순서 변경에 빠지거나 남거나 겹치는 id가 있으면 막는다`() {
        // given
        val (a, b, c) = appendSources("A", "B", "C")
        val otherKind = salesOptionAppender.append(SalesOptionKind.CONTACT_CHANNEL, "전화")
        val requests = listOf(
            listOf(a.requireId(), b.requireId()),
            listOf(a.requireId(), b.requireId(), c.requireId(), otherKind.requireId()),
            listOf(a.requireId(), b.requireId(), c.requireId(), c.requireId()),
            listOf(a.requireId(), b.requireId(), otherKind.requireId()),
        )

        requests.forEach { ids ->
            // when
            val exception = assertThrows(InvalidValueException::class.java) {
                salesOptionManager.reorder(SalesOptionKind.SOURCE, ids)
            }

            // then
            assertEquals(SalesOptionErrorCode.SALES_OPTION_ORDER_MISMATCH, exception.errorCode, "ids=$ids")
        }
        assertEquals(listOf("A", "B", "C"), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.name })
    }

    @Test
    fun `고정 첫 단계를 맨 앞이 아닌 곳으로 옮길 수 없다`() {
        // given
        val fixedFirst = fixedFirstStage()
        val contacted = salesOptionAppender.append(SalesOptionKind.STAGE, "컨택")

        // when
        val exception = assertThrows(InvalidValueException::class.java) {
            salesOptionManager.reorder(SalesOptionKind.STAGE, listOf(contacted.requireId(), fixedFirst.requireId()))
        }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST, exception.errorCode)
        assertEquals(listOf("시작 전", "컨택"), salesOptionReader.readAll(SalesOptionKind.STAGE).map { it.name })
    }

    @Test
    fun `같은 종류에는 같은 이름을 둘 수 없지만 다른 종류에는 둘 수 있다`() {
        // given
        salesOptionAppender.append(SalesOptionKind.SOURCE, "기타")

        // when
        val exception = assertThrows(ConflictException::class.java) {
            salesOptionAppender.append(SalesOptionKind.SOURCE, " 기타 ")
        }
        val otherKind = salesOptionAppender.append(SalesOptionKind.CONTACT_CHANNEL, "기타")

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NAME_DUPLICATED, exception.errorCode)
        assertEquals("기타", otherKind.name)
    }

    @Test
    fun `이름 바꾸기는 같은 종류의 다른 옵션 이름과 겹치면 막고 자기 이름은 그대로 둘 수 있다`() {
        // given
        val (a, b) = appendSources("A", "B")

        // when
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.rename(b, "A") }
        salesOptionManager.rename(a, " A ")
        salesOptionManager.rename(b, "B2")

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NAME_DUPLICATED, exception.errorCode)
        assertEquals(listOf("A", "B2"), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.name })
    }

    @Test
    fun `지운 옵션의 이름은 다시 쓸 수 있다`() {
        // given
        val deleted = salesOptionAppender.append(SalesOptionKind.SOURCE, "리서치")
        salesOptionManager.delete(deleted, NOW)

        // when
        val reused = salesOptionAppender.append(SalesOptionKind.SOURCE, "리서치")

        // then
        assertEquals(listOf(reused.id), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.id })
    }

    @Test
    fun `지운 옵션은 목록에서 빠지고 조회하면 찾을 수 없다`() {
        // given
        val (kept, deleted) = appendSources("A", "B")

        // when
        salesOptionManager.delete(deleted, NOW)

        // then
        assertEquals(listOf(kept.id), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.id })
        assertEquals(listOf(kept.id), salesOptionReader.readAll().map { it.id })
        val exception = assertThrows(EntityNotFoundException::class.java) { salesOptionReader.read(deleted.requireId()) }
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `삭제용 조회는 지운 옵션도 찾고 다시 지워도 처음 삭제 일시를 지킨다`() {
        // given
        val deleted = salesOptionAppender.append(SalesOptionKind.SOURCE, "리서치")
        salesOptionManager.delete(deleted, NOW)

        // when
        val found = salesOptionReader.readForDelete(deleted.requireId())
        salesOptionManager.delete(found, NOW.plusDays(1))

        // then
        assertEquals(deleted.id, found.id)
        assertEquals(NOW, salesOptionRepository.findById(deleted.requireId()).get().deletedAt)
    }

    @Test
    fun `삭제용 조회는 처음부터 없던 옵션이면 찾을 수 없다`() {
        val exception = assertThrows(EntityNotFoundException::class.java) { salesOptionReader.readForDelete(999_999L) }

        assertEquals(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `고정 첫 단계는 지울 수 없다`() {
        // given
        val fixedFirst = fixedFirstStage()

        // when
        val exception = assertThrows(InvalidValueException::class.java) { salesOptionManager.delete(fixedFirst, NOW) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST, exception.errorCode)
        assertEquals(fixedFirst.id, salesOptionReader.readFixedFirstStage().id)
    }

    @Test
    fun `다른 종류이거나 지운 옵션은 고를 수 없다`() {
        // given
        val source = salesOptionAppender.append(SalesOptionKind.SOURCE, "콜드콜")
        val deleted = salesOptionAppender.append(SalesOptionKind.SOURCE, "리서치")
        salesOptionManager.delete(deleted, NOW)

        // when
        val selected = salesOptionReader.readForSelection(SalesOptionKind.SOURCE, source.requireId())
        val wrongKind = assertThrows(InvalidValueException::class.java) {
            salesOptionReader.readForSelection(SalesOptionKind.CONTACT_CHANNEL, source.requireId())
        }
        val deletedOption = assertThrows(InvalidValueException::class.java) {
            salesOptionReader.readForSelection(SalesOptionKind.SOURCE, deleted.requireId())
        }

        // then
        assertEquals(source.id, selected.id)
        assertEquals(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE, wrongKind.errorCode)
        assertEquals(SalesOptionErrorCode.SALES_OPTION_UNAVAILABLE, deletedOption.errorCode)
    }

    @Test
    fun `지우지 않은 리드·고객사가 쓰는 단계는 지울 수 없다`() {
        // given
        fixedFirstStage()
        val contacted = salesOptionAppender.append(SalesOptionKind.STAGE, "컨택")
        saveLead(contacted.requireId(), SalesLeadKind.CUSTOMER)

        // when
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.delete(contacted, NOW) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_IN_USE, exception.errorCode)
        assertEquals(listOf("시작 전", "컨택"), salesOptionReader.readAll(SalesOptionKind.STAGE).map { it.name })
    }

    @Test
    fun `지운 행만 쓰는 단계는 지울 수 있다`() {
        // given
        fixedFirstStage()
        val onHold = salesOptionAppender.append(SalesOptionKind.STAGE, "보류")
        saveLead(onHold.requireId(), SalesLeadKind.LEAD, deleted = true)

        // when
        salesOptionManager.delete(onHold, NOW)

        // then
        assertNotNull(salesOptionRepository.findById(onHold.requireId()).get().deletedAt)
        assertEquals(listOf("시작 전"), salesOptionReader.readAll(SalesOptionKind.STAGE).map { it.name })
    }

    @Test
    fun `단계 사용 수는 넘긴 옵션마다 지우지 않은 행을 세고 쓰는 행이 없으면 0이다`() {
        // given
        val notStarted = fixedFirstStage().requireId()
        val contacted = salesOptionAppender.append(SalesOptionKind.STAGE, "컨택").requireId()
        val unused = salesOptionAppender.append(SalesOptionKind.STAGE, "보류").requireId()
        saveLead(notStarted, SalesLeadKind.LEAD)
        saveLead(contacted, SalesLeadKind.LEAD)
        saveLead(contacted, SalesLeadKind.CUSTOMER)
        saveLead(contacted, SalesLeadKind.LEAD, deleted = true)

        // when
        val counts = salesOptionReader.countUsages(SalesOptionKind.STAGE, listOf(notStarted, contacted, unused))

        // then
        assertEquals(mapOf(notStarted to 1L, contacted to 2L, unused to 0L), counts)
    }

    @Test
    fun `지우지 않은 행이 쓰는 출처는 지울 수 없고 지운 행만 쓰는 출처는 지울 수 있다`() {
        // given
        val stage = fixedFirstStage().requireId()
        val (used, deletedOnly) = appendSources("콜드콜", "리서치")
        saveLead(stage, SalesLeadKind.CUSTOMER, sourceOptionId = used.requireId())
        saveLead(stage, SalesLeadKind.LEAD, deleted = true, sourceOptionId = deletedOnly.requireId())

        // when
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.delete(used, NOW) }
        salesOptionManager.delete(deletedOnly, NOW)

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_IN_USE, exception.errorCode)
        assertEquals(listOf(used.id), salesOptionReader.readAll(SalesOptionKind.SOURCE).map { it.id })
    }

    @Test
    fun `추가 연락수단 사용 수는 지우지 않은 행의 지우지 않은 줄을 세고, 쓰는 줄이 있으면 지울 수 없다`() {
        // given
        val stage = fixedFirstStage().requireId()
        val linkedIn = salesOptionAppender.append(SalesOptionKind.CONTACT_CHANNEL, "링크드인")
        val kakao = salesOptionAppender.append(SalesOptionKind.CONTACT_CHANNEL, "카카오톡")
        val lead = saveLead(stage, SalesLeadKind.LEAD)
        val deletedLead = saveLead(stage, SalesLeadKind.LEAD, deleted = true)
        saveContact(lead, linkedIn, "https://linkedin.com/in/a")
        saveContact(lead, linkedIn, "https://linkedin.com/in/b")
        saveContact(lead, kakao, "hanul", deleted = true)
        saveContact(deletedLead, kakao, "doyoon")

        // when
        val usages = salesOptionReader.countUsages(SalesOptionKind.CONTACT_CHANNEL, listOf(linkedIn.requireId(), kakao.requireId()))
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.delete(linkedIn, NOW) }
        salesOptionManager.delete(kakao, NOW)

        // then
        assertEquals(mapOf(linkedIn.requireId() to 2L, kakao.requireId() to 0L), usages)
        assertEquals(SalesOptionErrorCode.SALES_OPTION_IN_USE, exception.errorCode)
        assertEquals(listOf(linkedIn.id), salesOptionReader.readAll(SalesOptionKind.CONTACT_CHANNEL).map { it.id })
    }

    @Test
    fun `지우지 않은 메모가 쓰는 메모 채널은 지울 수 없다`() {
        // given
        val call = salesOptionAppender.append(SalesOptionKind.NOTE_CHANNEL, "통화")
        val mail = salesOptionAppender.append(SalesOptionKind.NOTE_CHANNEL, "이메일")
        saveNote(setOf(call.requireId(), mail.requireId()))
        saveNote(setOf(call.requireId()))

        // when
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.delete(call, NOW) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_IN_USE, exception.errorCode)
        assertEquals(
            mapOf(call.requireId() to 2L, mail.requireId() to 1L),
            salesOptionReader.countUsages(SalesOptionKind.NOTE_CHANNEL, listOf(call.requireId(), mail.requireId())),
        )
    }

    @Test
    fun `카테고리 사용 수는 지우지 않은 행을 세고, 쓰는 행이 있으면 지울 수 없으며 지운 행만 쓰면 지울 수 있다`() {
        // given
        val stage = fixedFirstStage().requireId()
        val platform = salesOptionAppender.append(SalesOptionKind.CATEGORY, "교육 플랫폼")
        val agency = salesOptionAppender.append(SalesOptionKind.CATEGORY, "대행사")
        saveLead(stage, SalesLeadKind.LEAD, categoryOptionId = platform.requireId())
        saveLead(stage, SalesLeadKind.CUSTOMER, categoryOptionId = platform.requireId())
        saveLead(stage, SalesLeadKind.LEAD, deleted = true, categoryOptionId = agency.requireId())

        // when
        val usages = salesOptionReader.countUsages(SalesOptionKind.CATEGORY, listOf(platform.requireId(), agency.requireId()))
        val exception = assertThrows(ConflictException::class.java) { salesOptionManager.delete(platform, NOW) }
        salesOptionManager.delete(agency, NOW)

        // then
        assertEquals(mapOf(platform.requireId() to 2L, agency.requireId() to 0L), usages)
        assertEquals(SalesOptionErrorCode.SALES_OPTION_IN_USE, exception.errorCode)
        assertEquals(listOf(platform.id), salesOptionReader.readAll(SalesOptionKind.CATEGORY).map { it.id })
    }

    @Test
    fun `지운 메모만 쓰는 메모 채널은 지울 수 있다`() {
        // given
        val message = salesOptionAppender.append(SalesOptionKind.NOTE_CHANNEL, "문자·메신저")
        saveNote(setOf(message.requireId()), deleted = true)

        // when
        salesOptionManager.delete(message, NOW)

        // then
        assertNotNull(salesOptionRepository.findById(message.requireId()).get().deletedAt)
        assertEquals(emptyList<SalesOption>(), salesOptionReader.readAll(SalesOptionKind.NOTE_CHANNEL))
    }

    private fun saveLead(
        stageOptionId: Long,
        kind: SalesLeadKind,
        deleted: Boolean = false,
        sourceOptionId: Long? = null,
        categoryOptionId: Long? = null,
    ): SalesLead =
        salesLeadRepository.save(
            SalesLead(
                companyName = "클래스101",
                name = null,
                title = null,
                email = null,
                phone = null,
                sourceOptionId = sourceOptionId,
                categoryOptionId = categoryOptionId,
                websiteUrl = null,
                businessNumber = null,
                kind = kind,
                stageOptionId = stageOptionId,
                managerUserId = null,
                memo = null,
            ).apply { if (deleted) delete(NOW) },
        )

    private fun saveContact(salesLead: SalesLead, option: SalesOption, value: String, deleted: Boolean = false): SalesLeadContact =
        salesLeadContactRepository.save(
            SalesLeadContact(checkNotNull(salesLead.id), option.requireId(), value, 0).apply { if (deleted) delete(NOW) },
        )

    private fun saveNote(channelOptionIds: Set<Long>, deleted: Boolean = false): SalesTimelineNote =
        salesTimelineNoteRepository.save(
            SalesTimelineNote(
                targetId = 1L,
                noteType = SalesTimelineNoteType.RECORD,
                noteDate = LocalDate.of(2026, 12, 7),
                channelOptionIds = channelOptionIds,
                content = "통화",
                fromStage = null,
                toStage = null,
                authorUserId = null,
            ).apply { if (deleted) delete(NOW) },
        )

    private fun appendSources(vararg names: String): List<SalesOption> =
        names.map { salesOptionAppender.append(SalesOptionKind.SOURCE, it) }

    /** 고정 첫 단계는 시작 값 SQL로만 생기므로 테스트도 저장소로 바로 넣는다. */
    private fun fixedFirstStage(): SalesOption =
        salesOptionRepository.save(SalesOption(SalesOptionKind.STAGE, "시작 전", 0, fixedFirst = true))

    private fun SalesOption.requireId(): Long = checkNotNull(id)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 7, 10, 0)
    }
}
