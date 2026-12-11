package com.ogonggo.adminapi.salesdeal.presentation.request

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealCreateCommand
import com.ogonggo.adminapi.salesdeal.business.AdminSalesDealUpdateCommand
import com.ogonggo.adminapi.salesdeal.business.Sent
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.domain.SalesDealOption
import com.ogonggo.core.salesdeal.domain.SalesDealStage
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.LocalDate

private const val CUSTOM_FIELDS_DESCRIPTION =
    "딜 표 문서(GET /sales-deals/table)의 사용자 속성 값. 키는 속성 id이고 값 규칙은 리드의 사용자 속성과 같습니다. null 값은 넣지 않습니다."

/**
 * 딜 만들기와 CSV 가져오기의 한 행. 리드와 이름이 필수다. 선택 값의 빈 글자는 없는 값으로 저장한다.
 * 단계를 보내지 않으면 딜 단계 선택지의 맨 앞 단계다.
 */
data class CreateAdminSalesDealRequest(
    @Schema(description = "붙일 리드·고객사 행(sales_lead.id). 지우지 않은 행이어야 합니다.")
    @field:NotNull
    @field:Positive
    val salesLeadId: Long?,
    @Schema(description = "딜 이름. 앞뒤 공백을 지워 저장합니다.")
    @field:NotBlank
    @field:Size(max = SalesDeal.MAX_NAME_LENGTH)
    val name: String?,
    @Schema(description = "딜 단계 id(GET /sales-deals/options 의 stages[].id). 보내지 않으면 맨 앞 단계입니다.")
    val stageId: String? = null,
    val periodStartDate: LocalDate? = null,
    @Schema(description = "기간 종료일. 시작일보다 앞일 수 없습니다.")
    val periodEndDate: LocalDate? = null,
    @Schema(description = "딜 담당 관리자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @field:Size(max = SalesDeal.MAX_MEMO_LENGTH)
    val memo: String? = null,
    @Schema(description = "옛 세일즈 대시보드의 딜 id. CSV 가져오기가 이미 있는 딜을 건너뛰는 데 씁니다.")
    @field:Size(max = SalesDeal.MAX_LEGACY_ID_LENGTH)
    val legacyId: String? = null,
    @Schema(description = "결제. 보내지 않으면 금액 없음, 결제 완료 아님, 결제일 없음입니다.")
    @field:Valid
    val payment: AdminSalesDealPaymentRequest? = null,
    @Schema(description = CUSTOM_FIELDS_DESCRIPTION)
    val customFields: Map<String, Any?>? = null,
) {
    fun toCommand(): AdminSalesDealCreateCommand = AdminSalesDealCreateCommand(
        salesLeadId = checkNotNull(salesLeadId) { "검증을 거친 리드 식별자가 없습니다." },
        name = checkNotNull(name) { "검증을 거친 딜 이름이 없습니다." }.trim(),
        stageId = stageId,
        periodStartDate = periodStartDate,
        periodEndDate = periodEndDate,
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
        legacyId = legacyId.orNullIfBlank(),
        paymentAmount = payment?.amount,
        paid = payment?.paid ?: false,
        paidDate = payment?.paidDate,
        customFields = customFields.orEmpty(),
    )
}

data class AdminSalesDealPaymentRequest(
    @Schema(description = "금액(원). 0 이상의 정수이거나 null입니다.")
    @field:PositiveOrZero
    val amount: Long? = null,
    @Schema(description = "결제 완료. 체크한 딜의 금액이 매출입니다. 보내지 않으면 false입니다.")
    val paid: Boolean? = null,
    val paidDate: LocalDate? = null,
)

/**
 * 딜 고치기. 보낸 칸만 바꾸고 `null`을 보낸 칸은 비운다. 리드·이름·단계는 비울 수 없다.
 * 보낸 칸을 알아야 해서 data class가 아니라 칸마다 보냈는지 적는 setter를 둔다.
 */
class UpdateAdminSalesDealRequest {
    private val sent = mutableSetOf<String>()

    @Schema(description = "옮길 리드·고객사 행(sales_lead.id). 옮기면 옛 리드와 새 리드 둘 다에 딜 변경 메모가 남습니다. 비울 수 없습니다.")
    @field:Positive
    var salesLeadId: Long? = null
        set(value) {
            field = value
            sent += "salesLeadId"
        }

    @Schema(description = "딜 이름. 비울 수 없습니다.")
    @field:Size(max = SalesDeal.MAX_NAME_LENGTH)
    var name: String? = null
        set(value) {
            field = value
            sent += "name"
        }

    @Schema(description = "딜 단계 id. 비울 수 없습니다.")
    var stageId: String? = null
        set(value) {
            field = value
            sent += "stageId"
        }

    var periodStartDate: LocalDate? = null
        set(value) {
            field = value
            sent += "periodStartDate"
        }

    var periodEndDate: LocalDate? = null
        set(value) {
            field = value
            sent += "periodEndDate"
        }

    @Schema(description = "딜 담당 관리자(users.id). null이면 비웁니다.")
    @field:Positive
    var managerUserId: Long? = null
        set(value) {
            field = value
            sent += "managerUserId"
        }

    @field:Size(max = SalesDeal.MAX_MEMO_LENGTH)
    var memo: String? = null
        set(value) {
            field = value
            sent += "memo"
        }

    @field:Size(max = SalesDeal.MAX_LEGACY_ID_LENGTH)
    var legacyId: String? = null
        set(value) {
            field = value
            sent += "legacyId"
        }

    @Schema(description = "결제. 보낸 칸만 합칩니다(금액만 보내면 결제 완료·결제일은 그대로).")
    @field:Valid
    var payment: UpdateAdminSalesDealPaymentRequest? = null
        set(value) {
            field = value
            sent += "payment"
        }

    fun toCommand(): AdminSalesDealUpdateCommand {
        if ("salesLeadId" in sent && salesLeadId == null) throw InvalidRequestFieldException("salesLeadId", REQUIRED)
        if ("name" in sent && name.isNullOrBlank()) throw InvalidRequestFieldException("name", REQUIRED)
        if ("stageId" in sent && stageId == null) throw InvalidRequestFieldException("stageId", REQUIRED)
        val payment = payment ?: UpdateAdminSalesDealPaymentRequest()
        return AdminSalesDealUpdateCommand(
            salesLeadId = salesLeadId,
            name = name?.trim(),
            stageId = stageId,
            periodStartDate = sentOrNull("periodStartDate") { periodStartDate },
            periodEndDate = sentOrNull("periodEndDate") { periodEndDate },
            managerUserId = sentOrNull("managerUserId") { managerUserId },
            memo = sentOrNull("memo") { memo.orNullIfBlank() },
            legacyId = sentOrNull("legacyId") { legacyId.orNullIfBlank() },
            paymentAmount = payment.amountOrNull(),
            paid = payment.paidOrNull(),
            paidDate = payment.paidDateOrNull(),
        )
    }

    private fun <T> sentOrNull(name: String, value: () -> T): Sent<T>? = if (name in sent) Sent(value()) else null
}

/** 딜 고치기의 결제. 보낸 칸만 합친다. 결제 완료는 비울 수 없다. */
class UpdateAdminSalesDealPaymentRequest {
    private val sent = mutableSetOf<String>()

    @Schema(description = "금액(원). 0 이상의 정수이고 null이면 비웁니다.")
    @field:PositiveOrZero
    var amount: Long? = null
        set(value) {
            field = value
            sent += "amount"
        }

    @Schema(description = "결제 완료. 비울 수 없습니다.")
    var paid: Boolean? = null
        set(value) {
            field = value
            sent += "paid"
        }

    var paidDate: LocalDate? = null
        set(value) {
            field = value
            sent += "paidDate"
        }

    internal fun amountOrNull(): Sent<Long?>? = if ("amount" in sent) Sent(amount) else null

    internal fun paidOrNull(): Boolean? {
        if ("paid" in sent && paid == null) throw InvalidRequestFieldException("payment.paid", "참·거짓이어야 합니다.")
        return paid
    }

    internal fun paidDateOrNull(): Sent<LocalDate?>? = if ("paidDate" in sent) Sent(paidDate) else null
}

/** 딜 표의 사용자 속성 값 중 바꿀 것. 보낸 키만 합친다. */
data class AdminSalesDealCustomFieldsRequest(
    @Schema(
        description = "키는 딜 표 문서의 속성 id, 값은 그 속성 타입의 값입니다. null은 그 키를 지웁니다(정의에 없는 키도 지울 수 있습니다). " +
            "보내지 않은 키는 그대로입니다. 값 규칙은 리드의 사용자 속성(PATCH /sales-leads/{salesLeadId}/custom-fields)과 같습니다.",
    )
    val values: Map<String, Any?>,
)

/** 딜에 연결할 광고 계약(2026-12-11, LC-3730). */
data class AdminSalesDealContractLinkRequest(
    @Schema(description = "연결할 광고 계약(advertisement_contracts.id). 지우지 않은 다른 딜에 붙은 계약은 연결할 수 없습니다.")
    @field:NotNull
    @field:Positive
    val advertisementContractId: Long?,
) {
    fun toAdvertisementContractId(): Long = checkNotNull(advertisementContractId) { "검증을 거친 광고 계약 식별자가 없습니다." }
}

/** 한 번에 지울 수 있는 딜 수. 리드 여러 건 삭제와 같다. */
private const val MAX_BULK_DELETE_SALES_DEAL_IDS = 500

/** 여러 건 삭제. 같은 식별자가 여러 번 와도 한 번만 지운다. */
data class AdminSalesDealBulkDeleteRequest(
    @Schema(description = "지울 딜 식별자(sales_deal.id). 1~500개")
    @field:Size(min = 1, max = MAX_BULK_DELETE_SALES_DEAL_IDS)
    val salesDealIds: List<Long?>,
) {
    /** 배열 요소의 제약은 Bean Validation으로 선언할 수 없어 여기서 확인한다. */
    fun toSalesDealIds(): List<Long> = salesDealIds.map { id ->
        id?.takeIf { it > 0 } ?: throw InvalidRequestFieldException("salesDealIds", "딜 식별자는 양수여야 합니다.")
    }
}

/** 한 번에 가져올 수 있는 행 수. 리드 CSV 업로드와 같다. */
private const val MAX_IMPORT_ROWS = 2000

/** 딜 CSV 가져오기. 화면이 CSV를 읽어 행마다 만들기 본문과 같은 모양으로 보낸다. */
data class AdminSalesDealImportRequest(
    @Schema(description = "가져올 딜. 만들기 본문과 같은 모양이고 1~2,000행입니다.")
    @field:Size(min = 1, max = MAX_IMPORT_ROWS)
    @field:Valid
    val rows: List<CreateAdminSalesDealRequest>,
) {
    fun toCommands(): List<AdminSalesDealCreateCommand> = rows.map(CreateAdminSalesDealRequest::toCommand)
}

/**
 * 딜 단계 선택지 목록 전체. 순서가 보이는 순서이고 맨 앞 단계가 새 딜의 기본 단계다.
 * 길이·겹침은 core가 본다([SalesDealOption.validate]).
 */
data class AdminSalesDealOptionsRequest(
    @Schema(description = "단계 목록 전체. 비울 수 없고 50개까지입니다.")
    @field:Valid
    val stages: List<AdminSalesDealStageRequest>,
) {
    fun toStages(): List<SalesDealStage> = stages.map {
        SalesDealStage(it.id, it.name, checkNotNull(it.excludeFromUnpaid) { "검증을 거친 미결제 제외 표시가 없습니다." })
    }
}

data class AdminSalesDealStageRequest(
    @Schema(description = "단계 id. 화면이 정합니다. 1~40자이고 목록 안에서 겹치지 않습니다. 딜은 이 id를 가집니다.")
    val id: String,
    @Schema(description = "단계 이름. 앞뒤 공백을 빼고 1~30자이고 겹치지 않습니다. 앞뒤 공백을 지워 저장합니다.")
    val name: String,
    @Schema(description = "미결제 금액에서 뺄지. Drop·Fail처럼 매출이 되지 않을 딜의 단계입니다.")
    @field:NotNull
    val excludeFromUnpaid: Boolean?,
)

private const val REQUIRED = "비울 수 없습니다."

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
