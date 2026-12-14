package com.ogonggo.core.job.implement

import com.ogonggo.core.paging.validatePageRequest
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.job.domain.JobEmploymentType
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.domain.JobCalendarSearchCondition
import com.ogonggo.core.job.domain.JobManagementSearchCondition
import com.ogonggo.core.job.domain.JobPublicationStatus
import com.ogonggo.core.job.domain.JobRecruitmentStatus
import com.ogonggo.core.job.domain.JobRole
import com.ogonggo.core.job.domain.JobSearchCondition
import com.ogonggo.core.job.domain.JobSortType
import com.ogonggo.core.job.error.JobErrorCode
import com.ogonggo.core.job.implement.dto.JobPageDto
import com.ogonggo.core.job.implement.dto.TodayJobDto
import com.ogonggo.core.job.persistence.JobJpaRepository
import com.ogonggo.core.job.persistence.JobQueryRepository
import com.ogonggo.core.contentreview.domain.ContentSource
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDateTime

@Component
class JobReader internal constructor(
    private val jobRepository: JobJpaRepository,
    private val jobQueryRepository: JobQueryRepository,
    private val clock: Clock,
) {

    fun read(jobId: Long): Job =
        jobRepository.findByIdAndDeletedAtIsNull(jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /** 같은 원문에서 이미 수집한 공고가 있는지 확인한다. 삭제된 공고는 다시 등록할 수 있게 제외한다. */

    fun existsBySourceUrl(sourceUrl: String): Boolean =
        jobRepository.existsBySourceUrlAndDeletedAtIsNull(sourceUrl)

    /** 같은 곳에서 같은 식별값으로 이미 수집한 공고가 있는지 확인한다. 삭제된 공고도 센다. */
    fun existsByExternalId(source: ContentSource, externalId: String): Boolean =
        jobRepository.existsBySourceAndExternalId(source, externalId)

    /**
     * 같은 곳에서 수집한, 회사명과 제목이 글자까지 같은 모집 중 공고다. 고용24가 구인인증번호만 새로 받아
     * 다시 올린 공고를 찾는다. 삭제된 공고는 뺀다.
     */
    fun readRecruitingSameTitle(source: ContentSource, companyName: String, title: String): List<Job> =
        jobRepository.findAllBySourceAndCompanyNameAndTitleAndRecruitmentStatusAndDeletedAtIsNull(
            source,
            companyName,
            title,
            JobRecruitmentStatus.RECRUITING,
        )

    /** AI 서버가 등록 응답의 식별자를 잃었을 때 원문 URL로 되찾는다. AI 서버는 자신이 등록한 공고만 다룬다. */
    fun readCrawledBySourceUrl(sourceUrl: String): Job =
        jobRepository.findFirstBySourceUrlAndSourceAndDeletedAtIsNullOrderByIdAsc(sourceUrl, ContentSource.CRAWLER)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /** 크롤러는 기업회원 공고와 고용24 수집 공고를 고칠 수 없으므로 크롤링 공고만 잠가 찾는다. */
    fun readCrawledForUpdate(jobId: Long): Job =
        jobRepository.findByIdAndSourceForUpdate(jobId, ContentSource.CRAWLER)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /**
     * 소유자 없이 수집한 공고(크롤링·고용24)를 잠가 찾는다. AI 서버가 분석하지 못한 공고를 숨길 때 쓴다.
     * 기업회원 공고는 소유자가 관리하므로 찾지 않는다.
     */
    fun readCollectedForUpdate(jobId: Long): Job =
        jobRepository.findByIdAndSourceForUpdate(jobId, ContentSource.CRAWLER)
            ?: jobRepository.findByIdAndSourceForUpdate(jobId, ContentSource.WORK24)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /** 삭제는 멱등해야 하므로 이미 삭제된 수집 공고도 잠가 찾는다. */
    fun readCrawledForDelete(jobId: Long): Job =
        jobRepository.findIncludingDeletedByIdAndSourceForUpdate(jobId, ContentSource.CRAWLER)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    fun readPublished(jobId: Long): Job =
        jobRepository.findByIdAndPublicationStatusAndDeletedAtIsNull(
            id = jobId,
            publicationStatus = JobPublicationStatus.PUBLISHED,
        ) ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    fun readPublishedPage(
        condition: JobSearchCondition,
        sortType: JobSortType,
        page: Int,
        size: Int,
        companyFirst: Boolean,
    ): JobPageDto = readPublishedPage(condition, sortType, page, size, companyFirst, LocalDateTime.now(clock))

    /**
     * 게시 상태와 정렬은 조회 쿼리가 정하므로 Pageable에는 페이지 범위만 넘긴다. 마감 여부는 [now] 기준이다.
     * [companyFirst]가 참이면 마감되지 않은 기업회원 공고를 맨 앞에 둔다.
     */
    fun readPublishedPage(
        condition: JobSearchCondition,
        sortType: JobSortType,
        page: Int,
        size: Int,
        companyFirst: Boolean,
        now: LocalDateTime,
    ): JobPageDto {
        validatePageRequest(page, size)
        val result = jobQueryRepository.findPublishedPage(
            condition = condition,
            sortType = sortType,
            now = now,
            companyFirst = companyFirst,
            pageable = PageRequest.of(page, size),
        )
        return JobPageDto(
            jobs = result.content,
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
            hasNext = result.hasNext(),
        )
    }

    /**
     * 마감된 공고를 빼고 조회 수가 높은 게시 공고를 limit건까지 읽는다.
     * 고용 형태를 주면 그 고용 형태의 공고만 읽는다.
     */
    fun readPopularRecruiting(employmentType: JobEmploymentType?, limit: Int): List<Job> {
        require(limit in 1..100) { "인기 공고 개수는 1 이상 100 이하여야 합니다." }
        return jobQueryRepository.findPopularRecruiting(employmentType, limit)
    }

    /** 운영자가 고른 오늘의 공고 중 게시 중인 공고를 추천 문구와 함께 고른 순서대로 읽는다. 마감된 공고도 운영자가 뺄 때까지 남는다. */
    fun readPublishedToday(): List<TodayJobDto.Response> = jobQueryRepository.findToday(publishedOnly = true)

    /** 운영자가 고른 오늘의 공고를 추천 문구와 함께 게시 상태와 무관하게 고른 순서대로 읽는다. 삭제된 공고는 뺀다. */
    fun readToday(): List<TodayJobDto.Response> = jobQueryRepository.findToday(publishedOnly = false)

    /** 직무와 산업이 모두 비면 조건 없이 모든 공고를 읽게 되므로 둘 중 하나는 있어야 한다. */
    fun readRecruitingMatched(
        jobRoles: Collection<JobRole>,
        industries: Collection<String>,
        excludedJobIds: Collection<Long>,
        limit: Int,
    ): List<Job> {
        require(limit in 1..100) { "조회 개수는 1 이상 100 이하여야 합니다." }
        require(jobRoles.isNotEmpty() || industries.isNotEmpty()) { "직무나 산업 중 하나는 있어야 합니다." }
        return jobQueryRepository.findRecruitingMatched(jobRoles, industries, excludedJobIds, limit)
    }

    /** 직무가 주어진 값 중 하나이고 사용자에게 보이는 등록 일시가 [since] 이후인 마감 전 공고 수. 마감 여부는 [now] 기준이다. */
    fun countOpenByJobRolesRegisteredSince(jobRoles: Collection<JobRole>, since: LocalDateTime, now: LocalDateTime): Long {
        require(jobRoles.isNotEmpty()) { "직무가 하나는 있어야 합니다." }
        return jobQueryRepository.countOpenByJobRolesRegisteredSince(jobRoles, since, now)
    }

    /** 사용자에게 보이는 등록 일시가 [since] 이후인 마감 전 공고 수. 마감 여부는 [now] 기준이다. */
    fun countOpenRegisteredSince(since: LocalDateTime, now: LocalDateTime): Long =
        jobQueryRepository.countOpenRegisteredSince(since, now)

    /** 마감 공고 제외는 저장된 모집 상태로 판단한다. */
    fun readPublishedCalendar(
        condition: JobSearchCondition,
        calendarCondition: JobCalendarSearchCondition,
        rangeStart: LocalDateTime,
        rangeEndExclusive: LocalDateTime,
    ): List<Job> {
        require(rangeStart.isBefore(rangeEndExclusive)) { "달력 조회 시작 일시는 종료 일시보다 빨라야 합니다." }
        return jobQueryRepository.findPublishedCalendar(condition, calendarCondition, rangeStart, rangeEndExclusive)
    }

    /** AI 서버가 원문을 확인할 게시 중 모집 중 상시 채용 공고를 `afterId` 다음부터 `size`건 읽는다. */
    fun readSourceCheckTargets(afterId: Long, size: Int): List<Job> {
        require(afterId >= 0) { "원문 확인 대상의 시작 식별자는 0 이상이어야 합니다." }
        require(size > 0) { "원문 확인 대상은 1건 이상 읽습니다." }
        return jobRepository.findSourceCheckTargets(afterId, PageRequest.of(0, size))
    }

    /** 광고 공고 카드처럼 고른 공고 중 사용자에게 보여 줄 수 있는(게시 중이고 마감 전인) 것만 읽는다. 마감 여부는 [now] 기준이다. */
    fun readPublishedRecruiting(jobIds: Collection<Long>, now: LocalDateTime): List<Job> =
        if (jobIds.isEmpty()) emptyList() else jobQueryRepository.findPublishedRecruitingByIds(jobIds.toSet(), now)

    /** 광고 노출 관리처럼 여러 공고를 삭제 여부와 관계없이 한 번에 읽는다. 없는 식별자는 결과에서 빠진다. */
    fun readAllIncludingDeleted(jobIds: Collection<Long>): List<Job> =
        if (jobIds.isEmpty()) emptyList() else jobRepository.findAllById(jobIds.toSet())

    fun readForUpdate(jobId: Long): Job =
        jobRepository.findByIdForUpdate(jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /**
     * 하나라도 없거나 삭제됐으면 일부만 바뀌지 않도록 모두 거절하고, 운영자가 고를 수 있게 그 식별자를 메시지에 담는다.
     * 같은 식별자가 여러 번 와도 한 번만 읽는다.
     */
    fun readAllForUpdate(jobIds: Collection<Long>): List<Job> {
        val distinctIds = jobIds.toSet()
        require(distinctIds.isNotEmpty()) { "잠글 채용공고 식별자가 없습니다." }
        val jobs = jobRepository.findAllByIdInForUpdate(distinctIds)
        val missingIds = distinctIds - jobs.mapNotNullTo(HashSet()) { it.id }
        if (missingIds.isNotEmpty()) {
            throw EntityNotFoundException(
                JobErrorCode.JOB_NOT_FOUND,
                "${JobErrorCode.JOB_NOT_FOUND.message} (id: ${missingIds.sorted().joinToString()})",
            )
        }
        return jobs
    }

    /** 삭제는 멱등해야 하므로 이미 삭제된 공고도 잠가 찾는다. */
    fun readForDelete(jobId: Long): Job =
        jobRepository.findIncludingDeletedByIdForUpdate(jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    /** 게시 상태와 무관하게 미삭제 공고를 읽는다. */
    fun readManagementPage(
        condition: JobManagementSearchCondition,
        sortType: JobSortType,
        page: Int,
        size: Int,
    ): JobPageDto {
        validatePageRequest(page, size)
        val result = jobQueryRepository.findManagementPage(
            condition = condition,
            sortType = sortType,
            now = LocalDateTime.now(clock),
            pageable = PageRequest.of(page, size),
        )
        return JobPageDto(
            jobs = result.content,
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
            hasNext = result.hasNext(),
        )
    }

    /** 밀린 것부터 처리하도록 등록 순서대로 읽는다. 검수 상태는 기업회원 공고에만 있다. */
    fun readPendingReviews(): List<Job> =
        jobRepository.findAllByReviewStatusAndDeletedAtIsNullOrderByIdAsc(ContentReviewStatus.PENDING)

    fun countPendingReviews(): Long =
        jobRepository.countByReviewStatusAndDeletedAtIsNull(ContentReviewStatus.PENDING)

    /** 북마크 해제처럼 이미 삭제된 공고에도 허용해야 하는 동작에서만 사용한다. */

    fun readIncludingDeleted(jobId: Long): Job =
        jobRepository.findIncludingDeletedById(jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    fun readOwned(ownerUserId: Long, jobId: Long): Job =
        jobRepository.findByIdAndOwnerUserIdAndDeletedAtIsNull(jobId, ownerUserId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    fun readOwnedPage(ownerUserId: Long, page: Int, size: Int): JobPageDto {
        validatePageRequest(page, size)
        val result = jobRepository.findAllByOwnerUserIdAndDeletedAtIsNull(
            ownerUserId,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")),
        )
        return JobPageDto(
            jobs = result.content,
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
            hasNext = result.hasNext(),
        )
    }

    fun readOwnedForUpdate(ownerUserId: Long, jobId: Long): Job =
        jobRepository.findOwnedByIdForUpdate(ownerUserId, jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)

    fun readOwnedForDelete(ownerUserId: Long, jobId: Long): Job =
        jobRepository.findOwnedByIdForDelete(ownerUserId, jobId)
            ?: throw EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND)
}
