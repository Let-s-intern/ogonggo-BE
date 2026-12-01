package com.ogonggo.userapi.companyposting.business

import com.ogonggo.core.bootcamp.domain.Bootcamp
import com.ogonggo.core.bootcamp.implement.BootcampReader
import com.ogonggo.core.contentdailystat.implement.CompanyPostMetricReader
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostDailyMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.CompanyPostMetricSheetDto
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.error.BusinessException
import com.ogonggo.core.error.ForbiddenException
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.implement.JobReader
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.domain.UserStatus
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserReader
import com.ogonggo.core.user.implement.dto.UserAccountDto
import com.ogonggo.userapi.error.UserApiErrorCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CompanyPostPerformanceServiceTest {

    private val userReader = Mockito.mock(UserReader::class.java)
    private val jobReader = Mockito.mock(JobReader::class.java)
    private val bootcampReader = Mockito.mock(BootcampReader::class.java)
    private val companyPostMetricReader = Mockito.mock(CompanyPostMetricReader::class.java)
    private val clock = Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val service = CompanyPostPerformanceService(userReader, jobReader, bootcampReader, companyPostMetricReader, clock)

    @Test
    fun `본인 공고만 읽고 남의 공고와 삭제된 공고와 없는 번호는 결과에서 뺀다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val found = listOf(job(1L, USER_ID), job(2L, OTHER_USER_ID), job(3L, USER_ID, deleted = true))
        Mockito.`when`(jobReader.readAllIncludingDeleted(listOf(1L, 2L, 3L, 4L))).thenReturn(found)
        val posts = listOf(CompanyPostMetricReader.Post(ContentEventTargetType.JOB, 1L))
        val first = metric(ContentEventTargetType.JOB, 1L, impressions = 12, views = 5, ctaClicks = 2)
        givenSheet(posts, first)

        // when
        val result = service.getPerformance(USER_ID, listOf(1L, 2L, 3L, 4L), emptyList(), FROM, TO)

        // then
        assertEquals(listOf(1L), result.jobs.map { it.id })
        assertEquals(12L, result.jobs.single().impressions)
        assertEquals(emptyList<CompanyPostPerformanceItem>(), result.bootcamps)
    }

    @Test
    fun `채용공고와 부트캠프를 함께 읽고 같은 번호도 종류로 가른다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val ownedJob = job(7L, USER_ID)
        val ownedBootcamp = bootcamp(7L, USER_ID)
        Mockito.`when`(jobReader.readAllIncludingDeleted(listOf(7L))).thenReturn(listOf(ownedJob))
        Mockito.`when`(bootcampReader.readAllIncludingDeleted(listOf(7L))).thenReturn(listOf(ownedBootcamp))
        val posts = listOf(
            CompanyPostMetricReader.Post(ContentEventTargetType.JOB, 7L),
            CompanyPostMetricReader.Post(ContentEventTargetType.BOOTCAMP, 7L),
        )
        val jobMetric = metric(ContentEventTargetType.JOB, 7L, impressions = 10, views = 4, ctaClicks = 1)
        val bootcampMetric = metric(ContentEventTargetType.BOOTCAMP, 7L, impressions = null, views = 9, ctaClicks = 3)
        givenSheet(posts, jobMetric, bootcampMetric)

        // when
        val result = service.getPerformance(USER_ID, listOf(7L), listOf(7L), FROM, TO)

        // then
        assertEquals(CompanyPostPerformanceItem(7L, 10L, 4L, 1L, emptyList()), result.jobs.single())
        assertEquals(CompanyPostPerformanceItem(7L, null, 9L, 3L, emptyList()), result.bootcamps.single())
        assertEquals(COLLECTED_SINCE, result.impressionCollectedSince)
        assertEquals(FROM to TO, result.from to result.to)
    }

    @Test
    fun `부트캠프도 남의 것은 빼고 같은 번호를 두 번 보내도 한 번만 읽는다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val others = bootcamp(5L, OTHER_USER_ID)
        val mine = bootcamp(6L, USER_ID)
        Mockito.`when`(bootcampReader.readAllIncludingDeleted(listOf(5L, 6L))).thenReturn(listOf(others, mine))
        val sheetPosts = listOf(CompanyPostMetricReader.Post(ContentEventTargetType.BOOTCAMP, 6L))
        val sheetMetric = metric(ContentEventTargetType.BOOTCAMP, 6L, 1, 1, 1)
        givenSheet(sheetPosts, sheetMetric)

        // when
        val result = service.getPerformance(USER_ID, emptyList(), listOf(5L, 6L, 6L), FROM, TO)

        // then
        assertEquals(listOf(6L), result.bootcamps.map { it.id })
    }

    @Test
    fun `기간을 생략하면 코어 조회에 생략으로 넘기고 오늘은 서비스의 시계로 정한다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val owned = job(1L, USER_ID)
        Mockito.`when`(jobReader.readAllIncludingDeleted(listOf(1L))).thenReturn(listOf(owned))
        val posts = listOf(CompanyPostMetricReader.Post(ContentEventTargetType.JOB, 1L))
        val sheet = CompanyPostMetricSheetDto(COLLECTED_SINCE, TODAY, COLLECTED_SINCE, listOf(metric(ContentEventTargetType.JOB, 1L, 3, 2, 1)))
        Mockito.`when`(companyPostMetricReader.read(posts, null, null, TODAY)).thenReturn(sheet)

        // when
        val result = service.getPerformance(USER_ID, listOf(1L), emptyList(), null, null)

        // then
        assertEquals(COLLECTED_SINCE to TODAY, result.from to result.to)
        assertNull(result.bootcamps.firstOrNull())
    }

    @Test
    fun `읽을 공고가 하나도 없으면 성과를 읽지 않고 빈 결과를 준다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val sheet = CompanyPostMetricSheetDto(FROM, TO, COLLECTED_SINCE, emptyList())
        Mockito.`when`(companyPostMetricReader.read(emptyList(), FROM, TO, TODAY)).thenReturn(sheet)

        // when
        val result = service.getPerformance(USER_ID, emptyList(), emptyList(), FROM, TO)

        // then
        assertEquals(emptyList<CompanyPostPerformanceItem>(), result.jobs + result.bootcamps)
        assertEquals(COLLECTED_SINCE, result.impressionCollectedSince)
    }

    @Test
    fun `공고마다 일별 값을 그대로 주고 조회와 지원하기 클릭 합계는 일별 값의 합과 같다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val owned = job(1L, USER_ID)
        Mockito.`when`(jobReader.readAllIncludingDeleted(listOf(1L))).thenReturn(listOf(owned))
        val daily = listOf(
            CompanyPostDailyMetricDto(LocalDate.of(2026, 12, 1), null, 2, 1),
            CompanyPostDailyMetricDto(LocalDate.of(2026, 12, 2), 10, 3, 0),
            CompanyPostDailyMetricDto(LocalDate.of(2026, 12, 3), 0, 0, 0),
        )
        val posts = listOf(CompanyPostMetricReader.Post(ContentEventTargetType.JOB, 1L))
        givenSheet(posts, CompanyPostMetricDto(ContentEventTargetType.JOB, 1L, null, views = 5, ctaClicks = 1, daily = daily))

        // when
        val item = service.getPerformance(USER_ID, listOf(1L), emptyList(), FROM, TO).jobs.single()

        // then
        assertEquals(
            listOf(
                CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 1), null, 2, 1),
                CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 2), 10, 3, 0),
                CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 3), 0, 0, 0),
            ),
            item.daily,
        )
        assertEquals(item.views, item.daily.sumOf { it.views })
        assertEquals(item.ctaClicks, item.daily.sumOf { it.ctaClicks })
    }

    @Test
    fun `읽는 기간이 31일을 넘으면 400이고 31일까지는 읽는다`() {
        // given
        givenAccount(UserRole.COMPANY)
        val sheet = CompanyPostMetricSheetDto(TODAY.minusDays(30), TODAY, COLLECTED_SINCE, emptyList())
        Mockito.`when`(companyPostMetricReader.read(emptyList(), TODAY.minusDays(30), null, TODAY)).thenReturn(sheet)

        // when
        val tooLong = assertThrows(BusinessException::class.java) {
            service.getPerformance(USER_ID, emptyList(), emptyList(), TODAY.minusDays(31), null)
        }
        val tooLongWithTo = assertThrows(BusinessException::class.java) {
            service.getPerformance(USER_ID, emptyList(), emptyList(), TODAY.minusDays(40), TODAY.minusDays(8))
        }
        val allowed = service.getPerformance(USER_ID, emptyList(), emptyList(), TODAY.minusDays(30), null)

        // then
        assertEquals(UserApiErrorCode.BAD_REQUEST, tooLong.errorCode)
        assertEquals(UserApiErrorCode.BAD_REQUEST, tooLongWithTo.errorCode)
        assertEquals(TODAY.minusDays(30), allowed.from)
    }

    @Test
    fun `기업회원이 아니면 403이고 아무것도 읽지 않는다`() {
        // given
        givenAccount(UserRole.USER)

        // when
        val exception = assertThrows(ForbiddenException::class.java) {
            service.getPerformance(USER_ID, listOf(1L), emptyList(), FROM, TO)
        }

        // then
        assertEquals(UserErrorCode.COMPANY_ROLE_REQUIRED, exception.errorCode)
        Mockito.verifyNoInteractions(jobReader, bootcampReader, companyPostMetricReader)
    }

    @Test
    fun `정지된 기업회원은 403이다`() {
        // given
        givenAccount(UserRole.COMPANY, UserStatus.SUSPENDED)

        // when
        val exception = assertThrows(ForbiddenException::class.java) {
            service.getPerformance(USER_ID, listOf(1L), emptyList(), FROM, TO)
        }

        // then
        assertEquals(UserErrorCode.USER_SUSPENDED, exception.errorCode)
    }

    @Test
    fun `시작일이 종료일보다 늦거나 오늘보다 뒤이면 400이다`() {
        // given
        givenAccount(UserRole.COMPANY)

        // when
        val reversed = assertThrows(BusinessException::class.java) {
            service.getPerformance(USER_ID, emptyList(), emptyList(), TO, FROM)
        }
        val future = assertThrows(BusinessException::class.java) {
            service.getPerformance(USER_ID, emptyList(), emptyList(), TODAY.plusDays(1), null)
        }

        // then
        assertEquals(UserApiErrorCode.BAD_REQUEST, reversed.errorCode)
        assertEquals(UserApiErrorCode.BAD_REQUEST, future.errorCode)
        Mockito.verifyNoInteractions(companyPostMetricReader)
    }

    private fun givenAccount(role: UserRole, status: UserStatus = UserStatus.ACTIVE) {
        Mockito.`when`(userReader.read(USER_ID)).thenReturn(
            UserAccountDto(
                userId = USER_ID,
                letsCareerUserId = null,
                email = "company@example.com",
                status = status,
                role = role,
                joinedAt = LocalDateTime.of(2026, 8, 1, 9, 0),
            ),
        )
    }

    private fun givenSheet(posts: List<CompanyPostMetricReader.Post>, vararg metrics: CompanyPostMetricDto) {
        val sheet = CompanyPostMetricSheetDto(FROM, TO, COLLECTED_SINCE, metrics.toList())
        Mockito.`when`(companyPostMetricReader.read(posts, FROM, TO, TODAY)).thenReturn(sheet)
    }

    private fun metric(type: ContentEventTargetType, id: Long, impressions: Long?, views: Long, ctaClicks: Long) =
        CompanyPostMetricDto(type, id, impressions, views, ctaClicks, daily = emptyList())

    private fun job(id: Long, ownerUserId: Long, deleted: Boolean = false): Job {
        val job = Mockito.mock(Job::class.java)
        Mockito.`when`(job.id).thenReturn(id)
        Mockito.`when`(job.ownerUserId).thenReturn(ownerUserId)
        Mockito.`when`(job.deletedAt).thenReturn(if (deleted) LocalDateTime.of(2026, 12, 1, 0, 0) else null)
        return job
    }

    private fun bootcamp(id: Long, ownerUserId: Long): Bootcamp {
        val bootcamp = Mockito.mock(Bootcamp::class.java)
        Mockito.`when`(bootcamp.id).thenReturn(id)
        Mockito.`when`(bootcamp.ownerUserId).thenReturn(ownerUserId)
        Mockito.`when`(bootcamp.deletedAt).thenReturn(null)
        return bootcamp
    }

    private companion object {
        const val USER_ID = 17L
        const val OTHER_USER_ID = 18L
        val FROM: LocalDate = LocalDate.of(2026, 12, 1)
        val TO: LocalDate = LocalDate.of(2026, 12, 3)
        val TODAY: LocalDate = LocalDate.of(2026, 12, 3)
        val COLLECTED_SINCE: LocalDate = LocalDate.of(2026, 12, 2)
    }
}
