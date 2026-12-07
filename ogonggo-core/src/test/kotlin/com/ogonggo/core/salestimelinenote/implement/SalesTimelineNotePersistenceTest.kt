package com.ogonggo.core.salestimelinenote.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionAppender
import com.ogonggo.core.salesoption.implement.SalesOptionManager
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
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
    SalesTimelineNoteQueryRepository::class,
    SalesOptionReader::class,
    SalesOptionAppender::class,
    SalesOptionManager::class,
)
internal class SalesTimelineNotePersistenceTest @Autowired constructor(
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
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
                channels = emptySet(),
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

    private companion object {
        const val LEAD_ID = 1L
    }
}
