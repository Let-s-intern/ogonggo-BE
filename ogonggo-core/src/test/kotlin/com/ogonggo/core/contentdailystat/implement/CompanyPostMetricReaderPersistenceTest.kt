package com.ogonggo.core.contentdailystat.implement

import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostDailyMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricDto
import com.ogonggo.core.contentdailystat.persistence.ContentDailyStatQueryRepository
import com.ogonggo.core.contentevent.domain.ContentEvent
import com.ogonggo.core.contentevent.domain.ContentEventSource
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.contentevent.domain.ContentEventType
import com.ogonggo.core.contentevent.persistence.ContentEventJpaRepository
import com.ogonggo.core.jpa.CoreJpaConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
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

    @Test
    fun `일별 값은 기간의 모든 날짜를 오래된 날부터 주고 이벤트가 없는 날은 0이다`() {
        // given
        saveDay()
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.plusDays(2).atTime(9, 0), exposureId = null, browser = "d")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, DAY.plusDays(2).atTime(9, 1), exposureId = null, browser = "d")

        // when
        val job = companyPostMetricReader.read(listOf(jobTarget), DAY, DAY.plusDays(3), today = DAY.plusDays(3)).posts.single()

        // then
        assertEquals(listOf(DAY, DAY.plusDays(1), DAY.plusDays(2), DAY.plusDays(3)), job.daily.map { it.date })
        assertEquals(CompanyPostDailyMetricDto(DAY, impressions = 5L, views = 1L, ctaClicks = 1L), job.daily[0])
        assertEquals(CompanyPostDailyMetricDto(DAY.plusDays(1), impressions = 0L, views = 0L, ctaClicks = 0L), job.daily[1])
        assertEquals(CompanyPostDailyMetricDto(DAY.plusDays(2), impressions = 1L, views = 1L, ctaClicks = 0L), job.daily[2])
        assertEquals(CompanyPostDailyMetricDto(DAY.plusDays(3), impressions = 0L, views = 0L, ctaClicks = 0L), job.daily[3])
    }

    @Test
    fun `일별 노출은 수집 시작일 앞 날짜가 null이고 조회와 지원하기 클릭은 그 앞날도 준다`() {
        // given
        saveDay()
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(2).atTime(10, 0), exposureId = null, browser = "early")
        saveEvent(ContentEventType.CTA_CLICK, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(2).atTime(10, 1), exposureId = null, browser = "early")

        // when
        val job = companyPostMetricReader.read(listOf(jobTarget), DAY.minusDays(3), DAY, today = DAY).posts.single()

        // then
        assertEquals(
            listOf(
                CompanyPostDailyMetricDto(DAY.minusDays(3), impressions = null, views = 0L, ctaClicks = 0L),
                CompanyPostDailyMetricDto(DAY.minusDays(2), impressions = null, views = 1L, ctaClicks = 1L),
                CompanyPostDailyMetricDto(DAY.minusDays(1), impressions = null, views = 0L, ctaClicks = 0L),
                CompanyPostDailyMetricDto(DAY, impressions = 5L, views = 1L, ctaClicks = 1L),
            ),
            job.daily,
        )
        assertNull(job.impressions)
    }

    @Test
    fun `공고 카드 노출을 한 번도 모으지 않았으면 일별 노출이 모두 null이다`() {
        // given
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, at(10, 0), exposureId = null)

        // when
        val job = companyPostMetricReader.read(listOf(jobTarget), DAY.minusDays(1), DAY, today = DAY).posts.single()

        // then
        assertEquals(listOf(null, null), job.daily.map { it.impressions })
        assertEquals(listOf(0L, 1L), job.daily.map { it.views })
    }

    @Test
    fun `합계는 일별 값의 합과 같다 일별 집계와 오늘 원본이 섞여도 마찬가지다`() {
        // given
        saveDay()
        saveDayOf(DAY.plusDays(1), browserSuffix = "n1")
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.plusDays(2).atTime(9, 0), exposureId = null, browser = "x")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, DAY.plusDays(2).atTime(9, 1), exposureId = null, browser = "x")
        val today = DAY.plusDays(2)
        contentDailyStatManager.rebuild(DAY, today)
        contentDailyStatManager.rebuild(DAY.plusDays(1), today)

        // when
        val job = companyPostMetricReader.read(listOf(jobTarget), DAY, today, today = today).posts.single()

        // then
        assertEquals(3, job.daily.size)
        assertEquals(job.impressions, job.daily.sumOf { checkNotNull(it.impressions) })
        assertEquals(job.views, job.daily.sumOf { it.views })
        assertEquals(job.ctaClicks, job.daily.sumOf { it.ctaClicks })
        assertEquals(5L + 5L + 1L, job.impressions)
        assertEquals(1L + 1L + 1L, job.views)
        assertEquals(1L + 1L + 0L, job.ctaClicks)
    }

    @Test
    fun `일별 값에도 다른 공고와 같은 번호의 부트캠프 이벤트가 섞이지 않는다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(listOf(jobTarget, bootcampTarget, CompanyPostMetricReader.Post(ContentEventTargetType.JOB, OTHER_ID)), DAY, DAY, today = DAY)

        // then
        assertEquals(listOf(CompanyPostDailyMetricDto(DAY, 5L, 1L, 1L)), result.posts[0].daily)
        assertEquals(listOf(CompanyPostDailyMetricDto(DAY, 1L, 0L, 0L)), result.posts[1].daily)
        assertEquals(listOf(CompanyPostDailyMetricDto(DAY, 1L, 1L, 0L)), result.posts[2].daily)
    }

    @Test
    fun `읽는 기간은 31일까지이고 시작일을 생략하면 수집 시작일이 더 앞이어도 마지막 31일만 읽는다`() {
        // given
        saveDay()
        val last = DAY.plusDays(40)

        // when
        val defaulted = companyPostMetricReader.read(listOf(jobTarget), from = null, to = null, today = last)
        val longest = companyPostMetricReader.read(listOf(jobTarget), last.minusDays(30), last, today = last)
        val tooLong = assertThrows(IllegalArgumentException::class.java) {
            companyPostMetricReader.read(listOf(jobTarget), last.minusDays(31), last, today = last)
        }

        // then
        assertEquals(last.minusDays(30), defaulted.from)
        assertEquals(31, defaulted.posts.single().daily.size)
        assertEquals(31, longest.posts.single().daily.size)
        assertEquals(CompanyPostMetricReader.MAX_DAYS, 31)
        assertEquals("읽는 기간은 31일을 넘을 수 없습니다.", tooLong.message)
    }

    @Test
    fun `공고가 없으면 일별 값도 읽지 않는다`() {
        // given
        saveDay()

        // when
        val result = companyPostMetricReader.read(emptyList(), DAY, DAY.plusDays(1), today = DAY.plusDays(1))

        // then
        assertEquals(emptyList<CompanyPostMetricDto>(), result.posts)
    }

    @Test
    fun `공고 카드 노출 수집 시작일은 일별 집계와 원본 가운데 이른 날이고 광고 노출과 조회는 세지 않는다`() {
        // given
        val today = DAY.plusDays(5)
        // 광고 노출과 조회는 더 이른 날에 있어도 수집 시작일이 아니다.
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(4).atTime(9, 0), exposureId = EXPOSURE_ID)
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(4).atTime(9, 1), exposureId = null)
        val noCardImpression = companyPostMetricReader.read(listOf(jobTarget), DAY, today, today = today).cardImpressionCollectedSince
        // 집계한 날의 첫 카드 노출
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, DAY.atTime(10, 0), exposureId = null)
        contentDailyStatManager.rebuild(DAY, today)
        val fromStats = companyPostMetricReader.read(listOf(jobTarget), DAY, today, today = today).cardImpressionCollectedSince
        // 아직 집계하지 않은 더 이른 날의 원본
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, DAY.minusDays(2).atTime(10, 0), exposureId = null)
        val fromRaw = companyPostMetricReader.read(listOf(jobTarget), DAY, today, today = today).cardImpressionCollectedSince

        // then
        assertNull(noCardImpression)
        assertEquals(DAY, fromStats)
        assertEquals(DAY.minusDays(2), fromRaw)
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

    /** [day] 하루치다. 채용공고 JOB_ID는 광고 노출 2, 카드 노출 3, 조회 1, 지원하기 클릭 1이다. */
    private fun saveDayOf(day: LocalDate, browserSuffix: String) {
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, JOB_ID, day.atTime(9, 0), exposureId = EXPOSURE_ID, browser = "a$browserSuffix")
        saveEvent(ContentEventType.IMPRESSION, ContentEventTargetType.JOB, JOB_ID, day.atTime(9, 5), exposureId = EXPOSURE_ID, browser = "b$browserSuffix")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, day.atTime(10, 0), exposureId = null, browser = "a$browserSuffix")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, day.atTime(10, 5), exposureId = null, browser = "b$browserSuffix")
        saveEvent(ContentEventType.CARD_IMPRESSION, ContentEventTargetType.JOB, JOB_ID, day.atTime(10, 6), exposureId = null, browser = "c$browserSuffix")
        saveEvent(ContentEventType.VIEW, ContentEventTargetType.JOB, JOB_ID, day.atTime(11, 0), exposureId = null, browser = "a$browserSuffix")
        saveEvent(ContentEventType.CTA_CLICK, ContentEventTargetType.JOB, JOB_ID, day.atTime(11, 1), exposureId = null, browser = "a$browserSuffix")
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
