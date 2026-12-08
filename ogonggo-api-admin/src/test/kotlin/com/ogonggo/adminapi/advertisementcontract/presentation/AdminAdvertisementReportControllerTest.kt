package com.ogonggo.adminapi.advertisementcontract.presentation

import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementReportService
import com.ogonggo.adminapi.auth.business.AdminAuthService
import com.ogonggo.adminapi.auth.presentation.AdminAuthenticationFilter.Companion.ADMIN_AUTHORITY
import com.ogonggo.adminapi.config.AdminSecurityConfiguration
import com.ogonggo.adminapi.error.AdminApiExceptionHandler
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportSettings
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportAudienceDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportCsvRowDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetMatchDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementReportInsightDraftDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementReportInsightDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportDailyDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportExposureDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportProductDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportProductSumDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetTotalDto
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTotalDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTotalSumDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportSummaryDto
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductPosition
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.charset.StandardCharsets
import java.time.LocalDate

@WebMvcTest(controllers = [AdminAdvertisementReportController::class])
@Import(AdminSecurityConfiguration::class, AdminApiExceptionHandler::class)
class AdminAdvertisementReportControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @MockBean
    private lateinit var adminAuthService: AdminAuthService

    @MockBean
    private lateinit var adminAdvertisementReportService: AdminAdvertisementReportService

    @Test
    fun `관리자는 어느 계약이든 리포트와 CSV를 받는다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.getReport(1L, 7L, null, null)).thenReturn(REPORT)

        // when
        mockMvc.perform(admin(get(PATH)))
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.product.category").value("BANNER"))
            .andExpect(jsonPath("$.data.summary.scrollFunnel").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.daily[0].avgScrollPercent").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.daily[0].reach").value(60))
            .andExpect(jsonPath("$.data.audience.reach").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.audience.targetMatch.members").value(0))
            .andExpect(jsonPath("$.data.targets[0].publicationStartAt").value("2026-11-01"))
            .andExpect(jsonPath("$.data.targets[0].publicationEndAt").value("2026-11-30"))
            .andExpect(jsonPath("$.data.targets[0].total.impressions").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.targets[0].total.reach").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.targets[0].total.avgFrequency").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.data.insights[0].published").value(true))
            .andExpect(jsonPath("$.data.insights[1].published").value(false))
            .andExpect(jsonPath("$.data.settings.businessReportVisible").value(true))
            .andExpect(jsonPath("$.data.settings.csvDownloadVisible").value(true))
            .andExpect(jsonPath("$.data.settings.pdfDownloadVisible").value(true))
        val csv = mockMvc.perform(admin(get("$PATH.csv"))).andExpect(status().isOk).andReturn().response
        val lines = String(csv.contentAsByteArray, StandardCharsets.UTF_8).removePrefix("﻿").trimEnd('\n').split("\n")
        assertEquals(1 + REPORT.csvRows.size, lines.size)
        assertEquals("2026-11-01,12,11월 홈 상단,100,2,1,1,0,0,0,,", lines[1])
    }

    @Test
    fun `관리자는 상품의 인사이트를 통째로 저장하고 보낼지 정한다`() {
        // given
        val drafts = listOf(AdvertisementReportInsightDraftDto("제목", "본문"))
        Mockito.`when`(adminAdvertisementReportService.replaceInsights(1L, 7L, drafts, true))
            .thenReturn(listOf(AdvertisementReportInsightDto("제목", "본문", true)))

        // then
        mockMvc.perform(
            admin(
                put("/api/v1/admin/advertisement-contracts/1/products/7/report-insights")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"insights":[{"title":"제목","body":"본문"}],"published":true}"""),
            ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].title").value("제목"))
            .andExpect(jsonPath("$.data[0].published").value(true))
    }

    @Test
    fun `관리자는 비즈니스 리포트를 끄면서 CSV와 PDF를 켠 채 보내도 응답은 둘 다 꺼진 값이다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.changeReportSettings(1L, 7L, false, true, true, null, null))
            .thenReturn(AdvertisementContractReportSettings(false, false, false))

        // when
        mockMvc.perform(
            admin(
                put("/api/v1/admin/advertisement-contracts/1/products/7/report-settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessReportVisible":false,"csvDownloadVisible":true,"pdfDownloadVisible":true}"""),
            ),
        )
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.businessReportVisible").value(false))
            .andExpect(jsonPath("$.data.csvDownloadVisible").value(false))
            .andExpect(jsonPath("$.data.pdfDownloadVisible").value(false))
        Mockito.verify(adminAdvertisementReportService).changeReportSettings(1L, 7L, false, true, true, null, null)
    }

    @Test
    fun `관리자는 비즈니스 리포트를 켠 채 CSV만 끌 수 있다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.changeReportSettings(1L, 7L, true, false, true, null, null))
            .thenReturn(AdvertisementContractReportSettings(true, false, true))

        // when
        mockMvc.perform(
            admin(
                put("/api/v1/admin/advertisement-contracts/1/products/7/report-settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessReportVisible":true,"csvDownloadVisible":false,"pdfDownloadVisible":true}"""),
            ),
        )
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.businessReportVisible").value(true))
            .andExpect(jsonPath("$.data.csvDownloadVisible").value(false))
            .andExpect(jsonPath("$.data.pdfDownloadVisible").value(true))
    }

    @Test
    fun `관리자는 리포트 집계 기간을 상품 기간 밖으로 정할 수 있고 한쪽만 보내면 400이다`() {
        // given
        val start = LocalDate.of(2026, 10, 1)
        val end = LocalDate.of(2026, 12, 31)
        Mockito.`when`(adminAdvertisementReportService.changeReportSettings(1L, 7L, true, true, true, start, end))
            .thenReturn(AdvertisementContractReportSettings(true, true, true, start, end))
        Mockito.`when`(adminAdvertisementReportService.changeReportSettings(1L, 7L, true, true, true, start, null))
            .thenThrow(InvalidValueException(AdvertisementContractErrorCode.REPORT_AGGREGATION_PERIOD_INVALID))
        val path = "/api/v1/admin/advertisement-contracts/1/products/7/report-settings"

        // when
        mockMvc.perform(
            admin(
                put(path).contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessReportVisible":true,"csvDownloadVisible":true,"pdfDownloadVisible":true,"reportStartDate":"2026-10-01","reportEndDate":"2026-12-31"}"""),
            ),
        )
            // then
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reportStartDate").value("2026-10-01"))
            .andExpect(jsonPath("$.data.reportEndDate").value("2026-12-31"))
        mockMvc.perform(
            admin(
                put(path).contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessReportVisible":true,"csvDownloadVisible":true,"pdfDownloadVisible":true,"reportStartDate":"2026-10-01"}"""),
            ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("REPORT_AGGREGATION_PERIOD_INVALID"))
    }

    @Test
    fun `리포트 설정은 세 값이 모두 있어야 하고 계약에 붙지 않은 상품은 404, 토큰이 없으면 401이다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.changeReportSettings(1L, 8L, true, true, true, null, null))
            .thenThrow(EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND))
        val path = "/api/v1/admin/advertisement-contracts/1/products/7/report-settings"

        // when, then
        listOf("""{"businessReportVisible":true,"csvDownloadVisible":true}""", """{"csvDownloadVisible":true,"pdfDownloadVisible":true}""", "{}").forEach { body ->
            mockMvc.perform(admin(put(path).contentType(MediaType.APPLICATION_JSON).content(body))).andExpect(status().isBadRequest)
        }
        mockMvc.perform(
            admin(
                put("/api/v1/admin/advertisement-contracts/1/products/8/report-settings").contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessReportVisible":true,"csvDownloadVisible":true,"pdfDownloadVisible":true}"""),
            ),
        ).andExpect(status().isNotFound)
        mockMvc.perform(
            put(path).contentType(MediaType.APPLICATION_JSON).content("""{"businessReportVisible":true,"csvDownloadVisible":true,"pdfDownloadVisible":true}"""),
        ).andExpect(status().isUnauthorized)
    }

    @Test
    fun `인사이트는 여섯 개까지이고 제목과 본문이 비면 400이다`() {
        val seven = (1..7).joinToString(",") { """{"title":"t$it","body":"b$it"}""" }
        listOf(
            """{"insights":[$seven],"published":false}""",
            """{"insights":[{"title":" ","body":"본문"}],"published":false}""",
            """{"insights":[{"title":"제목","body":""}],"published":false}""",
            """{"insights":[{"title":"${"가".repeat(61)}","body":"본문"}],"published":false}""",
        ).forEach { body ->
            mockMvc.perform(
                admin(put("/api/v1/admin/advertisement-contracts/1/products/7/report-insights").contentType(MediaType.APPLICATION_JSON).content(body)),
            ).andExpect(status().isBadRequest)
        }
    }

    @Test
    fun `없는 계약은 404, 리포트가 없는 상품은 409, 관리자 토큰이 없으면 401이다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.getReport(1L, 8L, null, null))
            .thenThrow(EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND))
        Mockito.`when`(adminAdvertisementReportService.getReport(1L, 9L, null, null))
            .thenThrow(ConflictException(AdvertisementContractErrorCode.REPORT_NOT_AVAILABLE))

        // then
        mockMvc.perform(admin(get("/api/v1/admin/advertisement-contracts/1/products/8/report")))
            .andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND"))
        mockMvc.perform(admin(get("/api/v1/admin/advertisement-contracts/1/products/9/report")))
            .andExpect(status().isConflict).andExpect(jsonPath("$.code").value("REPORT_NOT_AVAILABLE"))
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized)
    }

    @Test
    fun `관리자는 계약 전체 합계를 받는다`() {
        // given
        Mockito.`when`(adminAdvertisementReportService.getTotal(1L)).thenReturn(
            AdvertisementContractReportTotalDto(
                total = AdvertisementContractReportTotalSumDto(100, 80, 2, 0.02, 1, 0),
                products = listOf(
                    AdvertisementContractReportProductSumDto(
                        7L, AdvertisementProductCategory.BANNER, AdvertisementProductPosition.JOB_HOME_TOP_BANNER, "홈 상단 배너", FROM, FROM, 100, 80, 2, 1, 0,
                    ),
                ),
            ),
        )

        // then
        mockMvc.perform(admin(get("/api/v1/admin/advertisement-contracts/1/report-summary")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total.impressions").value(100))
            .andExpect(jsonPath("$.data.products[0].position").value("JOB_HOME_TOP_BANNER"))
    }

    private fun admin(request: MockHttpServletRequestBuilder): MockHttpServletRequestBuilder =
        request.with(user("admin").authorities(SimpleGrantedAuthority(ADMIN_AUTHORITY)))

    private companion object {
        const val PATH = "/api/v1/admin/advertisement-contracts/1/products/7/report"
        val FROM: LocalDate = LocalDate.of(2026, 11, 1)

        val REPORT = AdvertisementContractReportDto(
            product = AdvertisementContractReportProductDto(
                1L, 7L, 3L, AdvertisementProductCategory.BANNER, AdvertisementProductPosition.JOB_HOME_TOP_BANNER, "홈 상단 배너", FROM, LocalDate.of(2026, 11, 30), null,
            ),
            from = FROM,
            to = FROM,
            collectedSince = FROM,
            uniqueCountsApproximate = false,
            rawCountsApproximate = false,
            summary = AdvertisementContractReportSummaryDto(100, 80, 2, 0.02, 1, 1, 0, 0, 0, 0, 0, 0.0, null, null, null),
            daily = listOf(AdvertisementContractReportDailyDto(FROM, 100, 80, 60, 2, 1, 1, 0, 0, 0, null, null)),
            exposures = listOf(AdvertisementContractReportExposureDto(12L, "11월 홈 상단", 100, 2, 0.02)),
            targets = listOf(
                AdvertisementContractReportTargetDto(
                    targetType = AdvertisementContractPromotionTarget.BOOTCAMP,
                    targetId = 701L,
                    title = "부트캠프",
                    publicationStartAt = LocalDate.of(2026, 11, 1),
                    publicationEndAt = LocalDate.of(2026, 11, 30),
                    total = AdvertisementContractReportTargetTotalDto(null, null, null, 0, 0, 0, 0, 0, 0, 0, null, null),
                    bySource = emptyList(),
                ),
            ),
            byJobField = emptyList(),
            audience = AdvertisementContractReportAudienceDto(
                reach = null,
                avgFrequency = null,
                adClickVisitors = null,
                targetJobFields = emptyList(),
                targetMatch = AdvertisementContractReportTargetMatchDto(matchedMembers = 0, members = 0, rate = null),
                byGrade = emptyList(),
            ),
            insights = listOf(
                AdvertisementReportInsightDto("광고가 유일한 유입이었어요", "조회 29회 중 27회가 광고 카드에서 나왔어요.", true),
                AdvertisementReportInsightDto("마감 전 재노출을 제안해요", "마감 2주 전 한 번 더 노출해 보세요.", false),
            ),
            csvRows = listOf(AdvertisementContractReportCsvRowDto(FROM, 12L, "11월 홈 상단", 100, 2, 1, 1, 0, 0, 0, null, null)),
        )
    }
}
