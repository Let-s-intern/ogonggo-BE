package com.ogonggo.adminapi.salesdeal.business

import com.ogonggo.adminapi.saleslead.business.AdminSalesLeadManagerResult
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import java.time.LocalDate
import java.time.LocalDateTime

/** 딜 목록. 지운 리드·고객사에 붙은 딜은 빠진다. 등록 순이다. */
data class AdminSalesDealListResult(
    val deals: List<AdminSalesDealResult>,
)

/** 딜 한 건과 붙은 리드·고객사의 요약. */
data class AdminSalesDealResult(
    val id: Long,
    val salesLeadId: Long,
    val salesLead: AdminSalesDealLeadResult,
    val name: String,
    val stageId: String,
    val manager: AdminSalesLeadManagerResult?,
    val memo: String?,
    val legacyId: String?,
    val customFields: Map<String, Any>,
    val advertisementContract: AdminSalesDealContractResult?,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(
            deal: SalesDeal,
            salesLead: SalesLead,
            managerNames: Map<Long, String?>,
            optionNames: AdminSalesOptionNames,
            contracts: Map<Long, AdvertisementContract>,
            contractProducts: Map<Long, List<AdvertisementContractProductDto>>,
        ): AdminSalesDealResult = AdminSalesDealResult(
            id = deal.requiredId(),
            salesLeadId = deal.salesLeadId,
            salesLead = AdminSalesDealLeadResult.from(salesLead, managerNames, optionNames),
            name = deal.name,
            stageId = deal.stageId,
            manager = deal.managerUserId?.let { AdminSalesLeadManagerResult(it, managerNames[it]) },
            memo = deal.memo,
            legacyId = deal.legacyId,
            customFields = deal.customFields,
            advertisementContract = deal.advertisementContractId?.let { contractId ->
                contracts[contractId]?.let { AdminSalesDealContractResult.from(it, contractProducts[contractId].orEmpty()) }
            },
            createdAt = deal.createdAt,
        )
    }
}

/**
 * 딜에 연결한 광고 계약의 요약(2026-12-11, LC-3730).
 * 딜에서 뺀 금액·결제와 캘린더·타임라인이 그리는 광고 상품 노출 기간을 싣는다(2026-12-14, LC-3740).
 */
data class AdminSalesDealContractResult(
    val id: Long,
    val companyName: String,
    val contractName: String,
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
    val paymentAmount: Int?,
    val paid: Boolean,
    val paidDate: LocalDate?,
    val products: List<AdminSalesDealContractProductResult>,
) {
    companion object {
        fun from(contract: AdvertisementContract, products: List<AdvertisementContractProductDto>) = AdminSalesDealContractResult(
            id = checkNotNull(contract.id) { "광고 계약 식별자가 없습니다." },
            companyName = contract.companyName,
            contractName = contract.contractName,
            recruitmentTitle = contract.recruitmentTitle,
            status = contract.status,
            paymentAmount = contract.paymentAmount,
            paid = contract.paid,
            paidDate = contract.paidDate,
            products = products.map { AdminSalesDealContractProductResult(it.productName, it.startDate, it.endDate) },
        )
    }
}

/** 계약에 붙인 광고 상품 하나의 이름과 노출 기간. 기간을 정하지 않은 상품은 날짜가 null이다. */
data class AdminSalesDealContractProductResult(
    val productName: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
)

/** 딜 표의 리드 칸이 읽는 리드·고객사 요약. 단계·카테고리는 세일즈 옵션의 지금 이름이다. */
data class AdminSalesDealLeadResult(
    val id: Long,
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val stage: AdminSalesOptionRefResult,
    val category: AdminSalesOptionRefResult?,
    val manager: AdminSalesLeadManagerResult?,
    /** 세일즈 보드 목록 표(리드 표 문서)의 사용자 속성 값. */
    val customFields: Map<String, Any>,
) {
    companion object {
        fun from(salesLead: SalesLead, managerNames: Map<Long, String?>, optionNames: AdminSalesOptionNames) =
            AdminSalesDealLeadResult(
                id = checkNotNull(salesLead.id) { "리드 식별자가 없습니다." },
                kind = salesLead.kind,
                companyName = salesLead.companyName,
                name = salesLead.name,
                title = salesLead.title,
                email = salesLead.email,
                stage = optionNames.ref(SalesOptionKind.STAGE, salesLead.stageOptionId),
                category = optionNames.refOrNull(SalesOptionKind.CATEGORY, salesLead.categoryOptionId),
                manager = salesLead.managerUserId?.let { AdminSalesLeadManagerResult(it, managerNames[it]) },
                customFields = salesLead.customFieldValues(),
            )
    }
}

data class AdminSalesDealCustomFieldsResult(
    val salesDealId: Long,
    val customFields: Map<String, Any>,
)

data class AdminSalesDealBulkDeleteResult(
    val deletedCount: Int,
    val skippedCount: Int,
)

/** CSV 가져오기 결과. 건너뛴 옛 딜 id는 파일 순서다. */
data class AdminSalesDealImportResult(
    val createdCount: Int,
    val skippedCount: Int,
    val skippedLegacyIds: List<String>,
)

internal fun SalesDeal.requiredId(): Long = checkNotNull(id) { "딜 식별자가 없습니다." }
