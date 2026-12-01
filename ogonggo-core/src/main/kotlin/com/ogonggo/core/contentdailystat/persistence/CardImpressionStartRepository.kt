package com.ogonggo.core.contentdailystat.persistence

import com.ogonggo.core.contentdailystat.domain.QContentDailyStat.contentDailyStat
import com.ogonggo.core.contentevent.domain.ContentEventType
import com.ogonggo.core.contentevent.domain.QContentEvent.contentEvent
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.time.LocalDate

/** 공고 카드 노출(`CARD_IMPRESSION`)을 모으기 시작한 날을 찾는다. 그 앞 날짜의 공고 전체 노출은 센 적이 없다. */
@Repository
internal class CardImpressionStartRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /** 일별 집계와 원본 가운데 이른 날이다. 집계는 원본을 지운 뒤에도 남고, 원본은 아직 집계하지 않은 날을 담는다. 없으면 null이다. */
    fun findFirstDate(): LocalDate? {
        val fromStats = queryFactory.select(contentDailyStat.statDate.min())
            .from(contentDailyStat)
            .where(contentDailyStat.cardImpressions.gt(0L))
            .fetchOne()
        val fromEvents = queryFactory.select(contentEvent.occurredAt.min())
            .from(contentEvent)
            .where(contentEvent.eventType.eq(ContentEventType.CARD_IMPRESSION))
            .fetchOne()
            ?.toLocalDate()
        return listOfNotNull(fromStats, fromEvents).minOrNull()
    }
}
