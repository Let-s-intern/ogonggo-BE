package com.ogonggo.adminapi.salesdeal.business

import java.time.LocalDate

/**
 * 딜 하나를 만드는 값이다. 만들기와 CSV 가져오기의 한 행이 같다. 선택 값의 빈 글자는 null로 바꿔 넣는다.
 * [stageId]가 없으면 딜 단계 선택지의 맨 앞 단계다. [customFields]의 `null` 값은 넣지 않는다.
 */
data class AdminSalesDealCreateCommand(
    val salesLeadId: Long,
    val name: String,
    val stageId: String?,
    val periodStartDate: LocalDate?,
    val periodEndDate: LocalDate?,
    val managerUserId: Long?,
    val memo: String?,
    val legacyId: String?,
    val paymentAmount: Long?,
    val paid: Boolean,
    val paidDate: LocalDate?,
    val customFields: Map<String, Any?>,
)

/** 고치기에서 보낸 칸의 값이다. 보내지 않은 칸은 이 값이 없고(null), `null`을 보낸 칸은 `Sent(null)`이다. */
data class Sent<out T>(val value: T)

/**
 * 딜 고치기. 보낸 칸만 바꾼다. 리드·이름·단계·결제 완료는 비울 수 없어 null이면 보내지 않은 것이다.
 * 결제는 칸끼리 합친다(금액만 보내면 결제 완료·결제일은 그대로).
 */
data class AdminSalesDealUpdateCommand(
    val salesLeadId: Long? = null,
    val name: String? = null,
    val stageId: String? = null,
    val periodStartDate: Sent<LocalDate?>? = null,
    val periodEndDate: Sent<LocalDate?>? = null,
    val managerUserId: Sent<Long?>? = null,
    val memo: Sent<String?>? = null,
    val legacyId: Sent<String?>? = null,
    val paymentAmount: Sent<Long?>? = null,
    val paid: Boolean? = null,
    val paidDate: Sent<LocalDate?>? = null,
)
