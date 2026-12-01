package com.ogonggo.core.contentdailystat.implement

import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostDailyMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricSheetDto
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricScope
import com.ogonggo.core.contentdailystat.persistence.CardImpressionStartRepository
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 채용공고와 부트캠프 여러 건의 성과(노출, 조회, 지원하기 클릭)를 한 번에 읽는다. 공고의 주인이 누구인지는 보지 않는다.
 *
 * 숫자는 [ContentMetricReader]를 공고 하나씩 읽어 얻는다(`Target` 범위). 일별 집계에서 읽고 오늘만 원본을 읽는 것은 거기서 정한다.
 * 노출의 정의는 광고 리포트의 공고 전체 열과 같다(PRD 5.5): 이 공고를 대상으로 한 광고 노출 더하기 일반 자리 공고 카드 노출.
 */
@Component
class CompanyPostMetricReader internal constructor(
    private val contentMetricReader: ContentMetricReader,
    private val cardImpressionStartRepository: CardImpressionStartRepository,
) {

    companion object {
        /** 한 번에 읽는 기간의 상한(일)이다. 일별 값이 공고 수만큼 곱해져 응답에 실리므로 둔다. */
        const val MAX_DAYS = 31
    }

    data class Post(val targetType: ContentEventTargetType, val targetId: Long)

    /**
     * [from]~[to](둘 다 포함)의 공고별 성과다. [posts]가 비어 있으면 아무것도 읽지 않는다.
     *
     * [to]를 생략하거나 [today]보다 뒤이면 [today]까지다. [from]을 생략하면 공고 카드 노출을 모으기 시작한 날부터이고(그날부터는 노출이 비지 않는다),
     * 아직 모은 적이 없으면 이벤트를 모으기 시작한 날부터이며(이때 노출은 null이다) 끝나는 날을 넘지 않는다.
     * 읽는 기간은 [MAX_DAYS]일까지다. [from]을 생략했을 때 그보다 길면 끝나는 날에서 거슬러 [MAX_DAYS]일만 읽고, 직접 정한 기간이 그보다 길면 거부한다.
     *
     * 공고마다 [CompanyPostMetricDto.daily]에 기간의 모든 날짜를 오래된 날부터 준다. 이벤트가 없는 날은 0이고,
     * 노출은 공고 카드 노출 수집 시작일 앞 날짜가 null이다. 합계는 이 값의 합이다(노출은 합계가 null이 아닐 때).
     */
    fun read(posts: List<Post>, from: LocalDate?, to: LocalDate?, today: LocalDate): CompanyPostMetricSheetDto {
        val last = minOf(to ?: today, today)
        val collectedSince = cardImpressionStartRepository.findFirstDate()
        val first = from ?: maxOf(minOf(collectedSince ?: contentMetricReader.readCollectedSince(today), last), last.minusDays(MAX_DAYS - 1L))
        require(!first.isAfter(last)) { "시작일은 종료일보다 늦을 수 없습니다." }
        require(ChronoUnit.DAYS.between(first, last) < MAX_DAYS) { "읽는 기간은 ${MAX_DAYS}일을 넘을 수 없습니다." }
        if (posts.isEmpty()) return CompanyPostMetricSheetDto(first, last, collectedSince, emptyList())
        val impressionsKnown = collectedSince != null && !first.isBefore(collectedSince)
        val dates = first.datesUntil(last.plusDays(1)).toList()
        return CompanyPostMetricSheetDto(
            from = first,
            to = last,
            cardImpressionCollectedSince = collectedSince,
            posts = posts.map { post ->
                val sheet = contentMetricReader.read(ContentMetricScope.Target(post.targetType, post.targetId), first, last, today, detailed = false)
                val period = sheet.period
                val cellsByDate = sheet.cells.groupBy { it.date }
                CompanyPostMetricDto(
                    targetType = post.targetType,
                    targetId = post.targetId,
                    impressions = if (impressionsKnown) period.impressions + period.cardImpressions else null,
                    views = period.views,
                    ctaClicks = period.ctaClicks,
                    daily = dates.map { date ->
                        val cells = cellsByDate[date].orEmpty()
                        CompanyPostDailyMetricDto(
                            date = date,
                            impressions = if (collectedSince != null && !date.isBefore(collectedSince)) cells.sumOf { it.metric.impressions + it.metric.cardImpressions } else null,
                            views = cells.sumOf { it.metric.views },
                            ctaClicks = cells.sumOf { it.metric.ctaClicks },
                        )
                    },
                )
            },
        )
    }
}
