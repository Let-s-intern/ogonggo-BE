package com.ogonggo.core.salesboardtable.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.salesboardtable.persistence.SalesBoardTableJpaRepository
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(SalesBoardTableReader::class, SalesBoardTableManager::class)
internal class SalesBoardTablePersistenceTest @Autowired constructor(
    private val salesBoardTableReader: SalesBoardTableReader,
    private val salesBoardTableManager: SalesBoardTableManager,
    private val salesBoardTableRepository: SalesBoardTableJpaRepository,
    private val entityManager: EntityManager,
) {

    @Test
    fun `저장한 적이 없으면 속성도 뷰 설정도 빈 문서다`() {
        // when
        val table = salesBoardTableReader.read()

        // then
        assertEquals(emptyList<SalesBoardTableProperty>(), table.properties)
        assertEquals(emptyMap<String, Any?>(), table.viewSettings)
        assertEquals(0L, salesBoardTableRepository.count())
    }

    @Test
    fun `속성 정의와 뷰 설정을 저장해 다시 읽고, 다시 저장하면 한 행을 통째로 바꾼다`() {
        // given
        val priority = SalesBoardTableProperty(
            "c_priority",
            "우선순위",
            SalesBoardTablePropertyType.SELECT,
            listOf(SalesBoardTablePropertyOption("o_high", "높음"), SalesBoardTablePropertyOption("o_low", "낮음")),
        )
        val budget = SalesBoardTableProperty("c_budget", "예산", SalesBoardTablePropertyType.NUMBER, emptyList())
        val view = mapOf(
            "order" to listOf("c_priority", "companyName"),
            "hidden" to listOf("source"),
            "sorts" to listOf(mapOf("key" to "c_budget", "direction" to "desc")),
            "filters" to listOf(mapOf("id" to "f_1", "key" to "c_priority", "operator" to "is", "value" to "o_high")),
            "widths" to mapOf("c_priority" to 160),
        )
        salesBoardTableManager.replace(listOf(priority, budget), view, ::fail)
        flush()

        // when
        val saved = salesBoardTableReader.read()
        val savedProperties = saved.properties
        val savedView = saved.viewSettings
        salesBoardTableManager.replace(listOf(budget), mapOf("order" to emptyList<String>()), ::fail)
        flush()

        // then
        assertEquals(listOf(priority, budget), savedProperties)
        assertEquals(view, savedView)
        assertEquals(listOf(budget), salesBoardTableReader.read().properties)
        assertEquals(mapOf("order" to emptyList<String>()), salesBoardTableReader.read().viewSettings)
        assertEquals(1L, salesBoardTableRepository.count())
    }

    private fun flush() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun fail(field: String, reason: String): Nothing = throw AssertionError("$field $reason")
}
