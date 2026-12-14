package com.ogonggo.adminapi.advertisementcontract.presentation.request

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.core.JsonToken
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractCreateCommand
import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractProductCommand
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.URL
import java.time.LocalDate

private const val MAX_CREATE_PRODUCTS = 20

/**
 * 세일즈가 협의를 마친 계약을 어드민에서 만든다(2026-12-11, LC-3730). 회사명·계약 이름만 필수다(2026-12-14, LC-3740).
 * 신청 폼에서만 받는 값(모집 마감일, 광고 목적, 예산, 사업자 번호, 계산서·소재 방식, 폼 답변)은 받지 않는다.
 */
data class CreateAdminAdvertisementContractRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:Schema(description = "계약 이름. 목록·상세·세일즈 보드·딜의 계약 줄에 공고명 대신 보입니다.")
    @field:NotBlank
    @field:Size(max = AdvertisementContract.MAX_CONTRACT_NAME_LENGTH)
    val contractName: String,
    @field:Schema(description = "공고명. 빈 글자는 없는 값으로 저장합니다.", nullable = true)
    @field:Size(max = 255)
    val recruitmentTitle: String? = null,
    @field:Schema(description = "홍보 유형. 보내지 않으면 JOB(채용 공고)입니다.", nullable = true)
    val promotionTarget: AdvertisementContractPromotionTarget? = null,
    @field:Schema(description = "공고 링크. HTTP 또는 HTTPS 절대 URL입니다. 빈 글자는 없는 값으로 저장합니다.", nullable = true)
    @field:Size(max = 2000)
    @field:URL(regexp = "(?i)^https?://.+$")
    val recruitmentUrl: String? = null,
    @field:Schema(description = "고객사 담당자 이름. 빈 글자는 없는 값으로 저장합니다.", nullable = true)
    @field:Size(max = 50)
    val managerName: String? = null,
    @field:Schema(description = "고객사 담당자 이메일. 빈 글자는 없는 값으로 저장합니다.", nullable = true)
    @field:Email
    @field:Size(max = 255)
    val email: String? = null,
    @field:Schema(description = "고객사 담당자 연락처. 빈 글자는 없는 값으로 저장합니다.", nullable = true)
    @field:Size(max = 20)
    val phoneNumber: String? = null,
    @field:Schema(description = "결제 금액(원). 승인·진행 중·완료이고 결제 완료인 계약의 금액이 매출입니다.", nullable = true)
    @field:Min(0)
    @field:JsonDeserialize(using = StrictNullableIntDeserializer::class)
    val paymentAmount: Int? = null,
    @field:Schema(description = "결제 완료. 보내지 않으면 false입니다.", nullable = true)
    val paid: Boolean? = null,
    @field:Schema(description = "결제일(yyyy-MM-dd). 결제 완료가 아니어도 둘 수 있습니다.", nullable = true)
    val paidDate: LocalDate? = null,
    @field:Schema(
        description = "붙일 광고 상품과 게시 기간. 상품 추가(POST .../products)와 같은 규칙입니다. 보내지 않으면 상품 없이 만듭니다.",
        requiredMode = Schema.RequiredMode.NOT_REQUIRED,
    )
    @field:Valid
    @field:Size(max = MAX_CREATE_PRODUCTS)
    val products: List<AddAdminAdvertisementContractProductRequest> = emptyList(),
    @field:Schema(
        description = "만든 계약을 연결할 딜(sales_deal.id). 주면 같은 트랜잭션에서 연결하고, 딜의 리드에 연결한 오공고 회원을 계약 회원으로 넣습니다.",
        nullable = true,
    )
    @field:Positive
    val salesDealId: Long? = null,
) {
    fun toCommand(): AdminAdvertisementContractCreateCommand = AdminAdvertisementContractCreateCommand(
        promotionTarget = promotionTarget ?: AdvertisementContractPromotionTarget.JOB,
        companyName = companyName,
        contractName = contractName,
        recruitmentTitle = recruitmentTitle,
        recruitmentUrl = recruitmentUrl,
        managerName = managerName,
        email = email,
        phoneNumber = phoneNumber,
        paymentAmount = paymentAmount,
        paid = paid ?: false,
        paidDate = paidDate,
        products = products.map { AdminAdvertisementContractProductCommand(it.productId, it.startDate, it.endDate) },
        salesDealId = salesDealId,
    )
}

data class ChangeAdminAdvertisementContractStatusRequest(
    @field:JsonDeserialize(using = StrictAdvertisementContractStatusDeserializer::class)
    val status: AdvertisementContractStatus,
)

/** 계약의 결제를 통째로 바꾼다(2026-12-14, LC-3740). 세 키 모두 보내야 하고, 금액·결제일은 null로 지운다. */
data class ChangeAdminAdvertisementContractPaymentAmountRequest(
    @param:JsonProperty(value = "paymentAmount", required = true)
    @field:Min(0)
    @field:JsonDeserialize(using = StrictNullableIntDeserializer::class)
    @field:Schema(description = "협의한 결제 금액(원). null을 보내면 입력한 금액을 해제합니다.", nullable = true)
    val paymentAmount: Int?,
    @param:JsonProperty(value = "paid", required = true)
    @field:JsonDeserialize(using = StrictBooleanDeserializer::class)
    @field:Schema(description = "결제 완료", requiredMode = Schema.RequiredMode.REQUIRED)
    val paid: Boolean,
    @param:JsonProperty(value = "paidDate", required = true)
    @field:Schema(description = "결제일(yyyy-MM-dd). null을 보내면 지웁니다. 결제 완료가 아니어도 둘 수 있습니다.", nullable = true)
    val paidDate: LocalDate?,
)

data class AddAdminAdvertisementContractProductRequest(
    @field:Positive
    @field:JsonDeserialize(using = StrictLongDeserializer::class)
    val productId: Long,
    @field:Schema(
        description = "게시 시작일(yyyy-MM-dd). 게시 기간은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다. " +
            "실제로 광고가 화면에 노출되는 기간은 광고 노출의 노출 기간(startAt~endAt)입니다.",
        example = "2026-11-02",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val startDate: LocalDate,
    @field:Schema(
        description = "게시 종료일(yyyy-MM-dd). 이 날까지 게시하며 시작일과 같아도 됩니다. 게시 기간은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다.",
        example = "2026-11-05",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val endDate: LocalDate,
)

data class ChangeAdminAdvertisementContractProductEndDateRequest(
    @field:Schema(
        description = "새 게시 종료일(yyyy-MM-dd). 이 날까지 게시하며 시작일과 같아도 됩니다. " +
            "게시 기간은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다. 노출 기간은 바뀌지 않습니다.",
        example = "2026-11-30",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val endDate: LocalDate,
)

data class AddAdminAdvertisementContractTargetRequest(
    @field:Schema(description = "대상 종류", requiredMode = Schema.RequiredMode.REQUIRED)
    val targetType: AdvertisementContractPromotionTarget,
    @field:Positive
    @field:JsonDeserialize(using = StrictTargetIdDeserializer::class)
    @field:Schema(description = "채용공고·부트캠프 식별자", requiredMode = Schema.RequiredMode.REQUIRED)
    val targetId: Long,
)

internal class StrictAdvertisementContractStatusDeserializer : JsonDeserializer<AdvertisementContractStatus>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): AdvertisementContractStatus {
        if (parser.currentToken != JsonToken.VALUE_STRING) {
            throw JsonMappingException.from(parser, "status는 enum 이름 문자열이어야 합니다.")
        }
        return try {
            AdvertisementContractStatus.valueOf(parser.text)
        } catch (_: IllegalArgumentException) {
            throw JsonMappingException.from(parser, "status는 유효한 enum 이름이어야 합니다.")
        }
    }
}

internal class StrictLongDeserializer : JsonDeserializer<Long>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Long {
        if (parser.currentToken != JsonToken.VALUE_NUMBER_INT) {
            throw JsonMappingException.from(parser, "productId는 정수여야 합니다.")
        }
        return parser.longValue
    }
}

internal class StrictNullableIntDeserializer : JsonDeserializer<Int?>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Int {
        if (parser.currentToken != JsonToken.VALUE_NUMBER_INT) {
            throw JsonMappingException.from(parser, "paymentAmount는 정수 또는 null이어야 합니다.")
        }
        return parser.intValue
    }
}

internal class StrictBooleanDeserializer : JsonDeserializer<Boolean>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Boolean {
        if (!parser.currentToken.isBoolean) {
            throw JsonMappingException.from(parser, "paid는 true 또는 false여야 합니다.")
        }
        return parser.booleanValue
    }
}

internal class StrictTargetIdDeserializer : JsonDeserializer<Long>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Long {
        if (parser.currentToken != JsonToken.VALUE_NUMBER_INT) {
            throw JsonMappingException.from(parser, "targetId는 정수여야 합니다.")
        }
        return parser.longValue
    }
}
