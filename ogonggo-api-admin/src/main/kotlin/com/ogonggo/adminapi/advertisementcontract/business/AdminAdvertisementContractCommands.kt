package com.ogonggo.adminapi.advertisementcontract.business

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import java.time.LocalDate

/**
 * 어드민이 만드는 계약이다(2026-12-11, LC-3730). 회사명·계약 이름만 필수이고 상품은 상품 추가와 같은 규칙이다.
 * [salesDealId]를 주면 만든 계약을 그 딜에 연결한다.
 */
data class AdminAdvertisementContractCreateCommand(
    val promotionTarget: AdvertisementContractPromotionTarget,
    val companyName: String,
    val contractName: String,
    val recruitmentTitle: String?,
    val recruitmentUrl: String?,
    val managerName: String?,
    val email: String?,
    val phoneNumber: String?,
    val paymentAmount: Int?,
    val paid: Boolean,
    val paidDate: LocalDate?,
    val products: List<AdminAdvertisementContractProductCommand>,
    val salesDealId: Long?,
)

/** 계약에 붙일 상품 하나와 게시 기간이다. */
data class AdminAdvertisementContractProductCommand(
    val productId: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
)
