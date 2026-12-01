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

/** [impressions]가 null이면 기간이 노출을 모으기 시작한 날보다 앞에서 시작해 노출을 알 수 없다. 0과 다르다. */
data class CompanyPostPerformanceItem(
    val id: Long,
    val impressions: Long?,
    val views: Long,
    val ctaClicks: Long,
)
