package com.ogonggo.core.advertisementcontract.domain

import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.enumeration.EnumField
import java.time.LocalDate

/**
 * 계약 상품의 성과 리포트를 열 수 없는 이유다.
 *
 * 리포트는 상품 기간 안에 그 상품의 노출로 들어온 이벤트를 세므로, 오공고 화면에 노출하지 않는 채널 상품과 기간이 없는 상품은 셀 수 없다.
 * 운영자가 비즈니스 리포트를 끈 상품은 셀 수는 있지만 기업 회원에게 보이지 않는다([HIDDEN_BY_ADMIN]). 어드민 응답은 이 값을 쓰지 않는다.
 */
enum class AdvertisementContractReportUnavailableReason(
    override val code: Int,
    override val desc: String,
) : EnumField {
    NO_PERIOD(1, "기간 미정"),
    NOT_EXPOSABLE(2, "집계 대상 아님"),
    HIDDEN_BY_ADMIN(3, "운영자가 숨김"),
    ;

    companion object {
        /**
         * 열 수 있으면 null이다. 여럿이 해당하면 채널 상품, 기간 없음, 운영자 숨김 순으로 먼저 걸린다.
         * [businessReportVisible]을 넘기지 않으면 운영자 숨김은 보지 않는다(어드민은 항상 리포트를 연다).
         */
        fun of(
            category: AdvertisementProductCategory,
            startDate: LocalDate?,
            endDate: LocalDate?,
            businessReportVisible: Boolean = true,
        ): AdvertisementContractReportUnavailableReason? =
            when {
                !category.exposable -> NOT_EXPOSABLE
                startDate == null || endDate == null -> NO_PERIOD
                !businessReportVisible -> HIDDEN_BY_ADMIN
                else -> null
            }
    }
}
