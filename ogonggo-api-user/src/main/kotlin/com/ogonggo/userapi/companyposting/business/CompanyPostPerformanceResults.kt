package com.ogonggo.userapi.companyposting.business

import java.time.LocalDate

/** 기업회원 본인 공고의 성과다. [from]~[to]는 실제로 읽은 기간(포함)이다. */
data class CompanyPostPerformanceResult(
    val from: LocalDate,
    val to: LocalDate,
    val impressionCollectedSince: LocalDate?,
    val jobs: List<CompanyPostPerformanceItem>,
    val bootcamps: List<CompanyPostPerformanceItem>,
)

/**
 * [impressions]가 null이면 기간이 노출을 모으기 시작한 날보다 앞에서 시작해 노출을 알 수 없다. 0과 다르다.
 * [daily]는 기간의 모든 날짜를 오래된 날부터 준다. [views], [ctaClicks]는 [daily]의 합이다.
 */
data class CompanyPostPerformanceItem(
    val id: Long,
    val impressions: Long?,
    val views: Long,
    val ctaClicks: Long,
    val daily: List<CompanyPostPerformanceDaily>,
)

/** 하루(KST)의 성과다. [impressions]는 그날이 노출을 모으기 시작한 날보다 앞이면 null이다. 0과 다르다. */
data class CompanyPostPerformanceDaily(
    val date: LocalDate,
    val impressions: Long?,
    val views: Long,
    val ctaClicks: Long,
)
