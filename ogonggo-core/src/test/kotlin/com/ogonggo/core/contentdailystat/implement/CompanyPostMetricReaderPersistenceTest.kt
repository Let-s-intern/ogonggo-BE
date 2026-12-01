package com.ogonggo.core.contentdailystat.implement

import com.ogonggo.core.contentdailystat.persistence.CardImpressionStartRepository
import com.ogonggo.core.contentdailystat.persistence.ContentDailyStatQueryRepository
import com.ogonggo.core.contentevent.domain.ContentEvent
import com.ogonggo.core.contentevent.domain.ContentEventSource
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.contentevent.domain.ContentEventType
import com.ogonggo.core.contentevent.persistence.ContentEventJpaRepository
import com.ogonggo.core.jpa.CoreJpaConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration
import java.time.LocalDate
import java.time.LocalDateTime

@DataJpaTest(showSql = false)
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    CompanyPostMetricReader::class,
    ContentMetricReader::class,
    ContentDailyStatManager::class,
    ContentDailyStatQueryRepository::class,
    CardImpressionStartRepository::class,
)
internal class CompanyPostMetricReaderPersistenceTest @Autowired constructor(
    private val companyPostMetricReader: CompanyPostMetricReader,
    private val contentDailyStatManager: ContentDailyStatManager,
    private val contentEventRepository: ContentEventJpaRepository,
) {

    private val jobTarget = CompanyPostMetricReader.Post(ContentEventTargetType.JOB, JOB_ID)
    private val bootcampTarget = CompanyPostMetricReader.Post(ContentEventTargetType.BOOTCAMP, JOB_ID)

    @Test
    fun `공고마다 노출은 이 공고의 광고 노출과 일반 자리 노출의 합이고 조회와 지원하기 클릭을 함께 준다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), DAY, DAY, today = DAY)

        // then
        val job = result.posts.single()
        assertEquals(2L + 3L, job.impressions)
        assertEquals(1L, job.views)
        assertEquals(1L, job.ctaClicks)
    }

    @Test
    fun `일별 집계로 읽어도 오늘 원본에서 읽은 값과 같다`() {
        // given
        saveDay()
        val fromRaw = companyPostMetricReader.read(listOf(jobTarget, bootcampTarget), DAY, DAY, today = DAY)
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))

        // when
        val fromStats = companyPostMetricReader.read(listOf(jobTarget, bootcampTarget), DAY, DAY, today = DAY.plusDays(1))

        // then
        assertEquals(fromRaw.posts, fromStats.posts)
    }

    @Test
    fun `같은 번호의 부트캠프와 다른 공고의 이벤트는 섞이지 않고 이벤트가 없는 공고는 0이다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(
            listOf(jobTarget, bootcampTarget, CompanyPostMetricReader.Post(ContentEventTargetType.JOB, OTHER_ID), CompanyPostMetricReader.Post(ContentEventTargetType.JOB, NO_EVENT_ID)),
            DAY,
            DAY,
            today = DAY,
        )

        // then
        val job = result.posts.single { it.targetType == ContentEventTargetType.JOB && it.targetId == JOB_ID }
        assertEquals(5L, job.impressions)
        assertEquals(1L, job.views)
        val bootcamp = result.posts.single { it.targetType == ContentEventTargetType.BOOTCAMP }
        assertEquals(1L, bootcamp.impressions)
        assertEquals(0L, bootcamp.views)
        val other = result.posts.single { it.targetId == OTHER_ID }
        assertEquals(1L, other.impressions)
        assertEquals(1L, other.views)
        val noEvent = result.posts.single { it.targetId == NO_EVENT_ID }
        assertEquals(0L, noEvent.impressions)
        assertEquals(0L, noEvent.views)
        assertEquals(0L, noEvent.ctaClicks)
    }

    @Test
    fun `기간이 카드 노출 수집 시작일 앞에 걸리면 노출은 null이고 조회와 지원하기 클릭은 그대로 준다`() {
        // given
        saveDay()
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(3).atTime(10, 0), exposureId = null, browser = "early")

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), DAY.minusDays(3), DAY, today = DAY)

        // then
        val job = result.posts.single()
        assertNull(job.impressions)
        assertEquals(2L, job.views)
        assertEquals(DAY, result.cardImpressionCollectedSince)
    }

    @Test
    fun `기간이 수집 시작일에 시작하면 노출을 준다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), DAY, DAY.plusDays(2), today = DAY.plusDays(2))

        // then
        assertEquals(5L, result.posts.single().impressions)
    }

    @Test
    fun `공고 카드 노출이 한 번도 없으면 노출은 null이고 수집 시작일도 없다`() {
        // given
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, at(10, 0), exposureId = null)

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), DAY, DAY, today = DAY)

        // then
        assertNull(result.posts.single().impressions)
        assertEquals(1L, result.posts.single().views)
        assertNull(result.cardImpressionCollectedSince)
    }

    @Test
    fun `공고가 없으면 아무것도 읽지 않는다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(emptyList(), DAY, DAY, today = DAY)

        // then
        assertEquals(emptyList<CompanyPostMetricReader.Post>(), result.posts)
        assertEquals(DAY, result.from)
    }

    @Test
    fun `시작일을 생략하면 공고 카드 노출 수집 시작일부터 오늘까지 읽어 노출이 비지 않는다`() {
        // given
        saveDay()
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(3).atTime(10, 0), exposureId = null, browser = "early")

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), from = null, to = null, today = DAY.plusDays(1))

        // then
        assertEquals(DAY, result.from)
        assertEquals(DAY.plusDays(1), result.to)
        assertEquals(5L, result.posts.single().impressions)
        assertEquals(1L, result.posts.single().views)
    }

    @Test
    fun `공고 카드 노출이 없으면 시작일을 생략해도 이벤트를 모으기 시작한 날부터 읽고 노출은 null이다`() {
        // given
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(3).atTime(10, 0), exposureId = null)

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget), from = null, to = null, today = DAY)

        // then
        assertEquals(DAY.minusDays(3), result.from)
        assertNull(result.posts.single().impressions)
        assertEquals(1L, result.posts.single().views)
    }

    @Test
    fun `끝나는 날이 오늘 뒤이면 오늘로 자르고 생략한 시작일은 끝나는 날을 넘지 않는다`() {
        // given
        saveDay()

        // when
        val clipped = companyPostMetricReader.read(listOf(jobTarget), DAY, DAY.plusDays(5), today = DAY)
        val before = companyPostMetricReader.read(listOf(jobTarget), from = null, to = DAY.minusDays(1), today = DAY)

        // then
        assertEquals(DAY, clipped.to)
        assertEquals(DAY.minusDays(1), before.from)
        assertEquals(DAY.minusDays(1), before.to)
        assertNull(before.posts.single().impressions)
    }

    /** 채용공고 JOB_ID는 광고 노출 2, 카드 노출 3, 조회 1, 지원하기 클릭 1이다. 같은 번호의 부트캠프는 카드 노출 1뿐이다. */
    private fun saveDay() {
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, JOB_ID, at(9, 0), exposureId = EXPOSURE_ID, browser = "a")
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, JOB_ID, at(9, 5), exposureId = EXPOSURE_ID, browser = "b")
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, OTHER_ID, at(9, 6), exposureId = OTHER_EXPOSURE_ID, browser = "a")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, at(10, 0), exposureId = null, browser = "a")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, at(10, 5), exposureId = null, browser = "b")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, at(10, 6), exposureId = null, browser = "c")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.BOOTCAMP, JOB_ID, at(10, 7), exposureId = null, browser = "a")
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, at(11, 0), exposureId = null, browser = "a")
        saveEvent(ContentEventType.CTA_CLICK, ContentEventTargetType.JOB, JOB_ID, at(11, 1), exposureId = null, browser = "a")
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, OTHER_ID, at(11, 2), exposureId = null, browser = "a")
    }

    private fun at(hour: Int, minute: Int): LocalDateTime = DAY.atTime(hour, minute)

    private fun saveEvent(
        type: ContentEventType,
        targetType: ContentEventTargetType,
        targetId: Long,
        occurredAt: LocalDateTime,
        exposureId: Long?,
        browser: String = "a",
    ) = contentEventRepository.save(
        ContentEvent(
            eventType = type,
            targetType = targetType,
            targetId = targetId,
            exposureId = exposureId,
            userId = null,
            visitorId = browser,
            source = if (exposureId == null) ContentEventSource.LIST else ContentEventSource.AD_CARD,
            scrollPercent = null,
            durationMs = null,
            occurredAt = occurredAt,
        ),
    )

    private companion object {
        val DAY: LocalDate = LocalDate.of(2026, 12, 3)
        const val JOB_ID = 15818L
        const val OTHER_ID = 15819L
        const val NO_EVENT_ID = 15820L
        const val EXPOSURE_ID = 31L
        const val OTHER_EXPOSURE_ID = 32L
    }
}
