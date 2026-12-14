package com.ogonggo.core.job.implement

import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.jpa.H2JsonFunctions
import com.ogonggo.core.job.domain.JobAnalysis
import com.ogonggo.core.job.persistence.JobAnalysisJpaRepository
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.job.domain.JobEducationLevel
import com.ogonggo.core.job.domain.JobEmploymentType
import com.ogonggo.core.job.domain.JobExperienceType
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.domain.JobApplicationStatus
import com.ogonggo.core.job.domain.JobBookmarkSearchCondition
import com.ogonggo.core.job.domain.JobCalendarSearchCondition
import com.ogonggo.core.job.domain.JobField
import com.ogonggo.core.job.domain.JobPublicationStatus
import com.ogonggo.core.job.domain.JobRecruitmentStatus
import com.ogonggo.core.job.domain.JobRecruitmentType
import com.ogonggo.core.job.domain.JobRole
import com.ogonggo.core.job.domain.JobSearchCondition
import com.ogonggo.core.job.domain.JobSortType
import com.ogonggo.core.job.error.JobErrorCode
import com.ogonggo.core.job.implement.dto.JobAppendDto
import com.ogonggo.core.job.implement.dto.JobMetricDto
import com.ogonggo.core.job.implement.dto.JobPageDto
import com.ogonggo.core.job.implement.dto.JobUpdateDto
import com.ogonggo.core.job.persistence.JobBookmarkJpaRepository
import com.ogonggo.core.job.persistence.JobJpaRepository
import com.ogonggo.core.job.persistence.JobMetricJpaRepository
import com.ogonggo.core.job.persistence.JobQueryRepository
import com.ogonggo.core.job.persistence.JobTagJpaRepository
import com.ogonggo.core.job.persistence.TagJpaRepository
import com.ogonggo.core.region.domain.Region
import com.ogonggo.core.region.domain.SubRegion
import com.ogonggo.core.contentreview.domain.ContentSource
import com.ogonggo.core.contentreview.implement.ContentRejectionManager
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDateTime

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Sql(statements = [H2JsonFunctions.CREATE_ALIAS])
@Import(
    JobReader::class,
    JobQueryRepository::class,
    JobAppender::class,
    JobManager::class,
    AdvertisementContractManager::class,
    JobBookmarkReader::class,
    JobBookmarkManager::class,
    JobMetricReader::class,
    JobMetricManager::class,
    JobMetricAppender::class,
    JobTagAppender::class,
    TagAppender::class,
    ContentRejectionManager::class,
)
internal class JobImplementPersistenceTest @Autowired constructor(
    private val jobReader: JobReader,
    private val jobAppender: JobAppender,
    private val jobManager: JobManager,
    private val jobBookmarkReader: JobBookmarkReader,
    private val jobBookmarkManager: JobBookmarkManager,
    private val jobMetricReader: JobMetricReader,
    private val jobMetricManager: JobMetricManager,
    private val jobTagAppender: JobTagAppender,
    private val tagRepository: TagJpaRepository,
    private val jobTagRepository: JobTagJpaRepository,
    private val jobBookmarkRepository: JobBookmarkJpaRepository,
    private val jobMetricRepository: JobMetricJpaRepository,
    private val jobRepository: JobJpaRepository,
    private val jobAnalysisRepository: JobAnalysisJpaRepository,
) {

    @Test
    fun `외부 식별값으로 수집한 공고는 지운 뒤에도 수집한 것으로 보고 크롤러는 다룰 수 없다`() {
        // given
        val collected = jobAppender.append(createCommand().copy(source = ContentSource.WORK24, externalId = "K1"))
        val jobId = checkNotNull(collected.id)

        // when
        jobManager.delete(jobReader.readForDelete(jobId), LocalDateTime.of(2026, 9, 29, 4, 0))

        // then
        assertTrue(jobReader.existsByExternalId(ContentSource.WORK24, "K1"))
        assertFalse(jobReader.existsByExternalId(ContentSource.WORK24, "K2"))
        val exception = assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledForDelete(jobId) }
        assertEquals(JobErrorCode.JOB_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `소유자 없이 수집한 공고는 크롤링과 고용24 모두 찾고 기업회원 공고는 찾지 않는다`() {
        // given
        val crawled = checkNotNull(jobAppender.append(createCommand()).id)
        val work24 = checkNotNull(
            jobAppender.append(createCommand().copy(source = ContentSource.WORK24, externalId = "K1")).id,
        )
        val company = checkNotNull(jobAppender.append(createCommand(ownerUserId = USER_ID)).id)

        // when, then
        assertEquals(crawled, jobReader.readCollectedForUpdate(crawled).id)
        assertEquals(work24, jobReader.readCollectedForUpdate(work24).id)
        val exception = assertThrows(EntityNotFoundException::class.java) { jobReader.readCollectedForUpdate(company) }
        assertEquals(JobErrorCode.JOB_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `같은 등록 경로에서 같은 외부 식별값은 두 번 저장할 수 없다`() {
        jobAppender.append(createCommand().copy(source = ContentSource.WORK24, externalId = "K1"))

        assertThrows(DataIntegrityViolationException::class.java) {
            jobAppender.append(createCommand().copy(source = ContentSource.WORK24, externalId = "K1"))
            jobRepository.flush()
        }
    }

    @Test
    fun `Appender로 저장하고 Reader로 조회한다`() {
        val savedJob = jobAppender.append(createCommand())

        assertNotNull(savedJob.id)
        assertEquals(savedJob.id, jobReader.read(checkNotNull(savedJob.id)).id)
    }

    @Test
    fun `사용자 조회는 게시된 공고만 반환한다`() {
        val savedJob = jobAppender.append(createCommand())
        val jobId = checkNotNull(savedJob.id)

        val exception = assertThrows(EntityNotFoundException::class.java) { jobReader.readPublished(jobId) }
        assertEquals(JobErrorCode.JOB_NOT_FOUND, exception.errorCode)

        val lockedJob = jobReader.readForUpdate(jobId)
        jobManager.publish(lockedJob)

        assertEquals(JobPublicationStatus.PUBLISHED, jobReader.readPublished(jobId).publicationStatus)
    }

    @Test
    fun `사용자 공고 목록 최신순은 늦게 등록한 날의 공고를 경로와 관계없이 먼저 두고 같은 날에는 크롤러 공고를 먼저 두며 게시된 미삭제 공고만 페이징한다`() {
        // given
        val oldCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 28, 10, 0))
        val sameDayWork24 = appendAndPublish(
            createCommand().copy(source = ContentSource.WORK24, externalId = "K0"),
            LocalDateTime.of(2026, 9, 29, 9, 0),
        )
        val newCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 29, 10, 0))
        val deletedCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 30, 10, 0))
        val newestWork24 = appendAndPublish(
            createCommand().copy(source = ContentSource.WORK24, externalId = "K1"),
            LocalDateTime.of(2026, 9, 30, 10, 0),
        )
        jobManager.delete(jobReader.read(deletedCrawled), NOW)

        // when
        val pages = (0..3).map { readPage(page = it, size = 1, sortType = JobSortType.LATEST) }

        // then
        assertEquals(listOf(newestWork24, newCrawled, sameDayWork24, oldCrawled), pages.flatMap { page -> page.jobs.map { it.id } })
        assertEquals(4L, pages.first().totalElements)
        assertEquals(listOf(true, true, true, false), pages.map { it.hasNext })
    }

    @Test
    fun `같은 날 등록한 공고는 등록 순서와 다르게 섞여도 페이지를 넘기며 빠지거나 겹치지 않는다`() {
        // given
        val registeredAt = LocalDateTime.of(2026, 9, 30, 10, 0)
        val jobIds = (1..30).map { appendAndPublish(createCommand(), registeredAt) }

        // when
        val pages = (0..2).map { readPage(page = it, size = 10, sortType = JobSortType.LATEST) }
        val listed = pages.flatMap { page -> page.jobs.map { checkNotNull(it.id) } }

        // then
        assertEquals(jobIds.toSet(), listed.toSet())
        assertEquals(jobIds.size, listed.size)
        // 30건이 우연히 등록 역순 그대로 나올 확률은 30!분의 1이다.
        assertNotEquals(jobIds.reversed(), listed)
    }

    @Test
    fun `공개 목록은 어느 정렬이든 마감되지 않은 비즈니스 등록 공고를 맨 앞에 두고 페이지를 넘겨도 빠지거나 겹치지 않는다`() {
        // given
        val oldCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 28, 10, 0))
        val newCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 29, 10, 0))
        val companyOpen = appendAndApprove(createCommand(ownerUserId = USER_ID), LocalDateTime.of(2026, 9, 1, 10, 0))
        val companyExpiring = appendAndApprove(
            createCommand(ownerUserId = USER_ID, recruitmentEndAt = LocalDateTime.of(2026, 10, 5, 23, 59)),
            LocalDateTime.of(2026, 9, 2, 10, 0),
        )
        val companyClosed = appendAndApprove(createCommand(ownerUserId = USER_ID), LocalDateTime.of(2026, 9, 3, 10, 0))
        jobManager.close(jobReader.read(companyClosed), NOW)
        view(jobReader.read(newCrawled), times = 3)

        // when
        val beforeDeadline = LocalDateTime.of(2026, 10, 1, 12, 0)
        val afterDeadline = LocalDateTime.of(2026, 10, 6, 0, 0)
        val latestBefore = (0..2).map { readPage(page = it, size = 2, now = beforeDeadline) }
        val latestAfter = (0..2).map { readPage(page = it, size = 2, now = afterDeadline) }
        val viewCountBefore = readPage(page = 0, size = 10, sortType = JobSortType.VIEW_COUNT, now = beforeDeadline)

        // then
        assertEquals(
            listOf(companyExpiring, companyOpen, newCrawled, oldCrawled, companyClosed),
            latestBefore.flatMap { page -> page.jobs.map { it.id } },
        )
        assertEquals(5L, latestBefore.first().totalElements)
        assertEquals(listOf(true, true, false), latestBefore.map { it.hasNext })
        // 모집 종료 일시가 지나면 자동 마감 전이라도 다른 공고와 같이 정렬한다.
        assertEquals(
            listOf(companyOpen, newCrawled, oldCrawled, companyClosed, companyExpiring),
            latestAfter.flatMap { page -> page.jobs.map { it.id } },
        )
        // 조회 수가 가장 많은 공고도 우선 공고 뒤에 온다.
        assertEquals(
            listOf(companyExpiring, companyOpen, newCrawled),
            viewCountBefore.jobs.take(3).map { it.id },
        )
    }

    @Test
    fun `우선 노출을 끄면 마감되지 않은 기업회원 공고도 같은 날 등록한 크롤링 공고와 섞이고 페이지를 넘겨도 빠지거나 겹치지 않는다`() {
        // given
        val oldCrawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 28, 10, 0))
        val companyOld = appendAndApprove(createCommand(ownerUserId = USER_ID), LocalDateTime.of(2026, 9, 1, 10, 0))
        val sameDay = LocalDateTime.of(2026, 9, 29, 10, 0)
        val sameDayIds = (1..4).map { appendAndPublish(createCommand(), sameDay) } +
            (1..4).map { appendAndApprove(createCommand(ownerUserId = USER_ID), sameDay) }
        val work24 = appendAndPublish(
            createCommand().copy(source = ContentSource.WORK24, externalId = "K1"),
            LocalDateTime.of(2026, 9, 30, 10, 0),
        )

        // when
        val pages = (0..3).map { readPage(page = it, size = 3, now = LocalDateTime.of(2026, 10, 1, 12, 0), companyFirst = false) }
        val listed = pages.flatMap { page -> page.jobs.map { checkNotNull(it.id) } }

        // then
        // 등록일이 가장 늦은 고용24 공고가 먼저 오고, 9월 29일 공고는 경로와 관계없이 그날의 무작위 순서로 섞이고,
        // 그 뒤에 등록일 순서대로 이어진다.
        assertEquals(work24, listed.first())
        assertEquals(sameDayIds.toSet(), listed.drop(1).take(8).toSet())
        assertEquals(listOf(oldCrawled, companyOld), listed.drop(9))
        assertEquals(11L, pages.first().totalElements)
        assertEquals(listOf(true, true, true, false), pages.map { it.hasNext })
    }

    @Test
    fun `공고별 우선 노출을 끈 기업회원 공고는 전체 설정이 켜져 있어도 앞에 두지 않고 다시 켜면 다음 조회부터 앞에 둔다`() {
        // given
        val crawled = appendAndPublish(createCommand(), LocalDateTime.of(2026, 9, 29, 10, 0))
        val companyExposed = appendAndApprove(createCommand(ownerUserId = USER_ID), LocalDateTime.of(2026, 9, 1, 10, 0))
        val companyOptedOut = appendAndApprove(createCommand(ownerUserId = USER_ID), LocalDateTime.of(2026, 9, 2, 10, 0))
        val now = LocalDateTime.of(2026, 10, 1, 12, 0)

        // when
        jobManager.changePriorityExposed(jobReader.read(companyOptedOut), false)
        val optedOutPages = (0..2).map { readPage(page = it, size = 1, now = now) }
        jobManager.changePriorityExposed(jobReader.read(companyOptedOut), true)
        val restored = readPage(page = 0, size = 10, now = now)

        // then
        // 끈 공고는 다른 공고와 같이 최신순(등록일) 자리로 가고, 페이지를 넘겨도 빠지거나 겹치지 않는다.
        assertEquals(listOf(companyExposed, crawled, companyOptedOut), optedOutPages.flatMap { page -> page.jobs.map { it.id } })
        assertEquals(3L, optedOutPages.first().totalElements)
        assertEquals(listOf(companyOptedOut, companyExposed, crawled), restored.jobs.map { it.id })
    }

    @Test
    fun `마감 임박순은 종료 일시가 남은 공고를 가까운 순서로 두고 상시 채용과 마감 공고를 차례로 뒤에 둔다`() {
        // given
        val registeredAt = LocalDateTime.of(2026, 9, 29, 10, 0)
        val later = appendAndPublish(createCommand(recruitmentEndAt = LocalDateTime.of(2026, 10, 20, 23, 59)), registeredAt)
        val alwaysOpen = appendAndPublish(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN), registeredAt)
        val closed = appendAndPublish(createCommand(recruitmentEndAt = LocalDateTime.of(2026, 10, 10, 23, 59)), registeredAt)
        jobManager.close(jobReader.read(closed), registeredAt)
        val sooner = appendAndPublish(createCommand(recruitmentEndAt = LocalDateTime.of(2026, 10, 5, 23, 59)), registeredAt)
        val expired = appendAndPublish(createCommand(recruitmentEndAt = LocalDateTime.of(2026, 9, 30, 23, 59)), registeredAt)

        // when
        val pages = (0..2).map {
            readPage(page = it, size = 2, sortType = JobSortType.DEADLINE, now = LocalDateTime.of(2026, 10, 1, 12, 0))
        }

        // then
        // 종료 일시가 지났지만 자동 마감 전이라 모집 중으로 남은 공고도 마감 쪽에 둔다.
        assertEquals(
            listOf(sooner, later, alwaysOpen, expired, closed),
            pages.flatMap { page -> page.jobs.map { it.id } },
        )
        assertEquals(5L, pages.first().totalElements)
    }

    /** 비즈니스 등록 공고는 검수를 승인해야 게시된다. */
    private fun appendAndApprove(command: JobAppendDto, registeredAt: LocalDateTime): Long {
        val job = jobAppender.append(command, registeredAt)
        jobManager.approveReview(job, registeredAt)
        return checkNotNull(job.id)
    }

    private fun appendAndPublish(command: JobAppendDto, registeredAt: LocalDateTime): Long {
        val job = jobAppender.append(command, registeredAt)
        jobManager.publish(job)
        return checkNotNull(job.id)
    }

    @Test
    fun `사용자 공고 목록의 페이지 범위를 검증한다`() {
        assertThrows(IllegalArgumentException::class.java) { readPage(page = -1, size = 20) }
        assertThrows(IllegalArgumentException::class.java) { readPage(page = 0, size = 0) }
        assertThrows(IllegalArgumentException::class.java) { readPage(page = 0, size = 101) }
    }

    @Test
    fun `공고 달력은 조회 기간과 모집 기간이 겹치는 게시 공고만 반환한다`() {
        val spanning = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 7, 20, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 9, 5, 23, 59),
            ),
        )
        val inside = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 10, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 20, 23, 59),
            ),
        )
        val before = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 7, 1, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 7, 31, 23, 59),
            ),
        )
        val alwaysOpen = jobAppender.append(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN))
        val draft = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 31, 23, 59),
            ),
        )
        val deleted = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 31, 23, 59),
            ),
        )
        listOf(spanning, inside, before, alwaysOpen, deleted).forEach(jobManager::publish)
        jobManager.delete(deleted, LocalDateTime.of(2026, 8, 27, 12, 0))

        val result = jobReader.readPublishedCalendar(
            condition = JobSearchCondition.NONE,
            calendarCondition = JobCalendarSearchCondition.NONE,
            rangeStart = LocalDateTime.of(2026, 8, 1, 0, 0),
            rangeEndExclusive = LocalDateTime.of(2026, 9, 1, 0, 0),
        )

        assertEquals(listOf(inside.id, spanning.id), result.map { it.id })
        assertEquals(JobPublicationStatus.DRAFT, draft.publicationStatus)
    }

    @Test
    fun `공고 달력은 목록과 같은 필터와 검색어로 좁힌다`() {
        // given
        fun appendInRange(
            employmentType: JobEmploymentType = JobEmploymentType.INTERN,
            experienceType: JobExperienceType = JobExperienceType.NEWCOMER,
            jobField: JobField? = JobField.IT_DEVELOPMENT,
            jobRole: JobRole? = JobRole.IT_BACKEND,
            companyName: String = "오공고",
            title: String = "Backend 인턴",
        ): Long = publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 10, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 20, 23, 59),
                employmentType = employmentType,
                experienceType = experienceType,
                jobField = jobField,
                jobRole = jobRole,
                companyName = companyName,
                title = title,
            ),
        )
        val matched = appendInRange()
        appendInRange(employmentType = JobEmploymentType.FULL_TIME)
        appendInRange(experienceType = JobExperienceType.EXPERIENCED)
        appendInRange(jobField = JobField.PLANNING_STRATEGY, jobRole = JobRole.DESIGN_UX_UI_PRODUCT)
        appendInRange(jobRole = JobRole.IT_FRONTEND_FULLSTACK)
        appendInRange(title = "데이터 인턴")

        // when
        val result = jobReader.readPublishedCalendar(
            condition = JobSearchCondition(
                employmentTypes = setOf(JobEmploymentType.INTERN),
                experienceTypes = setOf(JobExperienceType.NEWCOMER),
                jobField = JobField.IT_DEVELOPMENT,
                jobRoles = setOf(JobRole.IT_BACKEND),
                keyword = "backend",
            ),
            calendarCondition = JobCalendarSearchCondition.NONE,
            rangeStart = LocalDateTime.of(2026, 8, 1, 0, 0),
            rangeEndExclusive = LocalDateTime.of(2026, 9, 1, 0, 0),
        )

        // then
        assertEquals(listOf(matched), result.map { it.id })
    }

    @Test
    fun `마감일 기준 달력은 모집 종료 일시가 조회 범위 안에 있는 공고만 반환한다`() {
        // given
        val endsInside = publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 7, 20, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 31, 23, 59),
            ),
        )
        publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 10, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 9, 1, 0, 0),
            ),
        )

        // when
        val result = jobReader.readPublishedCalendar(
            condition = JobSearchCondition.NONE,
            calendarCondition = JobCalendarSearchCondition(deadlineOnly = true),
            rangeStart = LocalDateTime.of(2026, 8, 1, 0, 0),
            rangeEndExclusive = LocalDateTime.of(2026, 9, 1, 0, 0),
        )

        // then
        assertEquals(listOf(endsInside), result.map { it.id })
    }

    @Test
    fun `마감 공고를 제외한 달력은 저장된 모집 상태가 모집 중인 공고만 반환한다`() {
        // given
        val now = LocalDateTime.of(2026, 8, 15, 12, 0)
        val recruiting = publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
                recruitmentEndAt = now,
            ),
            now,
        )
        publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
                recruitmentEndAt = now.minusSeconds(1),
            ),
            now,
        )
        val closedEarly = jobAppender.append(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 31, 23, 59),
            ),
        )
        jobManager.publish(closedEarly)
        jobManager.close(closedEarly, now.minusDays(1))

        // when
        val result = jobReader.readPublishedCalendar(
            condition = JobSearchCondition.NONE,
            calendarCondition = JobCalendarSearchCondition(excludeClosed = true),
            rangeStart = LocalDateTime.of(2026, 8, 1, 0, 0),
            rangeEndExclusive = LocalDateTime.of(2026, 9, 1, 0, 0),
        )

        // then
        assertEquals(listOf(recruiting), result.map { it.id })
    }

    @Test
    fun `스크랩 공고만 보는 달력은 그 사용자의 활성 북마크 공고만 반환한다`() {
        // given
        fun appendInRange(): Long = publishCommand(
            createCommand(
                recruitmentStartAt = LocalDateTime.of(2026, 8, 10, 0, 0),
                recruitmentEndAt = LocalDateTime.of(2026, 8, 20, 23, 59),
            ),
        )
        val bookmarked = appendInRange()
        val unbookmarked = appendInRange()
        val otherUsers = appendInRange()
        appendInRange()
        jobBookmarkManager.append(USER_ID, bookmarked, NOW)
        jobBookmarkManager.append(USER_ID, unbookmarked, NOW)
        jobBookmarkManager.delete(USER_ID, unbookmarked, NOW.plusMinutes(1))
        jobBookmarkManager.append(OTHER_USER_ID, otherUsers, NOW)

        // when
        val result = jobReader.readPublishedCalendar(
            condition = JobSearchCondition.NONE,
            calendarCondition = JobCalendarSearchCondition(bookmarkedUserId = USER_ID),
            rangeStart = LocalDateTime.of(2026, 8, 1, 0, 0),
            rangeEndExclusive = LocalDateTime.of(2026, 9, 1, 0, 0),
        )

        // then
        assertEquals(listOf(bookmarked), result.map { it.id })
    }

    @Test
    fun `삭제된 공고는 Reader에서 조회하지 않는다`() {
        val savedJob = jobAppender.append(createCommand())
        val jobId = checkNotNull(savedJob.id)
        val lockedJob = jobReader.readForUpdate(jobId)

        jobManager.delete(lockedJob, java.time.LocalDateTime.of(2026, 8, 26, 12, 0))

        assertThrows(EntityNotFoundException::class.java) { jobReader.read(jobId) }
        assertThrows(EntityNotFoundException::class.java) { jobReader.readForUpdate(jobId) }
    }

    @Test
    fun `북마크 등록과 해제와 재등록은 행을 보존하고 지표는 다시 세어 맞춘다`() {
        val job = jobAppender.append(createCommand())
        val jobId = checkNotNull(job.id)
        jobManager.publish(job)

        jobReader.readPublished(jobId)
        jobBookmarkManager.append(USER_ID, jobId, NOW)
        jobMetricManager.syncBookmarkCount(jobId, NOW)

        assertEquals(setOf(jobId), jobBookmarkReader.readBookmarkedJobIds(USER_ID, listOf(jobId)))
        assertEquals(1L, jobMetricRepository.findByJobId(jobId)?.bookmarkCount)

        jobBookmarkManager.delete(USER_ID, jobId, NOW.plusMinutes(1))
        jobBookmarkManager.delete(USER_ID, jobId, NOW.plusMinutes(2))
        jobMetricManager.syncBookmarkCount(jobId, NOW)

        assertEquals(emptySet<Long>(), jobBookmarkReader.readBookmarkedJobIds(USER_ID, listOf(jobId)))
        assertEquals(0L, jobMetricRepository.findByJobId(jobId)?.bookmarkCount)
        // 이미 해제된 북마크를 다시 해제해도 최초 해제 일시가 덮어써지지 않는다.
        assertEquals(NOW.plusMinutes(1), jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)?.deletedAt)

        jobBookmarkManager.append(USER_ID, jobId, NOW.plusMinutes(3))
        jobMetricManager.syncBookmarkCount(jobId, NOW)

        val restored = jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)
        assertEquals(1L, jobMetricRepository.findByJobId(jobId)?.bookmarkCount)
        assertEquals(null, restored?.deletedAt)
        // 북마크 목록이 수정 일시로 정렬하므로 복구는 벌크 갱신에서도 수정 일시를 남겨야 한다.
        assertEquals(NOW.plusMinutes(3), restored?.updatedAt)
        assertEquals(1L, jobBookmarkRepository.count())
    }

    @Test
    fun `지원 단계는 선후 관계 없이 어느 단계로든 옮기고 같은 단계로 다시 옮겨도 결과가 같다`() {
        // given
        val jobId = publishCommand(createCommand())
        jobBookmarkManager.append(USER_ID, jobId, NOW)

        // when
        jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.PASSED, NOW.plusMinutes(1))
        jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.PASSED, NOW.plusMinutes(2))

        // then
        val passed = jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)
        assertEquals(JobApplicationStatus.PASSED, passed?.applicationStatus)
        // 이미 옮긴 단계로 다시 옮기면 갱신하지 않으므로 목록 순서가 바뀌지 않는다.
        assertEquals(NOW.plusMinutes(1), passed?.updatedAt)

        jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.APPLIED, NOW.plusMinutes(3))
        assertEquals(JobApplicationStatus.APPLIED, jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)?.applicationStatus)
        jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.SCRAPPED, NOW.plusMinutes(4))
        assertEquals(JobApplicationStatus.SCRAPPED, jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)?.applicationStatus)
    }

    @Test
    fun `북마크가 없거나 해제되었으면 지원 단계를 옮기지 못한다`() {
        // given
        val jobId = publishCommand(createCommand())
        jobBookmarkManager.append(USER_ID, jobId, NOW)
        jobBookmarkManager.delete(USER_ID, jobId, NOW.plusMinutes(1))

        // when
        val deleted = assertThrows(EntityNotFoundException::class.java) {
            jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.PREPARING, NOW.plusMinutes(2))
        }
        val otherUser = assertThrows(EntityNotFoundException::class.java) {
            jobBookmarkManager.changeApplicationStatus(OTHER_USER_ID, jobId, JobApplicationStatus.PREPARING, NOW.plusMinutes(2))
        }

        // then
        assertEquals(JobErrorCode.JOB_BOOKMARK_NOT_FOUND, deleted.errorCode)
        assertEquals(JobErrorCode.JOB_BOOKMARK_NOT_FOUND, otherUser.errorCode)
    }

    @Test
    fun `해제 후 다시 등록한 북마크는 스크랩 단계에서 시작한다`() {
        // given
        val jobId = publishCommand(createCommand())
        jobBookmarkManager.append(USER_ID, jobId, NOW)
        jobBookmarkManager.changeApplicationStatus(USER_ID, jobId, JobApplicationStatus.PREPARING, NOW.plusMinutes(1))
        jobBookmarkManager.delete(USER_ID, jobId, NOW.plusMinutes(2))

        // when
        jobBookmarkManager.append(USER_ID, jobId, NOW.plusMinutes(3))

        // then
        assertEquals(JobApplicationStatus.SCRAPPED, jobBookmarkRepository.findByJobIdAndUserId(jobId, USER_ID)?.applicationStatus)
    }

    @Test
    fun `북마크 목록은 지원 단계로 좁히고 옮긴 북마크를 그 단계의 맨 앞에 둔다`() {
        // given
        val first = publishCommand(createCommand())
        val second = publishCommand(createCommand())
        val scrapped = publishCommand(createCommand())
        jobBookmarkManager.append(USER_ID, first, NOW)
        jobBookmarkManager.append(USER_ID, second, NOW.plusMinutes(1))
        jobBookmarkManager.append(USER_ID, scrapped, NOW.plusMinutes(2))

        // when
        jobBookmarkManager.changeApplicationStatus(USER_ID, second, JobApplicationStatus.PREPARING, NOW.plusMinutes(3))
        jobBookmarkManager.changeApplicationStatus(USER_ID, first, JobApplicationStatus.PREPARING, NOW.plusMinutes(4))

        // then
        val preparing = readBookmarks(JobBookmarkSearchCondition(applicationStatus = JobApplicationStatus.PREPARING))
        assertEquals(listOf(first, second), preparing.jobs.map { it.id })
        assertEquals(2L, preparing.totalElements)
        val scrappedPage = readBookmarks(JobBookmarkSearchCondition(applicationStatus = JobApplicationStatus.SCRAPPED))
        assertEquals(listOf(scrapped), scrappedPage.jobs.map { it.id })
        assertEquals(1L, scrappedPage.totalElements)
        assertEquals(3L, readBookmarks(JobBookmarkSearchCondition.NONE).totalElements)
    }

    @Test
    fun `북마크 목록은 모집 상태로 좁히며 마감 처리했거나 종료 일시가 지난 공고를 마감으로 본다`() {
        // given
        val recruiting = publishCommand(
            createCommand(recruitmentStartAt = NOW.minusDays(10), recruitmentEndAt = NOW.plusDays(1)),
        )
        val always = publishCommand(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN))
        val expired = publishCommand(
            createCommand(recruitmentStartAt = NOW.minusDays(10), recruitmentEndAt = NOW.minusDays(1)),
        )
        val closedJob = jobAppender.append(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN))
        jobManager.publish(closedJob)
        jobManager.close(closedJob, NOW.minusHours(1))
        val closed = checkNotNull(closedJob.id)
        listOf(recruiting, always, expired, closed).forEach { jobBookmarkManager.append(USER_ID, it, NOW) }

        // when
        val recruitingPage = readBookmarks(condition = JobSearchCondition(recruitmentStatus = JobRecruitmentStatus.RECRUITING))
        val closedPage = readBookmarks(condition = JobSearchCondition(recruitmentStatus = JobRecruitmentStatus.CLOSED))

        // then
        assertEquals(setOf(recruiting, always), recruitingPage.jobs.map { it.id }.toSet())
        assertEquals(2L, recruitingPage.totalElements)
        assertEquals(setOf(expired, closed), closedPage.jobs.map { it.id }.toSet())
        assertEquals(2L, closedPage.totalElements)
    }

    @Test
    fun `이미 등록한 북마크를 다시 등록하면 유니크 제약이 막는다`() {
        val job = jobAppender.append(createCommand())
        val jobId = checkNotNull(job.id)
        jobManager.publish(job)
        jobBookmarkManager.append(USER_ID, jobId, NOW)

        val duplicate = assertThrows(ConflictException::class.java) {
            jobBookmarkManager.append(USER_ID, jobId, NOW.plusMinutes(1))
        }

        assertEquals(JobErrorCode.JOB_BOOKMARK_ALREADY_EXISTS, duplicate.errorCode)
    }

    @Test
    fun `조회 수는 지표 행이 없으면 만들고 있으면 증가시킨다`() {
        val job = jobAppender.append(createCommand())
        val jobId = checkNotNull(job.id)

        jobMetricManager.increaseViewCount(jobId, NOW)

        assertEquals(1L, jobMetricReader.read(jobId).viewCount)

        jobMetricManager.increaseViewCount(jobId, NOW.plusMinutes(1))

        assertEquals(2L, jobMetricReader.read(jobId).viewCount)
        assertEquals(1, jobMetricRepository.findAllByJobIdIn(listOf(jobId)).size)
    }

    @Test
    fun `지표를 한 번에 조회하며 지표 행이 없는 공고는 0으로 채운다`() {
        val viewed = jobAppender.append(createCommand())
        val untouched = jobAppender.append(createCommand())
        val viewedId = checkNotNull(viewed.id)
        val untouchedId = checkNotNull(untouched.id)
        jobMetricManager.increaseViewCount(viewedId, NOW)

        val metrics = jobMetricReader.readAll(listOf(viewedId, untouchedId))

        assertEquals(1L, metrics[viewedId]?.viewCount)
        assertEquals(0L, metrics[untouchedId]?.viewCount)
        assertEquals(emptyMap<Long, JobMetricDto>(), jobMetricReader.readAll(emptyList()))
    }

    @Test
    fun `북마크 수 갱신은 여러 번 실행해도 결과가 같다`() {
        val job = jobAppender.append(createCommand())
        val jobId = checkNotNull(job.id)
        jobBookmarkManager.append(USER_ID, jobId, NOW)

        jobMetricManager.syncBookmarkCount(jobId, NOW)
        jobMetricManager.syncBookmarkCount(jobId, NOW)
        jobMetricManager.syncBookmarkCount(jobId, NOW)

        assertEquals(1L, jobMetricReader.read(jobId).bookmarkCount)
        assertEquals(1, jobMetricRepository.findAllByJobIdIn(listOf(jobId)).size)
    }

    @Test
    fun `조회수순은 조회 수 내림차순이며 같으면 최신순으로 정렬한다`() {
        val quiet = jobAppender.append(createCommand())
        val tiedOlder = jobAppender.append(createCommand())
        val tiedNewer = jobAppender.append(createCommand())
        val popular = jobAppender.append(createCommand())
        listOf(quiet, tiedOlder, tiedNewer, popular).forEach(jobManager::publish)
        repeat(3) { jobMetricManager.increaseViewCount(checkNotNull(popular.id), NOW) }
        jobMetricManager.increaseViewCount(checkNotNull(tiedOlder.id), NOW)
        jobMetricManager.increaseViewCount(checkNotNull(tiedNewer.id), NOW)

        val page = readPage(page = 0, size = 10, sortType = JobSortType.VIEW_COUNT)

        assertEquals(
            listOf(popular.id, tiedNewer.id, tiedOlder.id, quiet.id),
            page.jobs.map { it.id },
        )
        assertEquals(4L, page.totalElements)
    }

    @Test
    fun `조회수순도 게시된 미삭제 공고만 페이징한다`() {
        val published = jobAppender.append(createCommand())
        val deleted = jobAppender.append(createCommand())
        val draft = jobAppender.append(createCommand())
        listOf(published, deleted).forEach(jobManager::publish)
        jobManager.delete(deleted, NOW)

        val page = readPage(page = 0, size = 10, sortType = JobSortType.VIEW_COUNT)

        assertEquals(listOf(published.id), page.jobs.map { it.id })
        assertEquals(1L, page.totalElements)
    }

    @Test
    fun `인기 공고는 모집 중인 게시 공고만 조회수순으로 반환한다`() {
        val draft = jobAppender.append(createCommand())
        val deleted = jobAppender.append(createCommand())
        val closed = jobAppender.append(createCommand())
        val expired = jobAppender.append(createCommand(recruitmentEndAt = NOW.minusSeconds(1)), NOW)
        val endsNow = jobAppender.append(createCommand(recruitmentEndAt = NOW), NOW)
        val alwaysOpen = jobAppender.append(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN))
        listOf(deleted, closed, expired, endsNow, alwaysOpen).forEach(jobManager::publish)
        jobManager.delete(deleted, NOW)
        jobManager.close(closed, NOW)
        // 조회 수 갱신이 영속성 컨텍스트를 비우므로 공고 상태를 모두 바꾼 뒤에 올린다.
        // 제외할 공고의 조회 수를 가장 높게 두어, 건너뛰고 다음 공고로 채우는지 확인한다.
        listOf(draft, deleted, closed, expired).forEach { job -> view(job, times = 5) }
        view(endsNow, times = 2)
        view(alwaysOpen, times = 1)

        val jobs = jobReader.readPopularRecruiting(employmentType = null, limit = 4)

        assertEquals(listOf(endsNow.id, alwaysOpen.id), jobs.map { it.id })
    }

    @Test
    fun `인기 공고는 조회 수가 같으면 최신순이며 요청한 개수까지만 반환한다`() {
        val least = jobAppender.append(createCommand())
        val tiedOlder = jobAppender.append(createCommand())
        val tiedNewer = jobAppender.append(createCommand())
        val popular = jobAppender.append(createCommand())
        listOf(least, tiedOlder, tiedNewer, popular).forEach(jobManager::publish)
        view(popular, times = 3)
        view(tiedOlder, times = 2)
        view(tiedNewer, times = 2)
        view(least, times = 1)

        val jobs = jobReader.readPopularRecruiting(employmentType = null, limit = 3)

        assertEquals(listOf(popular.id, tiedNewer.id, tiedOlder.id), jobs.map { it.id })
    }

    @Test
    fun `조회된 적 없는 공고는 인기 공고에 포함되지 않는다`() {
        val viewed = jobAppender.append(createCommand())
        val unviewed = jobAppender.append(createCommand())
        listOf(viewed, unviewed).forEach(jobManager::publish)
        view(viewed, times = 1)

        val jobs = jobReader.readPopularRecruiting(employmentType = null, limit = 4)

        assertEquals(listOf(viewed.id), jobs.map { it.id })
    }

    @Test
    fun `고용 형태를 지정하면 해당 고용 형태의 인기 공고만 반환한다`() {
        // given
        val fullTime = jobAppender.append(createCommand(employmentType = JobEmploymentType.FULL_TIME))
        val intern = jobAppender.append(createCommand(employmentType = JobEmploymentType.INTERN))
        val popularContract = jobAppender.append(createCommand(employmentType = JobEmploymentType.CONTRACT))
        listOf(fullTime, intern, popularContract).forEach(jobManager::publish)
        view(popularContract, times = 5)
        view(fullTime, times = 2)
        view(intern, times = 1)

        // when
        val fullTimeJobs = jobReader.readPopularRecruiting(JobEmploymentType.FULL_TIME, limit = 4)
        val internJobs = jobReader.readPopularRecruiting(JobEmploymentType.INTERN, limit = 4)

        // then
        assertEquals(listOf(fullTime.id), fullTimeJobs.map { it.id })
        assertEquals(listOf(intern.id), internJobs.map { it.id })
    }

    @Test
    fun `인기 공고 개수 범위를 검증한다`() {
        assertThrows(IllegalArgumentException::class.java) { jobReader.readPopularRecruiting(employmentType = null, limit = 0) }
        assertThrows(IllegalArgumentException::class.java) { jobReader.readPopularRecruiting(employmentType = null, limit = 101) }
    }

    @Test
    fun `직무와 산업이 맞는 모집 중 공고를 조회수순으로 읽는다`() {
        val matchedQuiet = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티"))
        val matchedPopular = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티"))
        val otherIndustry = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "금융"))
        val otherRole = jobAppender.append(createCommand(jobRole = JobRole.IT_BACKEND, industry = "뷰티"))
        val closed = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티"))
        val expired = jobAppender.append(
            createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티", recruitmentEndAt = NOW.minusSeconds(1)),
        )
        // 게시하지 않은 초안
        jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티"))
        listOf(matchedQuiet, matchedPopular, otherIndustry, otherRole, closed, expired).forEach(jobManager::publish)
        jobManager.close(closed, NOW)
        view(matchedPopular, times = 2)

        val jobs = jobReader.readRecruitingMatched(
            jobRoles = listOf(JobRole.MARKETING_STRATEGY),
            industries = listOf("뷰티", "패션"),
            excludedJobIds = emptyList(),
            limit = 4,
        )

        // 조회된 적 없는 공고도 조회 수 0으로 포함한다.
        assertEquals(listOf(matchedPopular.id, matchedQuiet.id), jobs.map { it.id })
    }

    @Test
    fun `직무만 지정하면 산업과 무관하게 읽고 제외한 공고와 개수를 지킨다`() {
        val excluded = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "뷰티"))
        val older = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "금융"))
        val newer = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY))
        val newest = jobAppender.append(createCommand(jobRole = JobRole.MARKETING_STRATEGY, industry = "IT"))
        listOf(excluded, older, newer, newest).forEach(jobManager::publish)

        val jobs = jobReader.readRecruitingMatched(
            jobRoles = listOf(JobRole.MARKETING_STRATEGY),
            industries = emptyList(),
            excludedJobIds = listOf(checkNotNull(excluded.id)),
            limit = 2,
        )

        assertEquals(listOf(newest.id, newer.id), jobs.map { it.id })
    }

    @Test
    fun `직무와 산업이 모두 비면 조회하지 않는다`() {
        assertThrows(IllegalArgumentException::class.java) {
            jobReader.readRecruitingMatched(
                jobRoles = emptyList(),
                industries = emptyList(),
                excludedJobIds = emptyList(),
                limit = 4,
            )
        }
    }

    @Test
    fun `태그는 이름을 정리해 중복을 없애고 없는 태그만 새로 만든다`() {
        val jobId = checkNotNull(jobAppender.append(createCommand()).id)

        jobTagAppender.append(jobId, listOf(" 백엔드 ", "백엔드", "스프링  부트", ""))

        assertEquals(setOf("백엔드", "스프링 부트"), tagRepository.findAll().mapTo(mutableSetOf()) { it.name })
        assertEquals(2, jobTagRepository.findAllByJobId(jobId).size)
    }

    @Test
    fun `같은 태그를 다시 연결해도 태그와 연결이 늘지 않는다`() {
        val jobId = checkNotNull(jobAppender.append(createCommand()).id)
        jobTagAppender.append(jobId, listOf("백엔드"))

        jobTagAppender.append(jobId, listOf("백엔드"))

        assertEquals(1, tagRepository.count().toInt())
        assertEquals(1, jobTagRepository.findAllByJobId(jobId).size)
    }

    @Test
    fun `원본 URL 중복 확인은 삭제된 공고를 제외한다`() {
        val job = jobAppender.append(createCommand())
        val sourceUrl = checkNotNull(job.sourceUrl)

        assertEquals(true, jobReader.existsBySourceUrl(sourceUrl))

        jobManager.delete(job, NOW)

        assertEquals(false, jobReader.existsBySourceUrl(sourceUrl))
    }

    @Test
    fun `북마크 목록은 게시된 미삭제 공고만 반환한다`() {
        val published = jobAppender.append(createCommand())
        val draft = jobAppender.append(createCommand())
        jobManager.publish(published)
        jobBookmarkManager.append(USER_ID, checkNotNull(published.id), NOW)
        jobBookmarkManager.append(USER_ID, checkNotNull(draft.id), NOW)

        val result = jobBookmarkReader.readBookmarkedPublishedPage(USER_ID, JobSearchCondition.NONE, page = 0, size = 10)

        assertEquals(listOf(published.id), result.jobs.map { it.id })
        assertEquals(1L, result.totalElements)
    }

    @Test
    fun `선택 필터는 지정한 값만 남기고 지정하지 않으면 적용되지 않는다`() {
        val fullTimeExperienced = publish(JobEmploymentType.FULL_TIME, JobExperienceType.EXPERIENCED)
        val fullTimeNewcomer = publish(JobEmploymentType.FULL_TIME, JobExperienceType.NEWCOMER)
        val internExperienced = publish(JobEmploymentType.INTERN, JobExperienceType.EXPERIENCED)

        assertEquals(
            setOf(internExperienced, fullTimeNewcomer, fullTimeExperienced),
            readIds(JobSearchCondition.NONE),
        )
        assertEquals(
            setOf(fullTimeNewcomer, fullTimeExperienced),
            readIds(JobSearchCondition(employmentTypes = setOf(JobEmploymentType.FULL_TIME))),
        )
        assertEquals(
            setOf(internExperienced, fullTimeExperienced),
            readIds(JobSearchCondition(experienceTypes = setOf(JobExperienceType.EXPERIENCED))),
        )
        assertEquals(
            setOf(internExperienced, fullTimeNewcomer, fullTimeExperienced),
            readIds(JobSearchCondition(employmentTypes = setOf(JobEmploymentType.FULL_TIME, JobEmploymentType.INTERN))),
        )
        assertEquals(
            setOf(fullTimeNewcomer),
            readIds(
                JobSearchCondition(
                    employmentTypes = setOf(JobEmploymentType.FULL_TIME, JobEmploymentType.CONTRACT),
                    experienceTypes = setOf(JobExperienceType.NEWCOMER, JobExperienceType.IRRELEVANT),
                ),
            ),
        )
    }

    @Test
    fun `공개 목록은 저장된 모집 상태로 좁힌다`() {
        val recruiting = publishCommand(createCommand(recruitmentEndAt = NOW.plusDays(1)))
        val alwaysOpen = publishCommand(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN))
        val expired = publishCommand(createCommand(recruitmentEndAt = NOW.minusDays(1)))
        val closedJob = jobAppender.append(createCommand(recruitmentType = JobRecruitmentType.ALWAYS_OPEN), NOW)
        jobManager.publish(closedJob)
        jobManager.close(closedJob, NOW)

        assertEquals(
            setOf(recruiting, alwaysOpen),
            readIds(JobSearchCondition(recruitmentStatus = JobRecruitmentStatus.RECRUITING)),
        )
        assertEquals(
            setOf(expired, closedJob.id),
            readIds(JobSearchCondition(recruitmentStatus = JobRecruitmentStatus.CLOSED)),
        )
        assertEquals(4, readIds(JobSearchCondition.NONE).size)
    }

    @Test
    fun `북마크 목록은 공개 목록과 같은 필터와 검색어로 좁히고 최근 북마크 순을 유지한다`() {
        // given
        val firstBookmarked = publishCommand(createCommand(employmentType = JobEmploymentType.INTERN, jobRole = JobRole.IT_BACKEND))
        val lastBookmarked = publishCommand(createCommand(employmentType = JobEmploymentType.INTERN, jobRole = JobRole.IT_BACKEND))
        val otherRole = publishCommand(createCommand(employmentType = JobEmploymentType.INTERN, jobRole = JobRole.IT_FRONTEND_FULLSTACK))
        val otherType = publishCommand(createCommand(employmentType = JobEmploymentType.FULL_TIME, jobRole = JobRole.IT_BACKEND))
        // 북마크하지 않은 공고는 조건에 맞아도 나오지 않는다.
        publishCommand(createCommand(employmentType = JobEmploymentType.INTERN, jobRole = JobRole.IT_BACKEND))
        listOf(firstBookmarked, otherRole, otherType, lastBookmarked)
            .forEach { jobBookmarkManager.append(USER_ID, it, NOW) }

        // when
        val page = jobBookmarkReader.readBookmarkedPublishedPage(
            userId = USER_ID,
            condition = JobSearchCondition(
                employmentTypes = setOf(JobEmploymentType.INTERN),
                jobRoles = setOf(JobRole.IT_BACKEND),
                keyword = "백엔드",
            ),
            page = 0,
            size = 10,
        )

        // then
        assertEquals(listOf(lastBookmarked, firstBookmarked), page.jobs.map { it.id })
        assertEquals(2L, page.totalElements)
    }

    @Test
    fun `직군 필터는 그 직군의 직무 공고도 남기고 직무 필터는 고른 직무 중 하나에 맞는 공고만 남긴다`() {
        // given
        val backend = publishCommand(createCommand(jobField = JobField.IT_DEVELOPMENT, jobRole = JobRole.IT_BACKEND))
        val frontend = publishCommand(createCommand(jobField = JobField.IT_DEVELOPMENT, jobRole = JobRole.IT_FRONTEND_FULLSTACK))
        val marketing =
            publishCommand(createCommand(jobField = JobField.MARKETING_ADVERTISING, jobRole = JobRole.MARKETING_PERFORMANCE))

        // when & then
        assertEquals(setOf(frontend, backend), readIds(JobSearchCondition(jobField = JobField.IT_DEVELOPMENT)))
        assertEquals(setOf(backend), readIds(JobSearchCondition(jobRoles = setOf(JobRole.IT_BACKEND))))
        assertEquals(
            setOf(marketing, backend),
            readIds(JobSearchCondition(jobRoles = setOf(JobRole.IT_BACKEND, JobRole.MARKETING_PERFORMANCE))),
        )
    }

    @Test
    fun `시·도 필터는 그 시·도의 시·군·구 공고도 남기고 시·군·구 필터는 그 시·군·구만 남긴다`() {
        // given
        val gangnam = publishCommand(createCommand(region = Region.SEOUL, subRegion = SubRegion.SEOUL_GANGNAM_GU))
        val seoulOnly = publishCommand(createCommand(region = Region.SEOUL))
        publishCommand(createCommand(region = Region.BUSAN, subRegion = SubRegion.BUSAN_HAEUNDAE_GU))

        // when & then
        assertEquals(setOf(seoulOnly, gangnam), readIds(JobSearchCondition(region = Region.SEOUL)))
        assertEquals(setOf(gangnam), readIds(JobSearchCondition(subRegion = SubRegion.SEOUL_GANGNAM_GU)))
    }

    @Test
    fun `두 필터를 함께 지정하면 모두 만족하는 공고만 남는다`() {
        val target = publish(JobEmploymentType.FULL_TIME, JobExperienceType.EXPERIENCED)
        publish(JobEmploymentType.FULL_TIME, JobExperienceType.NEWCOMER)
        publish(JobEmploymentType.INTERN, JobExperienceType.EXPERIENCED)

        val page = readPage(
            page = 0,
            size = 10,
            condition = JobSearchCondition(
                employmentTypes = setOf(JobEmploymentType.FULL_TIME),
                experienceTypes = setOf(JobExperienceType.EXPERIENCED),
            ),
        )

        assertEquals(listOf(target), page.jobs.map { it.id })
        assertEquals(1L, page.totalElements)
    }

    @Test
    fun `필터는 정렬과 함께 적용되며 전체 건수도 필터를 반영한다`() {
        val quiet = publish(JobEmploymentType.FULL_TIME, JobExperienceType.EXPERIENCED)
        val popular = publish(JobEmploymentType.FULL_TIME, JobExperienceType.EXPERIENCED)
        publish(JobEmploymentType.INTERN, JobExperienceType.EXPERIENCED)
        jobMetricManager.increaseViewCount(popular, NOW)

        val page = readPage(
            page = 0,
            size = 10,
            sortType = JobSortType.VIEW_COUNT,
            condition = JobSearchCondition(employmentTypes = setOf(JobEmploymentType.FULL_TIME)),
        )

        assertEquals(listOf(popular, quiet), page.jobs.map { it.id })
        assertEquals(2L, page.totalElements)
    }

    @Test
    fun `검색어는 회사명과 제목을 모두 대상으로 하고 대소문자를 가리지 않는다`() {
        val byTitle = publishNamed(companyName = "오공고", title = "iOS 개발자")
        val byCompany = publishNamed(companyName = "IOS컴퍼니", title = "백엔드 개발자")
        publishNamed(companyName = "다른회사", title = "데이터 엔지니어")

        assertEquals(
            setOf(byCompany, byTitle),
            readIds(JobSearchCondition(keyword = "ios")),
        )
    }

    @Test
    fun `검색어는 공고 분석의 자격 요건과 우대 사항도 대상으로 한다`() {
        val byRequired = publishNamed(companyName = "오공고", title = "마케터")
        val byPreferred = publishNamed(companyName = "오공고", title = "콘텐츠 기획자")
        val byTask = publishNamed(companyName = "오공고", title = "운영 매니저")
        publishNamed(companyName = "오공고", title = "분석 없는 공고")
        analyze(byRequired, required = listOf("중국어 회화 가능자"))
        analyze(byPreferred, preferred = listOf("샤오홍슈 운영 경험"))
        // 주요 업무에만 있는 단어는 자격 요건·우대 사항이 아니므로 찾지 않는다.
        analyze(byTask, taskText = "중국어 콘텐츠 번역", required = listOf("영어 가능자"))

        assertEquals(setOf(byRequired), readIds(JobSearchCondition(keyword = "중국어")))
        assertEquals(setOf(byPreferred), readIds(JobSearchCondition(keyword = "샤오홍슈")))
    }

    @Test
    fun `검색어는 공고 분석에서도 대소문자를 가리지 않는다`() {
        val target = publishNamed(companyName = "오공고", title = "마케터")
        analyze(target, preferred = listOf("Instagram 운영 경험"))

        assertEquals(setOf(target), readIds(JobSearchCondition(keyword = "instagram")))
    }

    @Test
    fun `검색어가 비어 있으면 검색 조건을 적용하지 않는다`() {
        val first = publishNamed(companyName = "오공고", title = "백엔드 개발자")
        val second = publishNamed(companyName = "다른회사", title = "데이터 엔지니어")

        assertEquals(setOf(second, first), readIds(JobSearchCondition(keyword = "   ")))
        assertEquals(setOf(second, first), readIds(JobSearchCondition(keyword = null)))
    }

    @Test
    fun `검색어의 와일드카드는 문자 그대로 취급해 전체 조회를 유발하지 않는다`() {
        publishNamed(companyName = "오공고", title = "백엔드 개발자")
        val literal = publishNamed(companyName = "오공고", title = "연봉 100% 인상 백엔드")

        assertEquals(emptySet<Long>(), readIds(JobSearchCondition(keyword = "_")))
        assertEquals(setOf(literal), readIds(JobSearchCondition(keyword = "100%")))
    }

    @Test
    fun `검색어는 필터 정렬과 함께 적용된다`() {
        val target = publishNamed(
            companyName = "오공고",
            title = "백엔드 개발자",
            employmentType = JobEmploymentType.INTERN,
        )
        publishNamed(companyName = "오공고", title = "백엔드 개발자", employmentType = JobEmploymentType.FULL_TIME)
        publishNamed(companyName = "오공고", title = "데이터 엔지니어", employmentType = JobEmploymentType.INTERN)

        val page = readPage(
            page = 0,
            size = 10,
            sortType = JobSortType.VIEW_COUNT,
            condition = JobSearchCondition(employmentTypes = setOf(JobEmploymentType.INTERN), keyword = "백엔드"),
        )

        assertEquals(listOf(target), page.jobs.map { it.id })
        assertEquals(1L, page.totalElements)
    }

    private fun analyze(
        jobId: Long,
        taskText: String = "업무",
        required: List<String> = emptyList(),
        preferred: List<String> = emptyList(),
    ) {
        val job = jobRepository.findById(jobId).orElseThrow()
        val fact = mapOf("value" to null, "note" to null)
        val content = ObjectMapper().writeValueAsString(
            mapOf(
                "tasks" to listOf(mapOf("tag" to "업무", "text" to taskText)),
                "required" to required,
                "preferred" to preferred,
                "employment" to mapOf("type" to fact, "conversion" to fact, "salary" to fact, "affiliation" to fact),
                "submission" to mapOf("documents" to fact, "essay" to fact, "process" to fact, "deadline" to fact),
                "competencies" to emptyList<Any>(),
            ),
        )
        jobAnalysisRepository.save(
            JobAnalysis(
                jobId = jobId,
                contentHash = job.contentHash(),
                content = content,
                guideVersion = 1,
                model = "test",
                jobUpdatedAt = NOW,
            ),
        )
    }

    private fun publishNamed(
        companyName: String,
        title: String,
        employmentType: JobEmploymentType = JobEmploymentType.FULL_TIME,
    ): Long {
        val job = jobAppender.append(
            createCommand(employmentType = employmentType, companyName = companyName, title = title),
        )
        jobManager.publish(job)
        return checkNotNull(job.id)
    }

    @Test
    fun `기업회원은 자기 공고만 조회하고 남의 공고는 찾지 못한다`() {
        val mine = jobAppender.append(createCommand(ownerUserId = USER_ID))
        val others = jobAppender.append(createCommand(ownerUserId = OTHER_USER_ID))
        val collected = jobAppender.append(createCommand())
        val mineId = checkNotNull(mine.id)

        val page = jobReader.readOwnedPage(USER_ID, page = 0, size = 10)

        assertEquals(listOf(mineId), page.jobs.map { it.id })
        assertEquals(1L, page.totalElements)
        assertEquals(mineId, jobReader.readOwned(USER_ID, mineId).id)
        assertThrows(EntityNotFoundException::class.java) {
            jobReader.readOwned(USER_ID, checkNotNull(others.id))
        }
        // 수집한 공고는 소유자가 없으므로 어떤 기업회원에게도 보이지 않는다.
        assertThrows(EntityNotFoundException::class.java) {
            jobReader.readOwned(USER_ID, checkNotNull(collected.id))
        }
    }

    @Test
    fun `삭제 조회만 이미 삭제된 내 공고를 찾아 삭제를 멱등하게 만든다`() {
        val job = jobAppender.append(createCommand(ownerUserId = USER_ID))
        val jobId = checkNotNull(job.id)
        jobManager.delete(jobReader.readOwnedForDelete(USER_ID, jobId), NOW)

        assertThrows(EntityNotFoundException::class.java) { jobReader.readOwned(USER_ID, jobId) }
        assertThrows(EntityNotFoundException::class.java) { jobReader.readOwnedForUpdate(USER_ID, jobId) }

        jobManager.delete(jobReader.readOwnedForDelete(USER_ID, jobId), NOW.plusDays(1))

        assertEquals(NOW, jobReader.readIncludingDeleted(jobId).deletedAt)
    }

    @Test
    fun `크롤러는 수집 공고만 식별자와 원문 URL로 찾고 기업회원 공고는 찾지 못한다`() {
        val collected = jobAppender.append(
            createCommand(sourceUrl = CRAWLED_URL, publicationStatus = JobPublicationStatus.PUBLISHED),
        )
        val company = jobAppender.append(createCommand(sourceUrl = COMPANY_URL, ownerUserId = USER_ID))
        val collectedId = checkNotNull(collected.id)
        val companyId = checkNotNull(company.id)

        assertNull(collected.reviewStatus)
        assertEquals(JobPublicationStatus.PUBLISHED, collected.publicationStatus)
        assertEquals(collectedId, jobReader.readCrawledForUpdate(collectedId).id)
        assertEquals(collectedId, jobReader.readCrawledBySourceUrl(CRAWLED_URL).id)
        assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledForUpdate(companyId) }
        assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledForDelete(companyId) }
        assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledBySourceUrl(COMPANY_URL) }

        jobManager.delete(jobReader.readCrawledForDelete(collectedId), NOW)
        jobManager.delete(jobReader.readCrawledForDelete(collectedId), NOW.plusDays(1))

        assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledForUpdate(collectedId) }
        assertThrows(EntityNotFoundException::class.java) { jobReader.readCrawledBySourceUrl(CRAWLED_URL) }
        assertEquals(NOW, jobReader.readIncludingDeleted(collectedId).deletedAt)
    }

    @Test
    fun `지원 접수 이메일과 문의 이메일을 따로 저장한다`() {
        val job = jobAppender.append(createCommand())
        val withEmails = sameUpdateCommand().copy(applyEmail = "recruit@example.com", inquiryEmail = "hr@example.com")

        jobManager.update(job, withEmails, NOW)
        val saved = jobReader.read(checkNotNull(job.id))
        assertEquals("recruit@example.com", saved.applyEmail)
        assertEquals("hr@example.com", saved.inquiryEmail)
    }

    private fun view(job: Job, times: Int) {
        repeat(times) { jobMetricManager.increaseViewCount(checkNotNull(job.id), NOW) }
    }

    private fun publish(employmentType: JobEmploymentType, experienceType: JobExperienceType): Long {
        val job = jobAppender.append(
            createCommand(employmentType = employmentType, experienceType = experienceType),
        )
        jobManager.publish(job)
        return checkNotNull(job.id)
    }

    private fun readBookmarks(
        bookmarkCondition: JobBookmarkSearchCondition = JobBookmarkSearchCondition.NONE,
        condition: JobSearchCondition = JobSearchCondition.NONE,
    ): JobPageDto = jobBookmarkReader.readBookmarkedPublishedPage(
        userId = USER_ID,
        condition = condition,
        page = 0,
        size = 10,
        bookmarkCondition = bookmarkCondition,
    )

    /** 모집 상태는 등록 시각으로 정해지므로 기준 시각을 넘겨 등록한다. */
    private fun publishCommand(command: JobAppendDto, now: LocalDateTime = NOW): Long {
        val job = jobAppender.append(command, now)
        jobManager.publish(job)
        return checkNotNull(job.id)
    }

    /** 같은 날 등록한 공고는 최신순에서 무작위로 섞이므로 필터 결과는 순서 없이 비교한다. */
    private fun readIds(condition: JobSearchCondition): Set<Long?> =
        readPage(page = 0, size = 10, condition = condition).jobs.map { it.id }.toSet()

    private fun readPage(
        page: Int,
        size: Int,
        sortType: JobSortType = JobSortType.LATEST,
        condition: JobSearchCondition = JobSearchCondition.NONE,
        now: LocalDateTime = NOW,
        companyFirst: Boolean = true,
    ): JobPageDto = jobReader.readPublishedPage(condition, sortType, page, size, companyFirst, now)

    private fun createCommand(
        recruitmentType: JobRecruitmentType = JobRecruitmentType.PERIOD,
        recruitmentStartAt: LocalDateTime? = null,
        recruitmentEndAt: LocalDateTime? = null,
        sourceUrl: String? = "https://example.com/jobs/1",
        employmentType: JobEmploymentType = JobEmploymentType.FULL_TIME,
        experienceType: JobExperienceType = JobExperienceType.EXPERIENCED,
        companyName: String = "오공고",
        title: String = "백엔드 개발자",
        ownerUserId: Long? = null,
        jobField: JobField? = null,
        jobRole: JobRole? = null,
        industry: String? = null,
        region: Region? = Region.SEOUL,
        subRegion: SubRegion? = null,
        publicationStatus: JobPublicationStatus = JobPublicationStatus.DRAFT,
    ): JobAppendDto = JobAppendDto(
        ownerUserId = ownerUserId,
        companyName = companyName,
        title = title,
        sourceUrl = sourceUrl,
        employmentType = employmentType,
        experienceType = experienceType,
        experienceMinYears = 1,
        educationLevel = JobEducationLevel.ANY,
        region = region,
        subRegion = subRegion,
        recruitmentType = recruitmentType,
        recruitmentStartAt = recruitmentStartAt,
        recruitmentEndAt = recruitmentEndAt,
        // 직군을 주지 않으면 직무가 속한 직군을 쓴다. 도메인이 두 값의 짝을 검증한다.
        jobField = jobField ?: jobRole?.jobField,
        jobRole = jobRole,
        industry = industry,
        responsibilities = "주요 업무",
        publicationStatus = publicationStatus,
    )

    /** `createCommand()` 기본값과 같은 값이다. */
    private fun sameUpdateCommand(): JobUpdateDto = JobUpdateDto(
        companyName = "오공고",
        title = "백엔드 개발자",
        sourceUrl = "https://example.com/jobs/1",
        employmentType = JobEmploymentType.FULL_TIME,
        experienceType = JobExperienceType.EXPERIENCED,
        experienceMinYears = 1,
        educationLevel = JobEducationLevel.ANY,
        region = Region.SEOUL,
        subRegion = null,
        recruitmentType = JobRecruitmentType.PERIOD,
        responsibilities = "주요 업무",
    )

    companion object {
        private const val USER_ID = 17L
        private const val OTHER_USER_ID = 18L
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 8, 28, 10, 0)
        private const val CRAWLED_URL = "https://example.com/jobs/crawled"
        private const val COMPANY_URL = "https://example.com/jobs/company"
    }
}
