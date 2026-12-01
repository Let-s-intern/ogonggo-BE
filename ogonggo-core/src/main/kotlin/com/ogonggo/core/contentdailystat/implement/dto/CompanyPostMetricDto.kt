package com.ogonggo.core.contentdailystat.implement.dto

import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import java.time.LocalDate

/**
 * 공고 하나가 기간 동안 받은 성과다. 등록 경로와 광고 여부와 상관없이 그 공고가 받은 전체다.
 *
 * [impressions]는 이 공고를 대상으로 한 광고 노출과 광고가 아닌 자리의 공고 카드 노출의 합이다.
 * 기간이 공고 카드 노출을 모으기 시작한 날보다 앞에서 시작하면 그 앞날의 노출을 센 적이 없어 null이다(0과 다르다).
 */
data class CompanyPostMetricDto(
    val targetType: ContentEventTargetType,
    val targetId: Long,
    val impressions: Long?,
    val views: Long,
    val ctaClicks: Long,
)

/**
 * [from]~[to]는 실제로 읽은 기간(포함)이다. [posts]는 요청한 순서대로다.
 * [cardImpressionCollectedSince]는 공고 카드 노출을 모으기 시작한 날이고 아직 없으면 null이다.
 */
data class CompanyPostMetricSheetDto(
    val from: LocalDate,
    val to: LocalDate,
    val cardImpressionCollectedSince: LocalDate?,
    val posts: List<CompanyPostMetricDto>,
)
