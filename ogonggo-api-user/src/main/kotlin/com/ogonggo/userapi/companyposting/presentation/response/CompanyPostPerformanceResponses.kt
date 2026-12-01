package com.ogonggo.userapi.companyposting.presentation.response

import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceDaily
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceItem
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceResult
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

data class CompanyPostPerformanceResponse(
    @Schema(description = "실제로 읽은 기간의 시작일(포함)")
    val from: LocalDate,
    @Schema(description = "실제로 읽은 기간의 종료일(포함)")
    val to: LocalDate,
    @Schema(
        description = "공고 카드 노출을 모으기 시작한 날. 아직 모은 적이 없으면 null. from이 이 날보다 앞이면 노출은 null이다",
        nullable = true,
    )
    val impressionCollectedSince: LocalDate?,
    val jobs: List<CompanyPostPerformanceItemResponse>,
    val bootcamps: List<CompanyPostPerformanceItemResponse>,
) {
    companion object {
        fun from(result: CompanyPostPerformanceResult) = CompanyPostPerformanceResponse(
            from = result.from,
            to = result.to,
            impressionCollectedSince = result.impressionCollectedSince,
            jobs = result.jobs.map(CompanyPostPerformanceItemResponse::from),
            bootcamps = result.bootcamps.map(CompanyPostPerformanceItemResponse::from),
        )
    }
}

data class CompanyPostPerformanceItemResponse(
    @Schema(description = "채용공고 또는 부트캠프 식별자")
    val id: Long,
    @Schema(
        description = "노출 수. 이 공고를 대상으로 한 광고 노출과 광고가 아닌 자리의 공고 카드 노출의 합. 기간이 노출을 모으기 시작한 날보다 앞에서 시작하면 null이며 0과 다르다",
        nullable = true,
    )
    val impressions: Long?,
    @Schema(description = "조회 수. 같은 방문자가 1분 안에 다시 연 조회는 뺀다")
    val views: Long,
    @Schema(description = "지원하기 클릭 수. 지원 전환율은 지원하기 클릭 나누기 조회로 클라이언트가 계산한다")
    val ctaClicks: Long,
    @Schema(description = "하루씩의 성과. 읽은 기간(from~to)의 모든 날짜를 오래된 날부터 주고 이벤트가 없는 날도 0으로 있다. 조회와 지원하기 클릭의 합계는 이 값의 합이다")
    val daily: List<CompanyPostPerformanceDailyResponse>,
) {
    companion object {
        fun from(item: CompanyPostPerformanceItem) =
            CompanyPostPerformanceItemResponse(item.id, item.impressions, item.views, item.ctaClicks, item.daily.map(CompanyPostPerformanceDailyResponse::from))
    }
}

data class CompanyPostPerformanceDailyResponse(
    @Schema(description = "날짜(KST, yyyy-MM-dd)")
    val date: LocalDate,
    @Schema(
        description = "그날의 노출 수. 그날이 공고 카드 노출을 모으기 시작한 날(impressionCollectedSince)보다 앞이면 null이며 0과 다르다",
        nullable = true,
    )
    val impressions: Long?,
    @Schema(description = "그날의 조회 수. 같은 방문자가 1분 안에 다시 연 조회는 뺀다")
    val views: Long,
    @Schema(description = "그날의 지원하기 클릭 수")
    val ctaClicks: Long,
) {
    companion object {
        fun from(daily: CompanyPostPerformanceDaily) = CompanyPostPerformanceDailyResponse(daily.date, daily.impressions, daily.views, daily.ctaClicks)
    }
}
