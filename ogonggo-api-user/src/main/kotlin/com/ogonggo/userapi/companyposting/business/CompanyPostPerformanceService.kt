package com.ogonggo.userapi.companyposting.business

import com.ogonggo.core.bootcamp.implement.BootcampReader
import com.ogonggo.core.contentdailystat.implement.CompanyPostMetricReader
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricDto
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.error.BusinessException
import com.ogonggo.core.error.ForbiddenException
import com.ogonggo.core.job.implement.JobReader
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserReader
import com.ogonggo.userapi.error.UserApiErrorCode
import com.ogonggo.userapi.user.implement.requireActive
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 기업회원이 자기 채용공고와 부트캠프의 성과(노출, 조회, 지원하기 클릭)를 읽는다.
 * 본인이 올렸고 삭제하지 않은 공고만 읽는다. 남의 공고, 삭제한 공고, 없는 번호는 오류 없이 결과에서 빠진다.
 * 공고 존재 여부를 응답으로 알아내지 못하게 하려는 것이다. 회사 회원이 아니면 403이다.
 */
@Service
class CompanyPostPerformanceService(
    private val userReader: UserReader,
    private val jobReader: JobReader,
    private val bootcampReader: BootcampReader,
    private val companyPostMetricReader: CompanyPostMetricReader,
    private val clock: Clock,
) {

    fun getPerformance(userId: Long, jobIds: List<Long>, bootcampIds: List<Long>, from: LocalDate?, to: LocalDate?): CompanyPostPerformanceResult {
        verifyCompany(userId)
        val today = LocalDate.now(clock)
        if (from != null && (from.isAfter(today) || (to != null && from.isAfter(to)))) {
            throw BusinessException(UserApiErrorCode.BAD_REQUEST, "시작일은 종료일이나 오늘보다 늦을 수 없습니다.")
        }
        if (from != null && ChronoUnit.DAYS.between(from, minOf(to ?: today, today)) >= CompanyPostMetricReader.MAX_DAYS) {
            throw BusinessException(UserApiErrorCode.BAD_REQUEST, "읽는 기간은 ${CompanyPostMetricReader.MAX_DAYS}일을 넘을 수 없습니다.")
        }
        val ownedJobIds = ownedJobIds(userId, jobIds.distinct())
        val ownedBootcampIds = ownedBootcampIds(userId, bootcampIds.distinct())
        val sheet = companyPostMetricReader.read(
            ownedJobIds.map { CompanyPostMetricReader.Post(ContentEventTargetType.JOB, it) } +
                ownedBootcampIds.map { CompanyPostMetricReader.Post(ContentEventTargetType.BOOTCAMP, it) },
            from,
            to,
            today,
        )
        return CompanyPostPerformanceResult(
            from = sheet.from,
            to = sheet.to,
            impressionCollectedSince = sheet.cardImpressionCollectedSince,
            jobs = sheet.posts.filter { it.targetType == ContentEventTargetType.JOB }.map(::itemOf),
            bootcamps = sheet.posts.filter { it.targetType == ContentEventTargetType.BOOTCAMP }.map(::itemOf),
        )
    }

    /** 요청한 순서를 지킨다. */
    private fun ownedJobIds(userId: Long, jobIds: List<Long>): List<Long> {
        if (jobIds.isEmpty()) return emptyList()
        val owned = jobReader.readAllIncludingDeleted(jobIds)
            .filter { it.ownerUserId == userId && it.deletedAt == null }
            .mapNotNull { it.id }
            .toSet()
        return jobIds.filter { it in owned }
    }

    private fun ownedBootcampIds(userId: Long, bootcampIds: List<Long>): List<Long> {
        if (bootcampIds.isEmpty()) return emptyList()
        val owned = bootcampReader.readAllIncludingDeleted(bootcampIds)
            .filter { it.ownerUserId == userId && it.deletedAt == null }
            .mapNotNull { it.id }
            .toSet()
        return bootcampIds.filter { it in owned }
    }

    private fun itemOf(metric: CompanyPostMetricDto) = CompanyPostPerformanceItem(
        id = metric.targetId,
        impressions = metric.impressions,
        views = metric.views,
        ctaClicks = metric.ctaClicks,
        daily = metric.daily.map { CompanyPostPerformanceDaily(it.date, it.impressions, it.views, it.ctaClicks) },
    )

    private fun verifyCompany(userId: Long) {
        val account = userReader.read(userId)
        account.status.requireActive()
        if (account.role != UserRole.COMPANY) {
            throw ForbiddenException(UserErrorCode.COMPANY_ROLE_REQUIRED)
        }
    }
}
