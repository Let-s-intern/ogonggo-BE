package com.ogonggo.core.contentdailystat.implement.dto

/**
 * 공고 하나 전체가 받은 노출과 도달이다.
 *
 * - [impressions]는 이 공고를 대상으로 한 광고 노출과 광고가 아닌 자리의 공고 카드 노출을 더한 값이다.
 * - [reach]는 두 이벤트를 본 서로 다른 방문자다. 하루 집계로는 기간 합을 낼 수 없어 원본에서 센다.
 * - 첫 공고 카드 노출을 모으기 전 날이 기간에 걸리면 둘 다 null이다. [reach]는 원본 보관 기간보다 앞날이 걸려도 null이다.
 */
data class ContentTargetExposureDto(
    val impressions: Long?,
    val reach: Long?,
)
