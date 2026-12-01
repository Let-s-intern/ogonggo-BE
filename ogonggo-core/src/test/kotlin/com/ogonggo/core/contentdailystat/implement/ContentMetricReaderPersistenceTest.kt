package com.ogonggo.core.contentdailystat.implement

import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricScope
import com.ogonggo.core.contentdailystat.persistence.ContentDailyStatJpaRepository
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
@Import(ContentMetricReader::class, ContentDailyStatManager::class, ContentDailyStatQueryRepository::class)
internal class ContentMetricReaderPersistenceTest @Autowired constructor(
    private val contentMetricReader: ContentMetricReader,
    private val contentDailyStatManager: ContentDailyStatManager,
    private val contentDailyStatRepository: ContentDailyStatJpaRepository,
    private val contentEventRepository: ContentEventJpaRepository,
) {

    private val scope = ContentMetricScope.Exposures(setOf(EXPOSURE_ID))

    @Test
    fun `목록에서 연 조회 30초 뒤 광고로 다시 연 조회는 오늘 칸에서도 세지 않아 일별 집계와 같다`() {
        // given
        save(view(at(10, 0), exposureId = null, source = ContentEventSource.LIST))
        save(view(at(10, 0).plusSeconds(30)))
        save(view(at(11, 0)))

        // when
        val today = contentMetricReader.read(scope, DAY, DAY, today = DAY)
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))
        val aggregated = contentMetricReader.read(scope, DAY, DAY, today = DAY.plusDays(1))

        // then
        assertEquals(1L, today.period.views)
        assertEquals(aggregated.period.views, today.period.views)
        assertEquals(contentDailyStatRepository.findAll().single { it.exposureId == EXPOSURE_ID }.views, today.period.views)
    }

    @Test
    fun `공고 카드 노출은 오늘 칸에서도 일별 집계와 같은 값이고 광고 노출 칸에 들어가지 않는다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(card(at(9, 0)))
        save(card(at(9, 30)))
        save(card(at(10, 0), browser = "b"))
        save(view(at(11, 0)))

        // when
        val today = contentMetricReader.read(target, DAY, DAY, today = DAY).period
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))
        val aggregated = contentMetricReader.read(target, DAY, DAY, today = DAY.plusDays(1)).period
        val adScope = contentMetricReader.read(scope, DAY, DAY, today = DAY.plusDays(1)).period

        // then
        assertEquals(3L to 2L, today.cardImpressions to today.uniqueCardImpressions)
        assertEquals(today.cardImpressions to today.uniqueCardImpressions, aggregated.cardImpressions to aggregated.uniqueCardImpressions)
        assertEquals(0L to 0L, today.impressions to today.uniqueImpressions)
        assertEquals(0L to 0L, adScope.cardImpressions to adScope.uniqueCardImpressions)
    }

    @Test
    fun `다른 노출로 연 조회와 비회원 키의 조회도 범위 밖이면 직전 조회로만 보고 회원 키 조회와 한 방문자로 가른다`() {
        // given
        save(view(at(10, 0), exposureId = OTHER_EXPOSURE_ID, browser = "a"))
        save(view(at(10, 0).plusSeconds(20), userId = 7L, browser = "a"))
        save(view(at(10, 0).plusSeconds(30), browser = "b"))

        // when
        val period = contentMetricReader.read(scope, DAY, DAY, today = DAY).period

        // then
        assertEquals(1L, period.views)
        assertEquals(0L, period.memberViews)
        assertEquals(2L, period.uniqueVisitors)
    }

    @Test
    fun `1분이 지난 뒤 광고로 연 조회는 센다`() {
        // given
        save(view(at(10, 0), exposureId = null, source = ContentEventSource.LIST))
        save(view(at(10, 1)))

        // when
        val period = contentMetricReader.read(scope, DAY, DAY, today = DAY).period

        // then
        assertEquals(1L, period.views)
    }

    @Test
    fun `회원별 조회수도 범위 밖 직전 조회를 보고 센다`() {
        // given
        save(view(at(10, 0), userId = 7L, browser = "m7", exposureId = null, source = ContentEventSource.LIST))
        save(view(at(10, 0).plusSeconds(30), userId = 7L, browser = "m7"))
        save(view(at(12, 0), userId = 8L, browser = "m8"))

        // when
        val activities = contentMetricReader.readMemberActivities(scope, DAY, DAY, today = DAY).associateBy { it.userId }

        // then
        assertEquals(0L, activities.getValue(7L).views)
        assertEquals(true, activities.getValue(7L).viewed)
        assertEquals(1L, activities.getValue(8L).views)
    }

    /** 기간 순 방문자를 SQL로 세도(`detailed = false`) 원본을 읽어 세던 값(`detailed = true`)과 같다. */
    @Test
    fun `SQL로 센 기간 순 방문자는 원본을 읽어 센 값과 같다`() {
        // given
        val twoDays = DAY.plusDays(1)
        save(view(at(10, 0), browser = "a"))
        save(view(at(11, 0), browser = "a"))
        save(view(twoDays.atTime(9, 0), userId = 7L, browser = "a"))
        save(view(at(10, 5), browser = "b"))
        save(view(at(10, 6), userId = 8L, browser = "c"))
        save(view(twoDays.atTime(10, 6), userId = 8L, browser = "d"))
        save(view(twoDays.atTime(10, 7), browser = "e", exposureId = OTHER_EXPOSURE_ID))
        save(cta(at(10, 1), browser = "a"))
        save(cta(twoDays.atTime(9, 1), userId = 7L, browser = "a"))
        save(cta(at(10, 7), userId = 8L, browser = "c"))
        save(cta(at(12, 0), browser = "f"))
        save(scroll(at(10, 2), browser = "a", percent = 80))
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))

        listOf(scope, ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID), ContentMetricScope.All).forEach { each ->
            // when
            val detailed = contentMetricReader.read(each, DAY, twoDays, today = twoDays).period
            val sql = contentMetricReader.read(each, DAY, twoDays, today = twoDays, detailed = false).period

            // then
            assertEquals(detailed.uniqueVisitors, sql.uniqueVisitors, "$each uniqueVisitors")
            assertEquals(detailed.memberUniqueVisitors, sql.memberUniqueVisitors, "$each memberUniqueVisitors")
            assertEquals(detailed.ctaUniqueVisitors, sql.ctaUniqueVisitors, "$each ctaUniqueVisitors")
            assertEquals(detailed.ctaUniqueMembers, sql.ctaUniqueMembers, "$each ctaUniqueMembers")
            assertEquals(detailed.views, sql.views, "$each views")
            assertEquals(detailed.ctaClicks, sql.ctaClicks, "$each ctaClicks")
        }
        val period = contentMetricReader.read(ContentMetricScope.All, DAY, twoDays, today = twoDays, detailed = false).period
        assertEquals(4L, period.uniqueVisitors)
        assertEquals(2L, period.memberUniqueVisitors)
        assertEquals(3L, period.ctaUniqueVisitors)
        assertEquals(2L, period.ctaUniqueMembers)
    }

    @Test
    fun `공고 전체 노출은 이 공고의 광고 노출과 공고 카드 노출의 합이고 도달은 두 이벤트의 서로 다른 방문자다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(card(at(9, 0), browser = "a"))
        save(card(at(9, 30), browser = "a"))
        save(card(at(10, 0), browser = "c"))
        save(adImpression(at(11, 0), browser = "a"))
        save(adImpression(at(11, 5), browser = "b"))
        save(card(at(12, 0), browser = "z", targetId = OTHER_JOB_ID))
        save(adImpression(at(12, 0), browser = "y", targetId = OTHER_JOB_ID, exposureId = OTHER_EXPOSURE_ID))
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))
        val period = contentMetricReader.read(target, DAY, DAY, today = DAY.plusDays(1), detailed = false).period

        // when
        val exposure = contentMetricReader.readTargetExposure(target, period, DAY, DAY, today = DAY.plusDays(1))

        // then
        assertEquals(5L, exposure.impressions)
        assertEquals(3L, exposure.reach)
    }

    @Test
    fun `같은 방문자가 두 이벤트와 두 날에 걸쳐 봐도 도달은 한 번이고 오늘 칸도 같은 값이다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(card(at(9, 0), browser = "a"))
        save(adImpression(at(9, 5), browser = "a"))
        save(card(DAY.plusDays(1).atTime(9, 0), browser = "a"))
        save(card(DAY.plusDays(1).atTime(9, 10), browser = "b"))
        val today = DAY.plusDays(1)

        // when
        val period = contentMetricReader.read(target, DAY, today, today = today, detailed = false).period
        val exposure = contentMetricReader.readTargetExposure(target, period, DAY, today, today = today)

        // then
        assertEquals(4L, exposure.impressions)
        assertEquals(2L, exposure.reach)
    }

    @Test
    fun `첫 공고 카드 노출의 날 앞 날짜가 걸린 기간은 노출과 도달이 null이고 그날부터는 값이 있다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(adImpression(DAY.minusDays(2).atTime(9, 0), browser = "a"))
        save(card(at(9, 0), browser = "a"))
        contentDailyStatManager.rebuild(DAY.minusDays(2), DAY.plusDays(1))
        val today = DAY.plusDays(1)

        // when
        val before = contentMetricReader.readTargetExposure(target, contentMetricReader.read(target, DAY.minusDays(2), DAY, today = today, detailed = false).period, DAY.minusDays(2), DAY, today)
        val from = contentMetricReader.readTargetExposure(target, contentMetricReader.read(target, DAY, DAY, today = today, detailed = false).period, DAY, DAY, today)

        // then
        assertNull(before.impressions)
        assertNull(before.reach)
        assertEquals(1L, from.impressions)
        assertEquals(1L, from.reach)
        assertEquals(DAY, contentMetricReader.readCardImpressionSince())
    }

    @Test
    fun `공고 카드 노출을 한 번도 모으지 않았으면 노출과 도달은 null이고 수집 시작일도 없다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(adImpression(at(9, 0), browser = "a"))
        val period = contentMetricReader.read(target, DAY, DAY, today = DAY, detailed = false).period

        // when
        val exposure = contentMetricReader.readTargetExposure(target, period, DAY, DAY, today = DAY)

        // then
        assertNull(exposure.impressions)
        assertNull(exposure.reach)
        assertNull(contentMetricReader.readCardImpressionSince())
    }

    @Test
    fun `원본 보관 기간보다 앞날이 걸리면 노출은 집계로 주고 도달만 null이다`() {
        // given
        val target = ContentMetricScope.Target(ContentEventTargetType.JOB, JOB_ID)
        save(card(at(9, 0), browser = "a"))
        save(adImpression(at(9, 5), browser = "b"))
        contentDailyStatManager.rebuild(DAY, DAY.plusDays(1))
        val today = DAY.plusDays(400)
        val period = contentMetricReader.read(target, DAY, DAY, today = today, detailed = false).period

        // when
        val exposure = contentMetricReader.readTargetExposure(target, period, DAY, DAY, today)

        // then
        assertEquals(2L, exposure.impressions)
        assertNull(exposure.reach)
    }

    private fun save(event: ContentEvent) = contentEventRepository.save(event)

    private fun at(hour: Int, minute: Int): LocalDateTime = DAY.atTime(hour, minute)

    private fun view(
        occurredAt: LocalDateTime,
        userId: Long? = null,
        exposureId: Long? = EXPOSURE_ID,
        source: ContentEventSource = ContentEventSource.AD_CARD,
        browser: String = "a",
    ) = ContentEvent(
        eventType = ContentEventType.VIEW,
        targetType = ContentEventTargetType.JOB,
        targetId = JOB_ID,
        exposureId = exposureId,
        userId = userId,
        visitorId = browser,
        source = source,
        scrollPercent = null,
        durationMs = null,
        occurredAt = occurredAt,
    )

    private fun adImpression(
        occurredAt: LocalDateTime,
        browser: String = "a",
        targetId: Long = JOB_ID,
        exposureId: Long = EXPOSURE_ID,
    ) = ContentEvent(
        eventType = ContentEventType.IMPRESSION,
        targetType = ContentEventTargetType.JOB,
        targetId = targetId,
        exposureId = exposureId,
        userId = null,
        visitorId = browser,
        source = ContentEventSource.AD_CARD,
        scrollPercent = null,
        durationMs = null,
        occurredAt = occurredAt,
    )

    private fun card(occurredAt: LocalDateTime, browser: String = "a", targetId: Long = JOB_ID) = ContentEvent(
        eventType = ContentEventType.CARD_IMPRESSION,
        targetType = ContentEventTargetType.JOB,
        targetId = targetId,
        exposureId = null,
        userId = null,
        visitorId = browser,
        source = ContentEventSource.LIST,
        scrollPercent = null,
        durationMs = null,
        occurredAt = occurredAt,
    )

    private fun cta(occurredAt: LocalDateTime, userId: Long? = null, browser: String = "a") =
        event(ContentEventType.CTA_CLICK, occurredAt, userId, browser, null)

    private fun scroll(occurredAt: LocalDateTime, userId: Long? = null, browser: String = "a", percent: Int) =
        event(ContentEventType.SCROLL, occurredAt, userId, browser, percent)

    private fun event(type: ContentEventType, occurredAt: LocalDateTime, userId: Long?, browser: String, scrollPercent: Int?) = ContentEvent(
        eventType = type,
        targetType = ContentEventTargetType.JOB,
        targetId = JOB_ID,
        exposureId = EXPOSURE_ID,
        userId = userId,
        visitorId = browser,
        source = ContentEventSource.AD_CARD,
        scrollPercent = scrollPercent,
        durationMs = null,
        occurredAt = occurredAt,
    )

    private companion object {
        val DAY: LocalDate = LocalDate.of(2026, 11, 18)
        const val JOB_ID = 15818L
        const val OTHER_JOB_ID = 15819L
        const val EXPOSURE_ID = 31L
        const val OTHER_EXPOSURE_ID = 32L
    }
}
