package com.ogonggo.core.salesdeal.domain

import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

/** 딜 변경 메모를 만들 때 견주는 딜의 값이다. 고치기 전과 뒤를 하나씩 만든다. */
data class SalesDealState(
    val salesLeadId: Long,
    val name: String,
    val stageId: String,
    val periodStartDate: LocalDate?,
    val periodEndDate: LocalDate?,
    val managerUserId: Long?,
    val memo: String?,
    val paymentAmount: Long?,
    val paid: Boolean,
    val paidDate: LocalDate?,
    val advertisementContractId: Long?,
    val customFields: Map<String, Any>,
)

/**
 * 딜 변경 메모에 적을 이름들이다. 단계는 단계 id → 이름, 담당자는 관리자 회원 → 이름(없으면 null), 리드는 행 → `회사명 이름`,
 * 사용자 속성은 딜 표 문서의 속성 정의, 광고 계약은 계약 → 화면에 적을 글이다. 맵에 없으면 단계는 id, 담당자는 `회원 <id>`,
 * 리드는 `리드 <id>`, 광고 계약은 `#<id>`로 적는다.
 */
data class SalesDealChangeLabels(
    val stageNames: Map<String, String>,
    val managerNames: Map<Long, String?>,
    val leadNames: Map<Long, String>,
    val properties: List<SalesBoardTableProperty>,
    val contractNames: Map<Long, String> = emptyMap(),
)

/**
 * 딜을 만들고 고치고 지울 때 그 딜의 리드 타임라인에 남기는 딜 변경 메모의 내용 규칙이다(2026-12-09, LC-3721).
 * 프론트 목(`mocks/admin/salesDeals.ts`)과 글자 하나까지 같다.
 *
 * - 만들기는 `딜 '<이름>' 만듦`, 지우기는 `딜 '<이름>' 지움`이다.
 * - 고치기는 바뀐 칸마다 `<칸>: <전> → <뒤>` 한 줄이다. 한 줄이면 `딜 '<이름>' <줄>`, 여럿이면 첫 줄에 `딜 '<이름>'`, 그 아래 줄마다다.
 *   이름은 고친 뒤의 이름이다. 결제 완료는 `결제 완료: 체크`·`결제 완료: 체크 해제`, 금액은 `500,000원`, 빈 값은 `없음`이다.
 *   선택 속성은 선택지 이름, 체크박스는 `체크`·`체크 해제`다. 글 값은 앞뒤 공백을 지우고 50자에서 잘라 `…`을 붙인다.
 * - 칸은 적은 글로 견준다. 그래서 50자 뒤만 바뀐 메모처럼 글이 같으면 바뀌지 않은 것으로 본다. 옛 딜 id는 적지 않는다.
 * - 광고 계약 연결·해제는 `광고 계약: 없음 → #12` 한 줄이다(2026-12-11, LC-3730).
 */
object SalesDealChangeNote {
    const val MAX_VALUE_LENGTH = 50
    private const val EMPTY = "없음"

    fun created(name: String): String = "딜 '$name' 만듦"

    fun deleted(name: String): String = "딜 '$name' 지움"

    /** 바뀐 칸이 없으면 null이다. 메모를 남기지 않는다. */
    fun changed(before: SalesDealState, after: SalesDealState, labels: SalesDealChangeLabels): String? {
        val lines = changeLines(before, after, labels)
        return when {
            lines.isEmpty() -> null
            lines.size == 1 -> "딜 '${after.name}' ${lines.single()}"
            else -> (listOf("딜 '${after.name}'") + lines).joinToString("\n")
        }
    }

    /** 리드·고객사 행을 메모에 적는 글. 회사명과 담당자 이름을 띄어 잇는다. */
    fun leadLabel(companyName: String, name: String?): String =
        listOfNotNull(companyName, name).filter { it.isNotEmpty() }.joinToString(" ")

    private fun changeLines(before: SalesDealState, after: SalesDealState, labels: SalesDealChangeLabels): List<String> {
        val lines = mutableListOf<String>()
        fun line(label: String, from: String, to: String) {
            if (from != to) lines += "$label: $from → $to"
        }
        line("이름", before.name, after.name)
        if (before.salesLeadId != after.salesLeadId) {
            line("리드", labels.leadText(before.salesLeadId), labels.leadText(after.salesLeadId))
        }
        line("단계", labels.stageText(before.stageId), labels.stageText(after.stageId))
        line("기간 시작일", shown(before.periodStartDate?.toString()), shown(after.periodStartDate?.toString()))
        line("기간 종료일", shown(before.periodEndDate?.toString()), shown(after.periodEndDate?.toString()))
        line("담당자", labels.managerText(before.managerUserId), labels.managerText(after.managerUserId))
        line("금액", wonText(before.paymentAmount), wonText(after.paymentAmount))
        if (before.paid != after.paid) {
            lines += "결제 완료: ${if (after.paid) "체크" else "체크 해제"}"
        }
        line("결제일", shown(before.paidDate?.toString()), shown(after.paidDate?.toString()))
        line("메모", shown(before.memo), shown(after.memo))
        line("광고 계약", labels.contractText(before.advertisementContractId), labels.contractText(after.advertisementContractId))
        (before.customFields.keys + after.customFields.keys).forEach { key ->
            val property = labels.properties.firstOrNull { it.id == key }
            line(property?.name ?: key, customText(property, before.customFields[key]), customText(property, after.customFields[key]))
        }
        return lines
    }

    private fun SalesDealChangeLabels.leadText(salesLeadId: Long): String = leadNames[salesLeadId] ?: "리드 $salesLeadId"

    private fun SalesDealChangeLabels.stageText(stageId: String): String = stageNames[stageId] ?: stageId

    private fun SalesDealChangeLabels.contractText(contractId: Long?): String =
        if (contractId == null) EMPTY else contractNames[contractId] ?: "#$contractId"

    private fun SalesDealChangeLabels.managerText(userId: Long?): String =
        if (userId == null) EMPTY else managerNames[userId] ?: "회원 $userId"

    /** 비면 `없음`, 긴 글은 50자에서 자른다. */
    private fun shown(value: String?): String {
        val text = value?.trim()
        if (text.isNullOrEmpty()) return EMPTY
        return if (text.length > MAX_VALUE_LENGTH) "${text.take(MAX_VALUE_LENGTH)}…" else text
    }

    private fun wonText(amount: Long?): String =
        if (amount == null) EMPTY else "${String.format(Locale.KOREA, "%,d", amount)}원"

    /** 사용자 속성 값 하나를 글로. 체크박스는 체크·체크 해제, 다중 선택은 선택지 이름을 쉼표로, 선택은 선택지 이름이다. */
    private fun customText(property: SalesBoardTableProperty?, value: Any?): String {
        if (value == null || value == "") return EMPTY
        fun optionName(id: Any?): String = property?.options?.firstOrNull { it.id == id }?.name ?: id.toString()
        return when {
            value is Boolean -> if (value) "체크" else "체크 해제"
            value is List<*> -> if (value.isEmpty()) EMPTY else value.joinToString(", ") { optionName(it) }
            property?.type == SalesBoardTablePropertyType.SELECT -> optionName(value)
            value is Number -> shown(numberText(value))
            else -> shown(value.toString())
        }
    }

    /** 수는 화면(자바스크립트 `String(n)`)처럼 소수점 아래 0을 붙이지 않는다. 3.0은 `3`, 1.5는 `1.5`다. */
    private fun numberText(value: Number): String = when (value) {
        is Double, is Float -> if (value.toDouble().isFinite()) {
            BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
        } else {
            value.toString()
        }
        is BigDecimal -> value.stripTrailingZeros().toPlainString()
        else -> value.toString()
    }
}
