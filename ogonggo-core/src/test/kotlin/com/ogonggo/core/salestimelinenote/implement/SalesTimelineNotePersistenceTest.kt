package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionAppender
import com.ogonggo.core.salesoption.implement.SalesOptionManager
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteUpdateDto
import com.ogonggo.core.salestimelinenote.persistence.SalesTimelineNoteQueryRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration
import java.time.LocalDate

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    SalesTimelineNoteAppender::class,
    SalesTimelineNoteReader::class,
    SalesTimelineNoteManager::class,
    SalesTimelineNoteQueryRepository::class,
    SalesOptionReader::class,
    SalesOptionAppender::class,
    SalesOptionManager::class,
)
internal class SalesTimelineNotePersistenceTest @Autowired constructor(
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteManager: SalesTimelineNoteManager,
    private val salesOptionAppender: SalesOptionAppender,
    private val salesOptionManager: SalesOptionManager,
    private val entityManager: TestEntityManager,
) {

    @Test
    fun `단계 옵션 이름을 바꿔도 전에 남은 상태변경 메모의 단계 이름은 그대로다`() {
        // given
        val contacted = salesOptionAppender.append(SalesOptionKind.STAGE, "컨택")
        val meeting = salesOptionAppender.append(SalesOptionKind.STAGE, "미팅·제안")
        val note = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = LEAD_ID,
                noteType = SalesTimelineNoteType.STAGE_CHANGE,
                noteDate = LocalDate.of(2026, 12, 7),
                channelOptionIds = emptySet(),
                content = null,
                authorUserId = 7L,
                fromStage = contacted.name,
                toStage = meeting.name,
            ),
        )

        // when
        salesOptionManager.rename(contacted, "첫 연락")
        salesOptionManager.rename(meeting, "미팅")
        entityManager.flush()
        entityManager.clear()

        // then
        val found = salesTimelineNoteReader.read(LEAD_ID, checkNotNull(note.id))
        assertEquals("컨택" to "미팅·제안", found.fromStage to found.toStage)
    }

    @Test
    fun `메모 채널은 옵션 식별자 모음으로 저장하고 고치면 통째로 바뀐다`() {
        // given
        val note = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = LEAD_ID,
                noteType = SalesTimelineNoteType.RECORD,
                noteDate = LocalDate.of(2026, 12, 7),
                channelOptionIds = setOf(PHONE, EMAIL),
                content = "통화 뒤 메일",
                authorUserId = 7L,
            ),
        )
        entityManager.flush()
        entityManager.clear()
        val saved = salesTimelineNoteReader.read(LEAD_ID, checkNotNull(note.id))
        val savedChannels = saved.channelOptionIds

        // when
        salesTimelineNoteManager.replace(saved, SalesTimelineNoteUpdateDto(LocalDate.of(2026, 12, 8), setOf(MEETING), "미팅"))
        entityManager.flush()
        entityManager.clear()

        // then
        assertEquals(setOf(PHONE, EMAIL), savedChannels)
        assertEquals(setOf(MEETING), salesTimelineNoteReader.read(LEAD_ID, checkNotNull(note.id)).channelOptionIds)
    }

    @Test
    fun `메모에 붙은 딜과 그때 딜 이름을 저장하고, 딜을 바꾸거나 떼면 그대로 남는다`() {
        // given
        val change = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = LEAD_ID,
                noteType = SalesTimelineNoteType.DEAL_CHANGE,
                noteDate = LocalDate.of(2026, 12, 9),
                channelOptionIds = emptySet(),
                content = "딜 '취업 특강' 만듦",
                authorUserId = 7L,
                salesDealId = 5L,
                salesDealName = "취업 특강",
            ),
        )
        val scheduled = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = LEAD_ID,
                noteType = SalesTimelineNoteType.SCHEDULED,
                noteDate = LocalDate.of(2026, 12, 10),
                channelOptionIds = emptySet(),
                content = "제안서",
                authorUserId = 7L,
                salesDealId = 5L,
                salesDealName = "취업 특강",
            ),
        )
        entityManager.flush()
        entityManager.clear()

        // when
        salesTimelineNoteManager.changeSalesDeal(salesTimelineNoteReader.read(LEAD_ID, checkNotNull(scheduled.id)), null, null)
        entityManager.flush()
        entityManager.clear()

        // then
        val savedChange = salesTimelineNoteReader.read(LEAD_ID, checkNotNull(change.id))
        val savedScheduled = salesTimelineNoteReader.read(LEAD_ID, checkNotNull(scheduled.id))
        assertEquals(SalesTimelineNoteType.DEAL_CHANGE, savedChange.noteType)
        assertEquals(5L to "취업 특강", savedChange.salesDealId to savedChange.salesDealName)
        assertEquals(null to null, savedScheduled.salesDealId to savedScheduled.salesDealName)
    }

    private companion object {
        const val LEAD_ID = 1L
        const val PHONE = 11L
        const val EMAIL = 12L
        const val MEETING = 13L
    }
}
