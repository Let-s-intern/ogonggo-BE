package com.ogonggo.adminapi.advertisementcontract.presentation.request

import com.ogonggo.core.advertisementcontract.domain.AdvertisementReportInsight
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementReportInsightDraftDto
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class ReplaceAdminAdvertisementReportInsightsRequest(
    @field:Schema(
        description = "인사이트 목록. 이 상품의 인사이트를 통째로 바꾸고 목록 순서가 보이는 순서입니다. 빈 목록이면 모두 걷어냅니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    @field:Valid
    @field:Size(max = AdvertisementReportInsight.MAX_COUNT)
    val insights: List<AdminAdvertisementReportInsightRequest>,
    @field:Schema(
        description = "true 이면 지금 기업 회원의 리포트에 보냅니다. false 이면 운영자만 보는 임시 저장이며, 이미 보낸 것도 숨겨집니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val published: Boolean,
) {
    fun toDrafts(): List<AdvertisementReportInsightDraftDto> = insights.map { AdvertisementReportInsightDraftDto(it.title, it.body) }
}

data class AdminAdvertisementReportInsightRequest(
    @field:Schema(description = "제목", example = "광고가 사실상 유일한 유입 경로였어요", requiredMode = Schema.RequiredMode.REQUIRED)
    @field:NotBlank
    @field:Size(max = AdvertisementReportInsight.MAX_TITLE_LENGTH)
    val title: String,
    @field:Schema(description = "본문", requiredMode = Schema.RequiredMode.REQUIRED)
    @field:NotBlank
    @field:Size(max = AdvertisementReportInsight.MAX_BODY_LENGTH)
    val body: String,
)

data class ChangeAdminAdvertisementReportSettingsRequest(
    @field:Schema(description = "기업 회원에게 이 상품의 비즈니스 리포트를 보일지. false이면 csvDownloadVisible, pdfDownloadVisible을 무엇으로 보내든 서버가 false로 저장합니다.", requiredMode = Schema.RequiredMode.REQUIRED)
    @field:NotNull
    val businessReportVisible: Boolean?,
    @field:Schema(description = "비즈니스 리포트에 CSV로 내려받기 버튼을 보일지. 버튼 노출 설정이고 서버의 CSV 접근을 막지 않습니다.", requiredMode = Schema.RequiredMode.REQUIRED)
    @field:NotNull
    val csvDownloadVisible: Boolean?,
    @field:Schema(description = "비즈니스 리포트에 PDF로 저장하기 버튼을 보일지. 버튼 노출 설정입니다.", requiredMode = Schema.RequiredMode.REQUIRED)
    @field:NotNull
    val pdfDownloadVisible: Boolean?,
    @field:Schema(description = "리포트 집계 시작일. reportEndDate와 함께 보내거나 둘 다 비웁니다. 둘 다 비우면 상품 기간으로 셉니다. 상품 시작일보다 앞이어도 됩니다.")
    val reportStartDate: LocalDate? = null,
    @field:Schema(description = "리포트 집계 종료일(포함). 상품 종료일보다 뒤여도 되고, 리포트는 오늘까지만 셉니다.")
    val reportEndDate: LocalDate? = null,
)
