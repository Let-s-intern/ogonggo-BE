package com.ogonggo.core.contentdailystat.implement

import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricSheetDto
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricScope
import com.ogonggo.core.contentdailystat.persistence.CardImpressionStartRepository
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import org.springframework.stereotype.Component
import java.time.LocalDate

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

    data class Post(val targetType: ContentEventTargetType, val targetId: Long)

    /** [from]~[to](둘 다 포함)의 공고별 성과다. [posts]가 비어 있으면 아무것도 읽지 않는다. */
    fun read(posts: List<Post>, from: LocalDate, to: LocalDate, today: LocalDate): CompanyPostMetricSheetDto {
        require(!from.isAfter(to)) { "시작일은 종료일보다 늦을 수 없습니다." }
        if (posts.isEmpty()) return CompanyPostMetricSheetDto(cardImpressionCollectedSince = null, posts = emptyList())
        val collectedSince = cardImpressionStartRepository.findFirstDate()
        val impressionsKnown = collectedSince != null && !from.isBefore(collectedSince)
        return CompanyPostMetricSheetDto(
            cardImpressionCollectedSince = collectedSince,
            posts = posts.map { post ->
                val period = contentMetricReader.read(ContentMetricScope.Target(post.targetType, post.targetId), from, to, today, detailed = false).period
                CompanyPostMetricDto(
                    targetType = post.targetType,
                    targetId = post.targetId,
                    impressions = if (impressionsKnown) period.impressions + period.cardImpressions else null,
                    views = period.views,
                    ctaClicks = period.ctaClicks,
                )
            },
        )
    }
}
