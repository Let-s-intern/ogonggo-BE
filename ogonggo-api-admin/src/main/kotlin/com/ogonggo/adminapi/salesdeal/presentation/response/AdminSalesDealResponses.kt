package com.ogonggo.adminapi.salesdeal.presentation.response

import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealBulkDeleteResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealContractResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCustomFieldsResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealImportResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealLeadResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealListResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealPaymentResult
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealResult
import com.ogonggo.adminapi.saleslead.presentation.response.AdminSalesLeadManagerResponse
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionRefResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val CUSTOM_FIELDS_DESCRIPTION =
    "딜 표의 사용자 속성 값. 키는 속성 id(GET /sales-deals/table), 값은 그 속성 타입의 값입니다. 없으면 빈 객체입니다. " +
        "속성을 지우거나 타입을 바꿔도 남은 값은 그대로 오므로 정의에 없거나 타입이 맞지 않는 값은 빈 값으로 봅니다."

data class AdminSalesDealListResponse(
    @Schema(description = "지우지 않은 딜 전부. 등록 순입니다. 지운 리드·고객사에 붙은 딜은 빠집니다.")
    val deals: List<AdminSalesDealResponse>,
) {
    companion object {
        fun from(result: AdminSalesDealListResult) = AdminSalesDealListResponse(result.deals.map(AdminSalesDealResponse::from))
    }
}

data class AdminSalesDealResponse(
    @Schema(description = "딜 식별자(sales_deal.id)")
    val id: Long,
    @Schema(description = "붙은 리드·고객사 행(sales_lead.id)")
    val salesLeadId: Long,
    @Schema(description = "붙은 리드·고객사 행의 요약. 딜 표의 리드 칸이 읽습니다.")
    val salesLead: AdminSalesDealLeadResponse,
    val name: String,
    @Schema(description = "딜 단계 id(GET /sales-deals/options 의 stages[].id)")
    val stageId: String,
    val periodStartDate: LocalDate?,
    val periodEndDate: LocalDate?,
    @Schema(description = "딜 담당 관리자")
    val manager: AdminSalesLeadManagerResponse?,
    val memo: String?,
    @Schema(description = "옛 세일즈 대시보드의 딜 id. 옮겨 온 딜만 있습니다.")
    val legacyId: String?,
    val payment: AdminSalesDealPaymentResponse,
    @Schema(description = CUSTOM_FIELDS_DESCRIPTION)
    val customFields: Map<String, Any>,
    @Schema(description = "연결한 광고 계약의 요약. 연결이 없으면 null입니다.", nullable = true)
    val advertisementContract: AdminSalesDealContractResponse?,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(result: AdminSalesDealResult) = AdminSalesDealResponse(
            id = result.id,
            salesLeadId = result.salesLeadId,
            salesLead = AdminSalesDealLeadResponse.from(result.salesLead),
            name = result.name,
            stageId = result.stageId,
            periodStartDate = result.periodStartDate,
            periodEndDate = result.periodEndDate,
            manager = result.manager?.let(AdminSalesLeadManagerResponse::from),
            memo = result.memo,
            legacyId = result.legacyId,
            payment = AdminSalesDealPaymentResponse.from(result.payment),
            customFields = result.customFields,
            advertisementContract = result.advertisementContract?.let(AdminSalesDealContractResponse::from),
            createdAt = result.createdAt,
        )
    }
}

data class AdminSalesDealContractResponse(
    @Schema(description = "광고 계약 식별자(advertisement_contracts.id). 계약 상세 경로에 씁니다.")
    val id: Long,
    val companyName: String,
    @Schema(description = "공고명(광고명)")
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
) {
    companion object {
        fun from(result: AdminSalesDealContractResult) =
            AdminSalesDealContractResponse(result.id, result.companyName, result.recruitmentTitle, result.status)
    }
}

data class AdminSalesDealLeadResponse(
    val id: Long,
    @Schema(description = "LEAD 리드, CUSTOMER 고객사")
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    @Schema(description = "리드의 세일즈 단계 옵션")
    val stage: AdminSalesOptionRefResponse,
    @Schema(description = "카테고리 옵션")
    val category: AdminSalesOptionRefResponse?,
    @Schema(description = "리드 담당 관리자")
    val manager: AdminSalesLeadManagerResponse?,
    @Schema(description = "세일즈 보드 목록 표(GET /sales-board/table)의 사용자 속성 값. 없으면 빈 객체입니다.")
    val customFields: Map<String, Any>,
) {
    companion object {
        fun from(result: AdminSalesDealLeadResult) = AdminSalesDealLeadResponse(
            id = result.id,
            kind = result.kind,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            email = result.email,
            stage = AdminSalesOptionRefResponse.from(result.stage),
            category = result.category?.let(AdminSalesOptionRefResponse::from),
            manager = result.manager?.let(AdminSalesLeadManagerResponse::from),
            customFields = result.customFields,
        )
    }
}

data class AdminSalesDealPaymentResponse(
    @Schema(description = "금액(원). 없으면 null입니다.")
    val amount: Long?,
    @Schema(description = "결제 완료. 결제 완료인 딜의 금액이 매출입니다.")
    val paid: Boolean,
    val paidDate: LocalDate?,
) {
    companion object {
        fun from(result: AdminSalesDealPaymentResult) = AdminSalesDealPaymentResponse(result.amount, result.paid, result.paidDate)
    }
}

data class AdminSalesDealCustomFieldsResponse(
    val salesDealId: Long,
    @Schema(description = CUSTOM_FIELDS_DESCRIPTION)
    val customFields: Map<String, Any>,
) {
    companion object {
        fun from(result: AdminSalesDealCustomFieldsResult) = AdminSalesDealCustomFieldsResponse(result.salesDealId, result.customFields)
    }
}

data class AdminSalesDealBulkDeleteResponse(
    @Schema(description = "지운 딜 수")
    val deletedCount: Int,
    @Schema(description = "없거나 이미 지운 식별자 수. 같은 식별자가 여러 번 와도 한 번만 셉니다.")
    val skippedCount: Int,
) {
    companion object {
        fun from(result: AdminSalesDealBulkDeleteResult) = AdminSalesDealBulkDeleteResponse(result.deletedCount, result.skippedCount)
    }
}

data class AdminSalesDealOptionsResponse(
    @Schema(description = "딜 단계 선택지. 보이는 순서이고 맨 앞 단계가 새 딜의 기본 단계입니다.")
    val stages: List<AdminSalesDealStageResponse>,
) {
    companion object {
        fun from(stages: List<SalesDealStage>) = AdminSalesDealOptionsResponse(stages.map(AdminSalesDealStageResponse::from))
    }
}

data class AdminSalesDealStageResponse(
    @Schema(description = "단계 id. 딜의 stageId 값입니다.")
    val id: String,
    val name: String,
    @Schema(description = "미결제 금액에서 뺄지. 매출(결제 완료 딜의 금액)과는 상관없습니다.")
    val excludeFromUnpaid: Boolean,
) {
    companion object {
        fun from(stage: SalesDealStage) = AdminSalesDealStageResponse(stage.id, stage.name, stage.excludeFromUnpaid)
    }
}

data class AdminSalesDealImportResponse(
    @Schema(description = "만든 딜 수")
    val createdCount: Int,
    @Schema(description = "건너뛴 행 수. 옛 딜 id가 이미 있거나 앞 행과 겹치는 행입니다.")
    val skippedCount: Int,
    @Schema(description = "건너뛴 행의 옛 딜 id. 파일 순서입니다.")
    val skippedLegacyIds: List<String>,
) {
    companion object {
        fun from(result: AdminSalesDealImportResult) =
            AdminSalesDealImportResponse(result.createdCount, result.skippedCount, result.skippedLegacyIds)
    }
}
