package com.ogonggo.core.salesdeal.implement

import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.salesdeal.implement.dto.SalesDealAppendDto
import com.ogonggo.core.salesdeal.implement.dto.SalesDealFieldsDto
import jakarta.persistence.EntityManager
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
@Import(SalesDealReader::class, SalesDealAppender::class, SalesDealManager::class)
internal class SalesDealPersistenceTest @Autowired constructor(
    private val salesDealReader: SalesDealReader,
    private val salesDealAppender: SalesDealAppender,
    private val salesDealManager: SalesDealManager,
    private val entityManager: EntityManager,
) {

    @Test
    fun `딜의 결제와 사용자 속성 값을 저장해 다시 읽는다`() {
        // given
        val fields = fields(salesLeadId = 3, legacyId = "deal-001").copy(
            periodStartDate = LocalDate.of(2026, 6, 10),
            periodEndDate = LocalDate.of(2026, 6, 10),
            managerUserId = 7,
            memo = "6월 특강",
            paymentAmount = 1_200_000,
            paid = true,
            paidDate = LocalDate.of(2026, 6, 12),
        )
        val customFields = mapOf("c_type" to "o_edu", "c_tags" to listOf("o_a", "o_b"), "c_count" to 3)
        val id = checkNotNull(salesDealAppender.append(SalesDealAppendDto(fields, customFields)).id)
        flush()

        // when
        val saved = salesDealReader.read(id)

        // then
        assertEquals(
            fields,
            SalesDealFieldsDto(
                salesLeadId = saved.salesLeadId,
                name = saved.name,
                stageId = saved.stageId,
                periodStartDate = saved.periodStartDate,
                periodEndDate = saved.periodEndDate,
                managerUserId = saved.managerUserId,
                memo = saved.memo,
                legacyId = saved.legacyId,
                paymentAmount = saved.paymentAmount,
                paid = saved.paid,
                paidDate = saved.paidDate,
            ),
        )
        assertEquals(customFields, saved.customFields)
    }

    @Test
    fun `다른 리드로 옮기고 결제를 바꾸면 통째로 바뀐다`() {
        // given
        val deal = salesDealAppender.append(SalesDealAppendDto(fields(salesLeadId = 3), emptyMap()))
        flush()

        // when
        salesDealManager.replace(
            salesDealReader.readForUpdate(checkNotNull(deal.id)),
            fields(salesLeadId = 4).copy(stageId = "DONE", paymentAmount = 500_000, paid = true),
        )
        flush()

        // then
        val saved = salesDealReader.read(checkNotNull(deal.id))
        assertEquals(4L, saved.salesLeadId)
        assertEquals("DONE", saved.stageId)
        assertEquals(500_000L, saved.paymentAmount)
        assertEquals(true, saved.paid)
    }

    @Test
    fun `지운 딜은 목록과 옛 딜 id 찾기에서 빠지고, 다시 지우려면 찾을 수 있다`() {
        // given
        val kept = salesDealAppender.append(SalesDealAppendDto(fields(legacyId = "deal-001"), emptyMap()))
        val deleted = salesDealAppender.append(SalesDealAppendDto(fields(legacyId = "deal-002"), emptyMap()))
        salesDealManager.delete(deleted, LocalDateTime.of(2026, 12, 9, 10, 0))
        flush()

        // when
        val all = salesDealReader.readAll()
        val legacyIds = salesDealReader.readExistingLegacyIds(listOf("deal-001", "deal-002", "deal-003"))

        // then
        assertEquals(listOf(kept.id), all.map { it.id })
        assertEquals(setOf("deal-001"), legacyIds)
        assertEquals(deleted.id, salesDealReader.readForDelete(checkNotNull(deleted.id)).id)
        assertEquals(listOf(kept.id, deleted.id), salesDealReader.readAllForDelete(listOf(deleted.id!!, kept.id!!, 999L)).map { it.id })
    }

    private fun fields(salesLeadId: Long = 1, legacyId: String? = null) = SalesDealFieldsDto(
        salesLeadId = salesLeadId,
        name = "취업 특강 6월",
        stageId = "NOT_STARTED",
        periodStartDate = null,
        periodEndDate = null,
        managerUserId = null,
        memo = null,
        legacyId = legacyId,
        paymentAmount = null,
        paid = false,
        paidDate = null,
    )

    private fun flush() {
        entityManager.flush()
        entityManager.clear()
    }
}
