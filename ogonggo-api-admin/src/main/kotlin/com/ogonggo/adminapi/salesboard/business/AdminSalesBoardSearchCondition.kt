package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.core.saleslead.domain.SalesLeadKind
import java.time.LocalDate

/** 세일즈 보드의 칸반·목록·캘린더가 같이 쓰는 필터다. 모두 비우면 전체다. */
data class AdminSalesBoardSearchCondition(
    /** 칸. 단계 옵션(sales_option.id)이다. */
    val stageOptionId: Long? = null,
    /** 구분(리드·고객사). */
    val kind: SalesLeadKind? = null,
    /** 리드·고객사의 첫 연락 수단 옵션(sales_option.id)으로 거른다. */
    val sourceOptionId: Long? = null,
    /** 리드·고객사의 카테고리 옵션(sales_option.id)으로 거른다. */
    val categoryOptionId: Long? = null,
    val managerUserId: Long? = null,
    val quarter: AdminSalesBoardQuarter? = null,
    /** 회사명·이름 부분 일치(대소문자 무시). */
    val keyword: String? = null,
)

/** 분기. 그 분기에 등록됐거나 그 분기 날짜의 메모가 있는 카드를 고른다. */
data class AdminSalesBoardQuarter(
    val year: Int,
    val quarter: Int,
) {
    init {
        require(quarter in 1..4) { "분기는 1~4여야 합니다." }
    }

    val startDate: LocalDate get() = LocalDate.of(year, (quarter - 1) * 3 + 1, 1)
    val endDate: LocalDate get() = startDate.plusMonths(3).minusDays(1)

    fun contains(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)

    companion object {
        private val PATTERN = Regex("""^(\d{4})-Q([1-4])$""")

        /** `2026-Q4` 모양만 받는다. 아니면 null이다. */
        fun parse(text: String): AdminSalesBoardQuarter? =
            PATTERN.matchEntire(text.trim())?.destructured?.let { (year, quarter) ->
                AdminSalesBoardQuarter(year.toInt(), quarter.toInt())
            }
    }
}
