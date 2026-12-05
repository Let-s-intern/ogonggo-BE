package com.ogonggo.adminapi.salesboard.business

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import java.time.LocalDate
import java.time.LocalDateTime

/** 칸반·목록 공용 카드 목록. 칸은 고객사 단계 6개를 정의 순서로 모두 준다. */
data class AdminSalesBoardResult(
    val total: Int,
    val columns: List<AdminSalesBoardColumnResult>,
    val cards: List<AdminSalesBoardCardResult>,
)

/** 칸 머리의 건수와 금액 합(원). 금액은 카드 대표 계약 금액의 합이다. */
data class AdminSalesBoardColumnResult(
    val stage: CustomerStage,
    val count: Int,
    val amount: Long,
)

data class AdminSalesBoardCardResult(
    val targetType: SalesTimelineNoteTargetType,
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    /** 칸. 리드는 늘 컨택 시작이다. */
    val stage: CustomerStage,
    /** 리드 단계. 고객사면 null이다. */
    val leadStage: SalesLeadStage?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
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
    /** 지금 칸에 들어온 날. 그 단계로 바꾼 상태변경 메모 날짜, 없으면 등록일이다. */
    val stageEnteredDate: LocalDate,
    /** 대표 계약. 반려를 뺀 가장 최근 계약이다. */
    val contract: AdminSalesBoardContractResult?,
    val registeredAt: LocalDateTime,
)

/** 카드를 가리키는 값. 리드를 다른 칸으로 옮기면 새 고객사를 가리킨다. */
data class AdminSalesBoardCardKey(
    val targetType: SalesTimelineNoteTargetType,
    val id: Long,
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
)

data class AdminSalesBoardScheduledNoteResult(
    val id: Long,
    val date: LocalDate,
    val content: String?,
    /** 날짜가 오늘보다 앞이면 true. */
    val overdue: Boolean,
)

data class AdminSalesBoardContractResult(
    val contractId: Long,
    val recruitmentTitle: String,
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
    val targetType: SalesTimelineNoteTargetType,
    val id: Long,
    val companyName: String,
    val name: String?,
    val stage: CustomerStage,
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
)

data class AdminSalesBoardAdvertisementPeriodResult(
    val contractId: Long,
    val contractProductId: Long,
    val productName: String,
    val recruitmentTitle: String,
    val contractStatus: AdvertisementContractStatus,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val card: AdminSalesBoardCardRefResult,
)
