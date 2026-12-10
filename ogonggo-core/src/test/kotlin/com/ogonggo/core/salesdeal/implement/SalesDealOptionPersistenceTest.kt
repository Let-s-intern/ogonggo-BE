package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import com.ogonggo.core.salesdeal.implement.dto.SalesDealAppendDto
import com.ogonggo.core.salesdeal.implement.dto.SalesDealFieldsDto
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
@Import(
    SalesDealReader::class,
    SalesDealAppender::class,
    SalesDealManager::class,
    SalesDealOptionReader::class,
    SalesDealOptionManager::class,
    SalesDealTableReader::class,
    SalesDealTableManager::class,
)
internal class SalesDealOptionPersistenceTest @Autowired constructor(
    private val salesDealOptionReader: SalesDealOptionReader,
    private val salesDealOptionManager: SalesDealOptionManager,
    private val salesDealTableReader: SalesDealTableReader,
    private val salesDealTableManager: SalesDealTableManager,
    private val salesDealAppender: SalesDealAppender,
    private val salesDealManager: SalesDealManager,
    private val entityManager: EntityManager,
) {

    @Test
    fun `저장한 적이 없으면 시작 값이고, 저장하면 목록을 통째로 바꾼다`() {
        // given
        val initial = salesDealOptionReader.read().stages
        val stages = listOf(SalesDealStage("NOT_STARTED", " 시작 전 ", false), SalesDealStage("s_new", "계약 검토", false))

        // when
        salesDealOptionManager.replace(stages, ::fail)
        flush()

        // then
        assertEquals(SalesDealOption.defaultStages(), initial)
        assertEquals(
            listOf(SalesDealStage("NOT_STARTED", "시작 전", false), SalesDealStage("s_new", "계약 검토", false)),
            salesDealOptionReader.read().stages,
        )
    }

    @Test
    fun `지우지 않은 딜이 쓰는 단계는 뺄 수 없고, 지운 딜만 쓰는 단계는 뺄 수 있다`() {
        // given
        salesDealAppender.append(deal("DONE"))
        val dropped = salesDealAppender.append(deal("DROP"))
        salesDealManager.delete(dropped, LocalDateTime.of(2026, 12, 9, 10, 0))
        flush()
        val withoutDone = SalesDealOption.defaultStages().filterNot { it.id == "DONE" }
        val withoutDrop = SalesDealOption.defaultStages().filterNot { it.id == "DROP" }

        // when
        val exception = assertThrows(InvalidValueException::class.java) { salesDealOptionManager.replace(withoutDone, ::fail) }
        salesDealOptionManager.replace(withoutDrop, ::fail)
        flush()

        // then
        assertEquals(SalesDealErrorCode.SALES_DEAL_STAGE_IN_USE, exception.errorCode)
        assertEquals(withoutDrop, salesDealOptionReader.read().stages)
    }

    @Test
    fun `딜 표 문서는 저장한 적이 없으면 빈 문서이고, 저장하면 이름을 다듬어 한 행을 통째로 바꾼다`() {
        // given
        val empty = salesDealTableReader.read()
        val type = SalesBoardTableProperty(
            "c_type",
            " 유형 ",
            SalesBoardTablePropertyType.SELECT,
            listOf(SalesBoardTablePropertyOption("o_edu", " 취업 교육 ")),
        )

        // when
        salesDealTableManager.replace(listOf(type), mapOf("hidden" to listOf("legacyId")), ::fail)
        flush()

        // then
        assertEquals(emptyList<SalesBoardTableProperty>(), empty.properties)
        val saved = salesDealTableReader.read()
        assertEquals("유형", saved.properties.single().name)
        assertEquals("취업 교육", saved.properties.single().options.single().name)
        assertEquals(mapOf("hidden" to listOf("legacyId")), saved.viewSettings)
    }

    @Test
    fun `딜 표 문서도 리드 표 문서와 같은 규칙으로 막는다`() {
        // when
        val violation = runCatching {
            salesDealTableManager.replace(
                listOf(SalesBoardTableProperty("type", "유형", SalesBoardTablePropertyType.TEXT, emptyList())),
                emptyMap(),
            ) { field, _ -> throw IllegalStateException(field) }
        }.exceptionOrNull()

        // then
        assertEquals("properties[0].id", violation?.message)
    }

    private fun deal(stageId: String) = SalesDealAppendDto(
        SalesDealFieldsDto(
            salesLeadId = 1,
            name = "딜 $stageId",
            stageId = stageId,
            periodStartDate = null,
            periodEndDate = null,
            managerUserId = null,
            memo = null,
            legacyId = null,
            paymentAmount = null,
            paid = false,
            paidDate = null,
        ),
        emptyMap(),
    )

    private fun flush() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun fail(field: String, reason: String): Nothing = throw AssertionError("$field $reason")
}
