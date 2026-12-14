package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionRefResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.LocalDate
import java.time.LocalDateTime

/** 칸반·목록 공용 카드 목록. 칸은 지우지 않은 단계 옵션 전부를 옵션 순서로 준다. */
data class AdminSalesBoardResult(
    val total: Int,
    val columns: List<AdminSalesBoardColumnResult>,
    val cards: List<AdminSalesBoardCardResult>,
)

/** 칸 머리의 건수와 금액 합(원). 금액은 카드 대표 계약 금액의 합이다. */
data class AdminSalesBoardColumnResult(
    val stageOptionId: Long,
    val name: String,
    /** 고정 첫 단계(시작 전)면 true. 늘 맨 앞 칸이다. */
    val fixedFirst: Boolean,
    val count: Int,
    val amount: Long,
)

data class AdminSalesBoardCardResult(
    val kind: SalesLeadKind,
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    /** 칸. 리드·고객사 모두 자기 단계 옵션이다. */
    val stage: AdminSalesOptionRefResult,
    /** 출처 옵션. 고르지 않았으면 null이다. */
    val source: AdminSalesOptionRefResult?,
    /** 카테고리 옵션. 고르지 않았으면 null이다. */
    val category: AdminSalesOptionRefResult?,
    val manager: AdminSalesBoardManagerResult?,
    val memberLinked: Boolean,
    /** 최근 상황. 타임라인 맨 위(날짜가 가장 늦은) 메모다. */
    val latestNote: AdminSalesBoardNoteResult?,
    /** 컨택 횟수. 기록 메모 수다. */
    val recordCount: Int,
    /** 마지막 컨택일. 구분 없이 가장 늦은 메모 날짜다. */
    val lastContactedDate: LocalDate?,
    /** 다음 예정. 오늘 이후 가장 이른 예정, 없으면 가장 늦은 지난 예정(기한 지남)이다. */
    val scheduledNote: AdminSalesBoardScheduledNoteResult?,
    /** 지금 칸에 들어온 날. 바뀐 단계 이름이 지금 단계 이름과 같은 마지막 상태변경 메모 날짜, 없으면 등록일이다. */
    val stageEnteredDate: LocalDate,
    /** 대표 계약. 유료 광고 신청 중 반려를 뺀 가장 최근 계약이다. */
    val contract: AdminSalesBoardContractResult?,
    val registeredAt: LocalDateTime,
    /** 세일즈 보드 목록 표의 사용자 속성 값. 키는 속성 id이고 없으면 빈 맵이다. */
    val customFields: Map<String, Any>,
)

data class AdminSalesBoardManagerResult(
    val userId: Long,
    val name: String?,
)

data class AdminSalesBoardNoteResult(
    val id: Long,
    val type: SalesTimelineNoteType,
    val date: LocalDate,
    val content: String?,
    /** 붙은 딜과 붙일 때의 딜 이름(2026-12-09, LC-3721). 없으면 null이다. */
    val salesDealId: Long? = null,
    val salesDealName: String? = null,
)

data class AdminSalesBoardScheduledNoteResult(
    val id: Long,
    val date: LocalDate,
    val content: String?,
    /** 날짜가 오늘보다 앞이면 true. */
    val overdue: Boolean,
    /** 붙은 딜과 붙일 때의 딜 이름(2026-12-09, LC-3721). 없으면 null이다. */
    val salesDealId: Long? = null,
    val salesDealName: String? = null,
)

data class AdminSalesBoardContractResult(
    val contractId: Long,
    /** 계약 이름. 화면이 공고명 대신 보인다(2026-12-14, LC-3740). */
    val contractName: String,
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
    val source: AdvertisementContractSource,
    /** 결제 금액, 없으면 예산(원). 둘 다 없으면 null. */
    val amount: Int?,
    /** 결제 금액이 정해졌으면 true, 예산이면 false. */
    val amountConfirmed: Boolean,
    /** 상품 광고 기간 중 가장 이른 시작일과 가장 늦은 종료일. 기간이 정해진 상품이 없으면 null. */
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val productCount: Int,
    /** 종료일이 오늘보다 앞인 상품 수. */
    val endedProductCount: Int,
)

/** 캘린더. 기간 안의 예정·상태변경 메모와 광고 기간이다. */
data class AdminSalesBoardCalendarResult(
    val notes: List<AdminSalesBoardCalendarNoteResult>,
    val advertisementPeriods: List<AdminSalesBoardAdvertisementPeriodResult>,
)

data class AdminSalesBoardCardRefResult(
    val id: Long,
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val stage: AdminSalesOptionRefResult,
)

data class AdminSalesBoardCalendarNoteResult(
    val id: Long,
    val type: SalesTimelineNoteType,
    val date: LocalDate,
    val content: String?,
    val fromStage: String?,
    val toStage: String?,
    /** 날짜가 오늘보다 앞인 예정 메모면 true. */
    val overdue: Boolean,
    val card: AdminSalesBoardCardRefResult,
    /** 붙은 딜과 붙일 때의 딜 이름(2026-12-09, LC-3721). 없으면 null이다. */
    val salesDealId: Long? = null,
    val salesDealName: String? = null,
)

data class AdminSalesBoardAdvertisementPeriodResult(
    val contractId: Long,
    val contractProductId: Long,
    val productName: String,
    val contractName: String,
    val recruitmentTitle: String?,
    val contractStatus: AdvertisementContractStatus,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val card: AdminSalesBoardCardRefResult,
)

/** 목록 표의 팀 공용 표 문서. [view]는 화면만 해석하는 뷰 설정 그대로다. */
data class AdminSalesBoardTableResult(
    val properties: List<SalesBoardTableProperty>,
    val view: Map<String, Any?>,
) {
    companion object {
        fun from(table: SalesBoardTable) = AdminSalesBoardTableResult(table.properties, table.viewSettings)
    }
}
