package com.ogonggo.core.job.persistence

import com.ogonggo.core.bookmark.domain.BookmarkSortType
import com.ogonggo.core.job.domain.JobEmploymentType
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.domain.JobBookmarkSearchCondition
import com.ogonggo.core.job.domain.JobCalendarSearchCondition
import com.ogonggo.core.job.domain.JobField
import com.ogonggo.core.job.domain.JobListSortKey
import com.ogonggo.core.job.domain.JobManagementSearchCondition
import com.ogonggo.core.job.domain.JobPublicationStatus
import com.ogonggo.core.job.domain.JobRecruitmentStatus
import com.ogonggo.core.job.domain.JobRole
import com.ogonggo.core.job.domain.JobSearchCondition
import com.ogonggo.core.job.domain.JobSortType
import com.ogonggo.core.job.domain.QJob.job
import com.ogonggo.core.job.domain.QJobAnalysis.jobAnalysis
import com.ogonggo.core.job.domain.QJobBookmark.jobBookmark
import com.ogonggo.core.job.domain.QJobMetric.jobMetric
import com.ogonggo.core.job.domain.QTodayJob.todayJob
import com.ogonggo.core.job.implement.dto.TodayJobDto
import com.ogonggo.core.jpa.pageOf
import com.ogonggo.core.jpa.paged
import com.ogonggo.core.contentreview.domain.ContentSource
import com.querydsl.core.types.OrderSpecifier
import com.querydsl.core.types.Predicate
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.core.types.dsl.CaseBuilder
import com.querydsl.core.types.dsl.Expressions
import com.querydsl.core.types.dsl.StringExpression
import com.querydsl.jpa.JPAExpressions
import com.querydsl.jpa.impl.JPAQuery
import com.querydsl.jpa.impl.JPAQueryFactory
import java.time.LocalDateTime
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository

/**
 * 목록 조회의 필터는 선택적이고 앞으로 계속 늘어나므로 정적 JPQL 대신 동적 쿼리로 조립한다.
 * 필터 하나가 조건 함수 하나에 대응하고 null을 반환하면 where에서 무시되므로,
 * 필터를 추가할 때 조회 계약의 시그니처를 바꾸지 않는다.
 */
@Repository
internal class JobQueryRepository(
    private val queryFactory: JPAQueryFactory,
) {

    /**
     * 공개 목록은 어느 정렬이든 마감되지 않은 비즈니스 등록 공고 중 우선 노출을 끄지 않은 공고를 먼저 두고([companyRecruiting]), 그 뒤에 나머지 공고를 둔다.
     * 두 묶음 안에서는 고른 정렬을 따른다.
     *
     * 우선 여부를 정렬식으로 앞에 두면 정렬 키 인덱스를 타지 못해 조건에 맞는 공고를 전부 읽어 정렬해야 한다.
     * 비즈니스 등록 공고는 소수이므로 두 묶음을 따로 읽어 이어 붙이고, 나머지 공고는 지금처럼 인덱스 순서로 읽는다.
     * 우선 공고 수를 세어 요청한 페이지가 어느 묶음의 어디부터인지 정한다.
     *
     * [companyFirst]가 거짓이면(운영자가 우선 노출을 끄면) 묶음을 나누지 않고 모든 공고를 고른 정렬로 한 번에 읽는다.
     */
    fun findPublishedPage(
        condition: JobSearchCondition,
        sortType: JobSortType,
        now: LocalDateTime,
        companyFirst: Boolean,
        pageable: Pageable,
    ): Page<Job> {
        val predicates = publishedPredicates(condition)
        if (!companyFirst) return findPage(predicates, sortType, PUBLISHED_LATEST, now, pageable)
        val prioritized = companyRecruiting(now)
        val prioritizedCount = queryFactory.select(job.count())
            .from(job)
            .where(*predicates, prioritized)
            .fetchOne() ?: 0L

        val head = if (pageable.offset < prioritizedCount) {
            sorted(queryFactory.selectFrom(job).where(*predicates, prioritized), sortType, PUBLISHED_LATEST, now)
                .paged(pageable)
                .fetch()
        } else {
            emptyList()
        }
        val remaining = pageable.pageSize - head.size
        val tail = if (remaining > 0) {
            sorted(queryFactory.selectFrom(job).where(*predicates, prioritized.not()), sortType, PUBLISHED_LATEST, now)
                .offset(maxOf(pageable.offset - prioritizedCount, 0L))
                .limit(remaining.toLong())
                .fetch()
        } else {
            emptyList()
        }

        val countQuery = queryFactory.select(job.count())
            .from(job)
            .where(*predicates)

        return pageOf(head + tail, pageable, countQuery)
    }

    /**
     * 기업이 비즈니스로 등록했고 아직 마감되지 않았으며 운영자가 우선 노출을 끄지 않은 공고다([Job.priorityExposed]).
     * 마감 처리됐거나 모집 종료 일시가 지나면 다른 공고와 같이 정렬한다.
     * 자동 마감 작업은 매시 돌므로 그 사이에 종료 일시가 지난 공고도 바로 빼도록 종료 일시를 함께 본다.
     * 상시 모집처럼 종료 일시가 없는 공고는 마감 처리 전까지 마감되지 않은 것으로 본다.
     */
    private fun companyRecruiting(now: LocalDateTime): BooleanExpression =
        job.source.eq(ContentSource.COMPANY)
            .and(job.priorityExposed.isTrue)
            .and(recruiting())
            .and(job.recruitmentEndAt.isNull.or(job.recruitmentEndAt.goe(now)))

    /**
     * 북마크한 공고 중 게시된 것만 읽는다. 선택 필터는 공개 목록과 같고, 지원 단계와 모집 상태로 더 좁힐 수 있다.
     * 공고와 북마크는 연관관계가 없으므로 명시적으로 조인한다.
     */
    fun findBookmarkedPublishedPage(
        userId: Long,
        condition: JobSearchCondition,
        bookmarkCondition: JobBookmarkSearchCondition,
        pageable: Pageable,
    ): Page<Job> {
        val predicates = arrayOf(
            jobBookmark.userId.eq(userId),
            jobBookmark.deletedAt.isNull,
            bookmarkCondition.applicationStatus?.let { jobBookmark.applicationStatus.eq(it) },
            *publishedPredicates(condition),
        )
        val content = queryFactory.select(job)
            .from(job)
            .join(jobBookmark).on(jobBookmark.jobId.eq(job.id))
            .where(*predicates)
            .orderBy(*bookmarkOrders(bookmarkCondition.sortType))
            .paged(pageable)
            .fetch()

        val countQuery = queryFactory.select(job.count())
            .from(job)
            .join(jobBookmark).on(jobBookmark.jobId.eq(job.id))
            .where(*predicates)

        return pageOf(content, pageable, countQuery)
    }

    /**
     * 이 식별자들 중 게시 중이고 마감되지 않은 공고다. 순서는 정하지 않는다.
     * 자동 마감 작업 사이에 종료 일시가 지난 공고도 바로 빼도록 종료 일시를 함께 본다.
     */
    fun findPublishedRecruitingByIds(jobIds: Collection<Long>, now: LocalDateTime): List<Job> =
        queryFactory.selectFrom(job)
            .where(
                *recruitingPredicates(),
                job.id.`in`(jobIds),
                job.recruitmentEndAt.isNull.or(job.recruitmentEndAt.goe(now)),
            )
            .fetch()

    /**
     * 모집 기간이 조회 범위와 겹치는 게시 공고를 종료 일시순으로 읽는다. 기간이 없는 공고는 달력에 놓을 수 없어 뺀다.
     * 마감일 기준이면 겹치는 공고가 아니라 모집 종료 일시가 범위 안에 있는 공고만 읽는다.
     * 선택 필터와 검색어는 공개 목록과 같다.
     * 북마크는 공고당 사용자별로 한 행뿐이므로 조인 대신 존재 여부로 걸러 행이 늘지 않게 한다.
     */
    fun findPublishedCalendar(
        condition: JobSearchCondition,
        calendarCondition: JobCalendarSearchCondition,
        rangeStart: LocalDateTime,
        rangeEndExclusive: LocalDateTime,
    ): List<Job> =
        queryFactory.selectFrom(job)
            .where(
                *publishedPredicates(condition),
                job.recruitmentStartAt.isNotNull,
                job.recruitmentEndAt.isNotNull,
                job.recruitmentEndAt.goe(rangeStart),
                if (calendarCondition.deadlineOnly) {
                    job.recruitmentEndAt.lt(rangeEndExclusive)
                } else {
                    job.recruitmentStartAt.lt(rangeEndExclusive)
                },
                recruiting().takeIf { calendarCondition.excludeClosed },
                calendarCondition.bookmarkedUserId?.let(::bookmarkedBy),
            )
            .orderBy(job.recruitmentEndAt.asc(), job.id.asc())
            .fetch()

    private fun bookmarkedBy(userId: Long): BooleanExpression =
        JPAExpressions.selectOne()
            .from(jobBookmark)
            .where(
                jobBookmark.jobId.eq(job.id),
                jobBookmark.userId.eq(userId),
                jobBookmark.deletedAt.isNull,
            )
            .exists()

    private fun bookmarkOrders(sortType: BookmarkSortType): Array<OrderSpecifier<*>> = when (sortType) {
        BookmarkSortType.RECENTLY_SAVED -> arrayOf(jobBookmark.updatedAt.desc(), jobBookmark.id.desc())
    }

    /**
     * 관리 목록은 게시 상태를 고정하지 않으므로 게시 인덱스를 타지 못하고 식별자 역순으로 훑는다.
     * 관리자만 쓰는 목록이라 사용자 목록처럼 인덱스를 필터마다 두지 않는다.
     */
    fun findManagementPage(
        condition: JobManagementSearchCondition,
        sortType: JobSortType,
        now: LocalDateTime,
        pageable: Pageable,
    ): Page<Job> = findPage(managementPredicates(condition), sortType, REGISTERED_LATEST, now, pageable)

    private fun findPage(
        predicates: Array<Predicate?>,
        sortType: JobSortType,
        latestOrders: Array<OrderSpecifier<*>>,
        now: LocalDateTime,
        pageable: Pageable,
    ): Page<Job> {
        val content = sorted(queryFactory.selectFrom(job).where(*predicates), sortType, latestOrders, now)
            .paged(pageable)
            .fetch()

        val countQuery = queryFactory.select(job.count())
            .from(job)
            .where(*predicates)

        return pageOf(content, pageable, countQuery)
    }

    /**
     * 조회 수 인덱스를 높은 순으로 읽으며 공고를 기본 키로 붙이고, 모집 중인 공고가 limit건 모이면 멈춘다.
     * 공고에서 출발하면 게시 공고 전체를 읽어 정렬해야 하므로 지표에서 출발한다.
     * 상위 지표만 먼저 고르면 그중 마감된 공고가 빠져 limit건을 채우지 못하므로 한 쿼리에서 거른다.
     * 지표 행은 첫 조회 시점에 생기므로 한 번도 조회되지 않은 공고는 대상이 아니다.
     * 고용 형태가 없으면 모든 고용 형태를 대상으로 한다.
     */
    fun findPopularRecruiting(employmentType: JobEmploymentType?, limit: Int): List<Job> =
        queryFactory.select(job)
            .from(jobMetric)
            .join(job).on(job.id.eq(jobMetric.jobId))
            .where(*recruitingPredicates(), employmentTypeEq(employmentType))
            .orderBy(jobMetric.viewCount.desc(), jobMetric.jobId.desc())
            .limit(limit.toLong())
            .fetch()

    /**
     * 직무가 주어진 값 중 하나이고 사용자에게 보이는 등록 일시가 [since] 이후인 마감 전 공고 수.
     * 값 목록이 비면 조건 없이 세게 되므로 호출하는 쪽이 막는다.
     */
    fun countOpenByJobRolesRegisteredSince(jobRoles: Collection<JobRole>, since: LocalDateTime, now: LocalDateTime): Long =
        queryFactory.select(job.count())
            .from(job)
            .where(*openPredicates(now), registeredSince(since), job.jobRole.`in`(jobRoles))
            .fetchOne() ?: 0L

    /** 사용자에게 보이는 등록 일시가 [since] 이후인 마감 전 공고 수. */
    fun countOpenRegisteredSince(since: LocalDateTime, now: LocalDateTime): Long =
        queryFactory.select(job.count())
            .from(job)
            .where(*openPredicates(now), registeredSince(since))
            .fetchOne() ?: 0L

    /**
     * 마감 전 공고: 게시 중인 미삭제 모집 중 공고 중 모집 종료 일시가 없거나 [now] 이후인 것.
     * 자동 마감 작업이 돌기 전이라 저장된 모집 상태가 아직 모집 중인 공고도 종료 일시가 지났으면 뺀다.
     */
    private fun openPredicates(now: LocalDateTime): Array<Predicate> = arrayOf(
        *recruitingPredicates(),
        job.recruitmentEndAt.isNull.or(job.recruitmentEndAt.goe(now)),
    )

    /** 사용자에게 보이는 등록 일시([com.ogonggo.core.job.domain.Job.publicRegisteredAt]): 기업회원 공고는 처음 승인한 일시, 그 밖에는 등록 일시다. */
    private fun registeredSince(since: LocalDateTime): BooleanExpression =
        job.firstApprovedAt.coalesce(job.createdAt).goe(since)

    /**
     * 직무·산업이 주어진 값 중 하나와 정확히 같은 모집 중 공고를 조회수순으로 읽는다.
     * 값 목록이 비면 그 조건을 걸지 않으므로, 둘 다 비었는지는 호출하는 쪽이 막는다.
     * 조건으로 먼저 좁힌 뒤 정렬하므로 인기 공고와 달리 한 번도 조회되지 않은 공고도 0으로 포함한다.
     */
    fun findRecruitingMatched(
        jobRoles: Collection<JobRole>,
        industries: Collection<String>,
        excludedJobIds: Collection<Long>,
        limit: Int,
    ): List<Job> =
        queryFactory.selectFrom(job)
            .leftJoin(jobMetric).on(jobMetric.jobId.eq(job.id))
            .where(
                *recruitingPredicates(),
                jobRoles.takeIf { it.isNotEmpty() }?.let { job.jobRole.`in`(it) },
                industries.takeIf { it.isNotEmpty() }?.let { job.industry.`in`(it) },
                excludedJobIds.takeIf { it.isNotEmpty() }?.let { job.id.notIn(it) },
            )
            .orderBy(VIEW_COUNT_OR_ZERO.desc(), job.id.desc())
            .limit(limit.toLong())
            .fetch()

    /**
     * 운영자가 고른 오늘의 공고를 고른 순서대로 읽는다. 공고와 오늘의 공고는 연관관계가 없으므로 명시적으로 조인한다.
     * 고른 뒤에 삭제된 공고는 항상 빼고, 게시 중인 공고만 볼지는 호출하는 쪽이 정한다.
     */
    /** 사용자에게 보이는 오늘의 공고, 즉 게시 중이고 삭제되지 않은 공고의 직군을 겹치지 않게 읽는다. 직군이 없는 공고는 뺀다. */
    fun findPublishedTodayJobFields(): Set<JobField> =
        queryFactory.selectDistinct(job.jobField)
            .from(todayJob)
            .join(job).on(job.id.eq(todayJob.jobId))
            .where(
                todayJob.deletedAt.isNull,
                job.deletedAt.isNull,
                job.publicationStatus.eq(JobPublicationStatus.PUBLISHED),
                job.jobField.isNotNull,
            )
            .fetch()
            .filterNotNull()
            .toSet()

    fun findToday(publishedOnly: Boolean): List<TodayJobDto.Response> =
        queryFactory.select(todayJob, job)
            .from(todayJob)
            .join(job).on(job.id.eq(todayJob.jobId))
            .where(
                todayJob.deletedAt.isNull,
                job.deletedAt.isNull,
                job.publicationStatus.eq(JobPublicationStatus.PUBLISHED).takeIf { publishedOnly },
            )
            .orderBy(todayJob.displayOrder.asc(), todayJob.id.asc())
            .fetch()
            .map { tuple ->
                val selected = requireNotNull(tuple.get(todayJob))
                TodayJobDto.Response(
                    job = requireNotNull(tuple.get(job)),
                    recommendationTitle = selected.recommendationTitle,
                    recommendationDescription = selected.recommendationDescription,
                )
            }

    /** 마감 처리됐거나 모집 종료 일시가 지난 공고는 지원할 수 없으므로 추천 목록에서 뺀다. */
    private fun recruitingPredicates(): Array<Predicate> = arrayOf(
        job.publicationStatus.eq(JobPublicationStatus.PUBLISHED),
        job.deletedAt.isNull,
        recruiting(),
    )

    /** 게시 상태와 삭제 여부는 클라이언트가 고를 수 없는 고정 조건이므로 항상 앞에 둔다. */
    private fun publishedPredicates(condition: JobSearchCondition): Array<Predicate?> = arrayOf(
        job.publicationStatus.eq(JobPublicationStatus.PUBLISHED),
        job.deletedAt.isNull,
        condition.employmentTypes.takeIf { it.isNotEmpty() }?.let { job.employmentType.`in`(it) },
        condition.experienceTypes.takeIf { it.isNotEmpty() }?.let { job.experienceType.`in`(it) },
        condition.jobField?.let(job.jobField::eq),
        condition.jobRoles.takeIf { it.isNotEmpty() }?.let { job.jobRole.`in`(it) },
        condition.region?.let(job.region::eq),
        condition.subRegion?.let(job.subRegion::eq),
        publishedKeywordContains(condition.keyword),
        condition.recruitmentStatus?.let(job.recruitmentStatus::eq),
    )

    private fun managementPredicates(condition: JobManagementSearchCondition): Array<Predicate?> =
        arrayOf(
            job.deletedAt.isNull,
            publishedEq(condition.published),
            sourceEq(condition.source),
            condition.reviewStatus?.let(job.reviewStatus::eq),
            condition.recruitmentStatus?.let(job.recruitmentStatus::eq),
            condition.jobField?.let(job.jobField::eq),
            condition.jobRoles.takeIf { it.isNotEmpty() }?.let { job.jobRole.`in`(it) },
            keywordContains(condition.keyword),
            condition.registeredFrom?.let { job.createdAt.goe(it.atStartOfDay()) },
            condition.registeredTo?.let { job.createdAt.lt(it.plusDays(1).atStartOfDay()) },
            condition.inspected?.let { if (it) job.inspectedAt.isNotNull else job.inspectedAt.isNull },
        )

    private fun employmentTypeEq(employmentType: JobEmploymentType?): BooleanExpression? =
        employmentType?.let(job.employmentType::eq)

    private fun publishedEq(published: Boolean?): BooleanExpression? = when (published) {
        null -> null
        true -> job.publicationStatus.eq(JobPublicationStatus.PUBLISHED)
        false -> job.publicationStatus.ne(JobPublicationStatus.PUBLISHED)
    }

    private fun sourceEq(source: ContentSource?): BooleanExpression? = source?.let { job.source.eq(it) }

    /** 저장된 모집 상태로 거른다. 종료 일시가 지난 공고는 매시 자동 마감 작업 전까지 모집 중으로 남는다. */
    private fun recruiting(): BooleanExpression = job.recruitmentStatus.eq(JobRecruitmentStatus.RECRUITING)

    /**
     * 검색어는 인덱스로 좁힐 수 없어 다른 조건으로 고른 행을 차례로 확인한다.
     * 대소문자를 가리지 않아 영문 직무명을 어떻게 입력해도 같은 결과를 준다.
     * 검색어의 와일드카드는 QueryDSL이 이스케이프하므로 사용자가 전체 조회를 유발할 수 없다.
     */
    private fun keywordContains(keyword: String?): BooleanExpression? {
        if (keyword.isNullOrBlank()) {
            return null
        }
        return job.title.containsIgnoreCase(keyword)
            .or(job.companyName.containsIgnoreCase(keyword))
    }

    /**
     * 공개 목록의 검색어는 제목·회사명에 더해 공고 분석의 자격 요건·우대 사항도 본다.
     * "중국어", "샤오홍슈"처럼 지원 조건에 적힌 단어로 공고를 찾을 수 있게 하기 위해서다.
     * 사용자가 상세 화면에서 보는 자격 요건·우대 사항이 분석의 `required`·`preferred`라서 그 두 배열만 찾는다.
     * 분석 JSON 전체를 찾으면 주요 업무나 역량 설명에 있는 단어까지 걸린다.
     *
     * 본문이 바뀐 낡은 분석도 함께 찾는다. 본문 해시를 애플리케이션이 계산해 쿼리로 거를 수 없고,
     * 낡은 분석은 곧 다시 분석되기 때문이다.
     */
    private fun publishedKeywordContains(keyword: String?): BooleanExpression? {
        val byTitleOrCompany = keywordContains(keyword) ?: return null
        val byConditions = JPAExpressions.selectOne()
            .from(jobAnalysis)
            .where(
                jobAnalysis.jobId.eq(job.id),
                analysisArray(REQUIRED_PATH).containsIgnoreCase(keyword)
                    .or(analysisArray(PREFERRED_PATH).containsIgnoreCase(keyword)),
            )
            .exists()
        return byTitleOrCompany.or(byConditions)
    }

    /** 분석 JSON에서 배열 하나를 글로 꺼낸다. 비교는 글로 하므로 JSON 값을 문자열로 바꾼다. */
    private fun analysisArray(path: String): StringExpression = Expressions.stringTemplate(
        "cast(function('json_extract', {0}, {1}) as String)",
        jobAnalysis.content,
        Expressions.constant(path),
    )

    /**
     * 지표 조인은 조회수순에만 필요하므로 그 정렬에서만 건다.
     * 최신순까지 조인하면 정렬을 인덱스로 해결할 수 없다.
     * 지표 행은 첫 지표 발생 시점에 생기므로 아직 없는 공고는 0으로 본다.
     * 조회 수가 같을 때 페이지가 흔들리지 않도록 식별자로 순서를 확정한다.
     * 최신순은 목록마다 기준이 달라 호출하는 쪽이 정한다.
     */
    private fun sorted(
        query: JPAQuery<Job>,
        sortType: JobSortType,
        latestOrders: Array<OrderSpecifier<*>>,
        now: LocalDateTime,
    ): JPAQuery<Job> = when (sortType) {
        JobSortType.LATEST -> query.orderBy(*latestOrders)

        JobSortType.VIEW_COUNT -> query
            .leftJoin(jobMetric).on(jobMetric.jobId.eq(job.id))
            .orderBy(VIEW_COUNT_OR_ZERO.desc(), job.id.desc())

        JobSortType.DEADLINE -> query.orderBy(*deadlineOrders(now))
    }

    /**
     * 마감 임박순은 모집 중이고 종료 일시가 남은 공고를 종료 일시가 가까운 순서로 먼저 두고,
     * 종료 일시가 없는 상시 채용을 그 뒤에, 마감된 공고를 맨 뒤에 둔다.
     * 자동 마감 작업은 매시 돌므로 종료 일시가 지났지만 아직 모집 중으로 남은 공고도 [now]로 보고 마감 쪽에 둔다.
     * 묶음을 정렬식으로 가르므로 인덱스를 타지 못하고 조건에 맞는 공고를 읽어 정렬한다. 조회수순과 같은 비용이다.
     */
    private fun deadlineOrders(now: LocalDateTime): Array<OrderSpecifier<*>> {
        val recruiting = recruiting()
        val group = CaseBuilder()
            .`when`(recruiting.and(job.recruitmentEndAt.goe(now))).then(DEADLINE_UPCOMING)
            .`when`(recruiting.and(job.recruitmentEndAt.isNull)).then(DEADLINE_ALWAYS_OPEN)
            .otherwise(DEADLINE_CLOSED)
        return arrayOf(group.asc(), job.recruitmentEndAt.asc(), job.id.desc())
    }

    companion object {
        private const val REQUIRED_PATH = "$.required"
        private const val PREFERRED_PATH = "$.preferred"

        /** 마감 임박순의 묶음 순서다. 작은 값이 앞에 온다. */
        private const val DEADLINE_UPCOMING = 0
        private const val DEADLINE_ALWAYS_OPEN = 1
        private const val DEADLINE_CLOSED = 2

        /**
         * 공개 목록의 최신순은 크롤러 공고를 앞에 두고 같은 날 등록한 공고를 섞은 정렬 키를 따른다([JobListSortKey]).
         * 정렬 키가 같으면 페이지가 흔들리지 않도록 식별자로 순서를 확정한다.
         */
        private val PUBLISHED_LATEST: Array<OrderSpecifier<*>> = arrayOf(job.listSortKey.desc(), job.id.desc())

        /** 관리 목록은 등록한 순서를 그대로 보여야 하므로 식별자 역순이다. */
        private val REGISTERED_LATEST: Array<OrderSpecifier<*>> = arrayOf(job.id.desc())

        /** 지표 행이 없는 공고를 조회 수 0으로 취급한다. */
        private val VIEW_COUNT_OR_ZERO = Expressions.numberTemplate(
            Long::class.javaObjectType,
            "coalesce({0}, 0)",
            jobMetric.viewCount,
        )
    }
}
