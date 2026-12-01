package com.ogonggo.userapi.companyposting.presentation

import com.ogonggo.core.error.ForbiddenException
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.userapi.auth.implement.OgonggoTokenProvider
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceDaily
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceItem
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceResult
import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceService
import com.ogonggo.userapi.config.UserSecurityConfiguration
import com.ogonggo.userapi.error.UserApiExceptionHandler
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate

@WebMvcTest(controllers = [CompanyPostPerformanceController::class])
@Import(UserSecurityConfiguration::class, UserApiExceptionHandler::class)
class CompanyPostPerformanceControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var companyPostPerformanceService: CompanyPostPerformanceService

    @MockBean
    private lateinit var ogonggoTokenProvider: OgonggoTokenProvider

    @Test
    fun `본인 공고의 성과를 채용공고와 부트캠프로 나눠 주고 모르는 노출은 null로 준다`() {
        // given
        Mockito.`when`(companyPostPerformanceService.getPerformance(USER_ID, listOf(1L, 2L), listOf(3L), FROM, TO)).thenReturn(
            CompanyPostPerformanceResult(
                from = FROM,
                to = TO,
                impressionCollectedSince = LocalDate.of(2026, 12, 2),
                jobs = listOf(CompanyPostPerformanceItem(1L, 120L, 30L, 4L, emptyList()), CompanyPostPerformanceItem(2L, null, 7L, 0L, emptyList())),
                bootcamps = listOf(CompanyPostPerformanceItem(3L, 0L, 0L, 0L, emptyList())),
            ),
        )

        // when
        mockMvc.perform(
            get(PATH).param("jobIds", "1,2").param("bootcampIds", "3").param("from", "2026-12-01").param("to", "2026-12-03").with(authenticatedUser()),
        )
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.from").value("2026-12-01"))
            .andExpect(jsonPath("$.data.to").value("2026-12-03"))
            .andExpect(jsonPath("$.data.impressionCollectedSince").value("2026-12-02"))
            .andExpect(jsonPath("$.data.jobs[0].id").value(1))
            .andExpect(jsonPath("$.data.jobs[0].impressions").value(120))
            .andExpect(jsonPath("$.data.jobs[0].views").value(30))
            .andExpect(jsonPath("$.data.jobs[0].ctaClicks").value(4))
            .andExpect(jsonPath("$.data.jobs[1].impressions").value(nullValue()))
            .andExpect(jsonPath("$.data.bootcamps[0].impressions").value(0))
    }

    @Test
    fun `공고마다 일별 값을 날짜 순으로 주고 노출을 모르는 날은 null이다`() {
        // given
        val daily = listOf(
            CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 1), null, 2L, 1L),
            CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 2), 10L, 3L, 0L),
            CompanyPostPerformanceDaily(LocalDate.of(2026, 12, 3), 0L, 0L, 0L),
        )
        Mockito.`when`(companyPostPerformanceService.getPerformance(USER_ID, listOf(1L), emptyList(), FROM, TO)).thenReturn(
            CompanyPostPerformanceResult(FROM, TO, LocalDate.of(2026, 12, 2), listOf(CompanyPostPerformanceItem(1L, null, 5L, 1L, daily)), emptyList()),
        )

        // when
        mockMvc.perform(get(PATH).param("jobIds", "1").param("from", "2026-12-01").param("to", "2026-12-03").with(authenticatedUser()))
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.jobs[0].daily.length()").value(3))
            .andExpect(jsonPath("$.data.jobs[0].daily[0].date").value("2026-12-01"))
            .andExpect(jsonPath("$.data.jobs[0].daily[0].impressions").value(nullValue()))
            .andExpect(jsonPath("$.data.jobs[0].daily[0].views").value(2))
            .andExpect(jsonPath("$.data.jobs[0].daily[0].ctaClicks").value(1))
            .andExpect(jsonPath("$.data.jobs[0].daily[1].impressions").value(10))
            .andExpect(jsonPath("$.data.jobs[0].daily[2].date").value("2026-12-03"))
            .andExpect(jsonPath("$.data.jobs[0].daily[2].impressions").value(0))
    }

    @Test
    fun `번호와 기간을 모두 생략해도 받고 빈 목록과 생략으로 넘긴다`() {
        // given
        Mockito.`when`(companyPostPerformanceService.getPerformance(USER_ID, emptyList(), emptyList(), null, null)).thenReturn(
            CompanyPostPerformanceResult(FROM, TO, null, emptyList(), emptyList()),
        )

        // when
        mockMvc.perform(get(PATH).with(authenticatedUser()))
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.impressionCollectedSince").value(nullValue()))
            .andExpect(jsonPath("$.data.jobs.length()").value(0))
            .andExpect(jsonPath("$.data.bootcamps.length()").value(0))
    }

    @Test
    fun `기업회원이 아니면 403이고 로그인하지 않으면 401이다`() {
        // given
        Mockito.`when`(companyPostPerformanceService.getPerformance(USER_ID, listOf(1L), emptyList(), null, null))
            .thenThrow(ForbiddenException(UserErrorCode.COMPANY_ROLE_REQUIRED))

        // then
        mockMvc.perform(get(PATH).param("jobIds", "1").with(authenticatedUser()))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("COMPANY_ROLE_REQUIRED"))
        mockMvc.perform(get(PATH).param("jobIds", "1"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `번호가 각각 20개를 넘거나 번호나 날짜 형식이 틀리면 400이다`() {
        val tooMany = (1..21).joinToString(",")

        mockMvc.perform(get(PATH).param("bootcampIds", tooMany).with(authenticatedUser())).andExpect(status().isBadRequest)
        mockMvc.perform(get(PATH).param("jobIds", tooMany).with(authenticatedUser())).andExpect(status().isBadRequest)
        mockMvc.perform(get(PATH).param("from", "12/01").with(authenticatedUser())).andExpect(status().isBadRequest)
        mockMvc.perform(get(PATH).param("jobIds", "abc").with(authenticatedUser())).andExpect(status().isBadRequest)
        Mockito.verifyNoInteractions(companyPostPerformanceService)
    }

    private fun authenticatedUser() = authentication(UsernamePasswordAuthenticationToken(USER_ID, null, emptyList()))

    private companion object {
        const val USER_ID = 42L
        const val PATH = "/api/v1/users/me/posting-performance"
        val FROM: LocalDate = LocalDate.of(2026, 12, 1)
        val TO: LocalDate = LocalDate.of(2026, 12, 3)
    }
}
