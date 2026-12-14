package com.ogonggo.adminapi.salesboard.presentation.response

import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardAdvertisementPeriodResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardCalendarNoteResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardCalendarResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardCardRefResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardCardResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardColumnResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardContractResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardManagerResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardNoteResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardResult
import com.ogonggo.adminapi.salesboard.business.AdminSalesBoardScheduledNoteResult
import com.ogonggo.adminapi.salesoption.presentation.response.AdminSalesOptionRefResponse
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminSalesBoardResponse(
    @Schema(description = "필터에 맞는 카드 수")
    val total: Int,
    @Schema(description = "칸. 지우지 않은 단계 옵션 전부를 옵션 순서(고정 첫 단계가 맨 앞)로 줍니다.")
    val columns: List<AdminSalesBoardColumnResponse>,
    @Schema(description = "카드. 마지막 컨택일이 늦은 순(없으면 뒤), 같으면 등록 역순입니다.")
    val cards: List<AdminSalesBoardCardResponse>,
) {
    companion object {
        fun from(result: AdminSalesBoardResult) = AdminSalesBoardResponse(
            total = result.total,
            columns = result.columns.map(AdminSalesBoardColumnResponse::from),
            cards = result.cards.map(AdminSalesBoardCardResponse::from),
        )
    }
}

data class AdminSalesBoardColumnResponse(
    @Schema(description = "단계 옵션 식별자(sales_option.id)")
    val stageOptionId: Long,
    @Schema(description = "단계 옵션 이름")
    val name: String,
    @Schema(description = "고정 첫 단계(시작 전)면 true. 늘 맨 앞 칸입니다.")
    val fixedFirst: Boolean,
    val count: Int,
    @Schema(description = "칸에 든 카드의 대표 계약 금액 합(원)")
    val amount: Long,
) {
    companion object {
        fun from(result: AdminSalesBoardColumnResult) =
            AdminSalesBoardColumnResponse(result.stageOptionId, result.name, result.fixedFirst, result.count, result.amount)
    }
}

data class AdminSalesBoardCardResponse(
    @Schema(description = "구분. LEAD 리드, CUSTOMER 고객사. 칸을 옮겨도 바뀌지 않습니다.")
    val kind: SalesLeadKind,
    @Schema(description = "리드·고객사 식별자(sales_lead.id). 상세·수정·메모는 리드 API(/sales-leads/{salesLeadId})를 씁니다.")
    val id: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    @Schema(description = "칸. 이 행의 단계 옵션입니다.")
    val stage: AdminSalesOptionRefResponse,
    @Schema(description = "첫 연락 수단 옵션(세일즈 옵션의 SOURCE). 고르지 않았으면 null입니다.")
    val source: AdminSalesOptionRefResponse?,
    @Schema(description = "카테고리 옵션(세일즈 옵션의 CATEGORY). 고르지 않았으면 null입니다.")
    val category: AdminSalesOptionRefResponse?,
    @Schema(description = "담당 관리자. 없으면 null입니다.")
    val manager: AdminSalesBoardManagerResponse?,
    @Schema(description = "오공고 기업 회원과 연결했는지")
    val memberLinked: Boolean,
    @Schema(description = "최근 상황. 타임라인 맨 위(날짜가 가장 늦은) 메모입니다. 없으면 null입니다.")
    val latestNote: AdminSalesBoardNoteResponse?,
    @Schema(description = "컨택 횟수. 기록(RECORD) 메모 수입니다.")
    val recordCount: Int,
    @Schema(description = "마지막 컨택일. 구분 없이 가장 늦은 메모 날짜입니다. 없으면 null입니다.")
    val lastContactedDate: LocalDate?,
    @Schema(description = "다음 예정. 오늘 이후 가장 이른 예정 메모, 없으면 가장 늦은 지난 예정(overdue=true)입니다. 예정 메모가 없으면 null입니다.")
    val scheduledNote: AdminSalesBoardScheduledNoteResponse?,
    @Schema(description = "지금 칸에 들어온 날. 바뀐 단계 이름이 지금 단계 이름과 같은 마지막 상태변경 메모 날짜, 없으면 등록일입니다.")
    val stageEnteredDate: LocalDate,
    @Schema(description = "대표 계약. 이 사람의 유료 광고 신청(APPLICATION_FORM) 중 반려를 뺀 가장 최근 계약입니다. 없으면 null입니다.")
    val contract: AdminSalesBoardContractResponse?,
    val registeredAt: LocalDateTime,
    @Schema(
        description = "목록 표의 사용자 속성 값. 키는 속성 id(GET /sales-board/table), 값은 그 속성 타입의 값입니다. 없으면 빈 객체입니다. " +
            "속성을 지우거나 타입을 바꿔도 남은 값은 그대로 오므로 정의에 없거나 타입이 맞지 않는 값은 빈 값으로 봅니다.",
    )
    val customFields: Map<String, Any>,
) {
    companion object {
        fun from(result: AdminSalesBoardCardResult) = AdminSalesBoardCardResponse(
            kind = result.kind,
            id = result.id,
            companyName = result.companyName,
            name = result.name,
            title = result.title,
            stage = AdminSalesOptionRefResponse.from(result.stage),
            source = result.source?.let(AdminSalesOptionRefResponse::from),
            category = result.category?.let(AdminSalesOptionRefResponse::from),
            manager = result.manager?.let(AdminSalesBoardManagerResponse::from),
            memberLinked = result.memberLinked,
            latestNote = result.latestNote?.let(AdminSalesBoardNoteResponse::from),
            recordCount = result.recordCount,
            lastContactedDate = result.lastContactedDate,
            scheduledNote = result.scheduledNote?.let(AdminSalesBoardScheduledNoteResponse::from),
            stageEnteredDate = result.stageEnteredDate,
            contract = result.contract?.let(AdminSalesBoardContractResponse::from),
            registeredAt = result.registeredAt,
            customFields = result.customFields,
        )
    }
}

data class AdminSalesBoardManagerResponse(
    val userId: Long,
    @Schema(description = "프로필 이름, 없으면 닉네임")
    val name: String?,
) {
    companion object {
        fun from(result: AdminSalesBoardManagerResult) = AdminSalesBoardManagerResponse(result.userId, result.name)
    }
}

data class AdminSalesBoardNoteResponse(
    val id: Long,
    val type: SalesTimelineNoteType,
    val date: LocalDate,
    val content: String?,
    @Schema(description = "붙은 딜(sales_deal.id). 없으면 null입니다.")
    val salesDealId: Long?,
    @Schema(description = "붙일 때(딜 변경 메모는 남길 때)의 딜 이름. 딜이 없으면 null입니다.")
    val salesDealName: String?,
) {
    companion object {
        fun from(result: AdminSalesBoardNoteResult) =
            AdminSalesBoardNoteResponse(result.id, result.type, result.date, result.content, result.salesDealId, result.salesDealName)
    }
}

data class AdminSalesBoardScheduledNoteResponse(
    val id: Long,
    val date: LocalDate,
    val content: String?,
    @Schema(description = "날짜가 오늘보다 앞이면 true(기한 지남)")
    val overdue: Boolean,
    @Schema(description = "붙은 딜(sales_deal.id). 없으면 null입니다.")
    val salesDealId: Long?,
    @Schema(description = "붙일 때(딜 변경 메모는 남길 때)의 딜 이름. 딜이 없으면 null입니다.")
    val salesDealName: String?,
) {
    companion object {
        fun from(result: AdminSalesBoardScheduledNoteResult) = AdminSalesBoardScheduledNoteResponse(
            result.id,
            result.date,
            result.content,
            result.overdue,
            result.salesDealId,
            result.salesDealName,
        )
    }
}

data class AdminSalesBoardContractResponse(
    val contractId: Long,
    @Schema(description = "계약 이름. 화면이 공고명 대신 보입니다.")
    val contractName: String,
    @Schema(description = "공고명. 어드민 계약은 null일 수 있습니다.")
    val recruitmentTitle: String?,
    val status: AdvertisementContractStatus,
    @Schema(description = "계약이 생긴 경로. APPLICATION_FORM 광고 신청, COMPANY_POSTING 비즈니스 공고 등록입니다.")
    val source: AdvertisementContractSource,
    @Schema(description = "결제 금액, 없으면 예산(원). 둘 다 없으면 null입니다.")
    val amount: Int?,
    @Schema(description = "결제 금액이 정해졌으면 true, amount가 예산이면 false")
    val amountConfirmed: Boolean,
    @Schema(description = "상품 광고 기간 중 가장 이른 시작일. 기간이 정해진 상품이 없으면 null입니다.")
    val startDate: LocalDate?,
    @Schema(description = "상품 광고 기간 중 가장 늦은 종료일")
    val endDate: LocalDate?,
    @Schema(description = "광고 항목(계약 상품) 수")
    val productCount: Int,
    @Schema(description = "종료일이 오늘보다 앞인 광고 항목 수")
    val endedProductCount: Int,
) {
    companion object {
        fun from(result: AdminSalesBoardContractResult) = AdminSalesBoardContractResponse(
            contractId = result.contractId,
            contractName = result.contractName,
            recruitmentTitle = result.recruitmentTitle,
            status = result.status,
            source = result.source,
            amount = result.amount,
            amountConfirmed = result.amountConfirmed,
            startDate = result.startDate,
            endDate = result.endDate,
            productCount = result.productCount,
            endedProductCount = result.endedProductCount,
        )
    }
}

data class AdminSalesBoardCalendarResponse(
    @Schema(description = "기간 안의 예정·상태변경 메모. 날짜순입니다.")
    val notes: List<AdminSalesBoardCalendarNoteResponse>,
    @Schema(description = "기간과 겹치는 광고 기간(계약 상품). 시작일순이며 반려 계약은 뺍니다.")
    val advertisementPeriods: List<AdminSalesBoardAdvertisementPeriodResponse>,
) {
    companion object {
        fun from(result: AdminSalesBoardCalendarResult) = AdminSalesBoardCalendarResponse(
            notes = result.notes.map(AdminSalesBoardCalendarNoteResponse::from),
            advertisementPeriods = result.advertisementPeriods.map(AdminSalesBoardAdvertisementPeriodResponse::from),
        )
    }
}

data class AdminSalesBoardCardRefResponse(
    @Schema(description = "리드·고객사 식별자(sales_lead.id)")
    val id: Long,
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val stage: AdminSalesOptionRefResponse,
) {
    companion object {
        fun from(result: AdminSalesBoardCardRefResult) = AdminSalesBoardCardRefResponse(
            id = result.id,
            kind = result.kind,
            companyName = result.companyName,
            name = result.name,
            stage = AdminSalesOptionRefResponse.from(result.stage),
        )
    }
}

data class AdminSalesBoardCalendarNoteResponse(
    val id: Long,
    @Schema(description = "SCHEDULED 예정, STAGE_CHANGE 상태변경")
    val type: SalesTimelineNoteType,
    val date: LocalDate,
    val content: String?,
    val fromStage: String?,
    val toStage: String?,
    @Schema(description = "날짜가 오늘보다 앞인 예정 메모면 true(기한 지남)")
    val overdue: Boolean,
    val card: AdminSalesBoardCardRefResponse,
    @Schema(description = "붙은 딜(sales_deal.id). 없으면 null입니다.")
    val salesDealId: Long?,
    @Schema(description = "붙일 때(딜 변경 메모는 남길 때)의 딜 이름. 딜이 없으면 null입니다.")
    val salesDealName: String?,
) {
    companion object {
        fun from(result: AdminSalesBoardCalendarNoteResult) = AdminSalesBoardCalendarNoteResponse(
            id = result.id,
            type = result.type,
            date = result.date,
            content = result.content,
            fromStage = result.fromStage,
            toStage = result.toStage,
            overdue = result.overdue,
            card = AdminSalesBoardCardRefResponse.from(result.card),
            salesDealId = result.salesDealId,
            salesDealName = result.salesDealName,
        )
    }
}

data class AdminSalesBoardAdvertisementPeriodResponse(
    val contractId: Long,
    val contractProductId: Long,
    val productName: String,
    @Schema(description = "계약 이름. 화면이 공고명 대신 보입니다.")
    val contractName: String,
    @Schema(description = "공고명. 어드민 계약은 null일 수 있습니다.")
    val recruitmentTitle: String?,
    val contractStatus: AdvertisementContractStatus,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val card: AdminSalesBoardCardRefResponse,
) {
    companion object {
        fun from(result: AdminSalesBoardAdvertisementPeriodResult) = AdminSalesBoardAdvertisementPeriodResponse(
            contractId = result.contractId,
            contractProductId = result.contractProductId,
            productName = result.productName,
            contractName = result.contractName,
            recruitmentTitle = result.recruitmentTitle,
            contractStatus = result.contractStatus,
            startDate = result.startDate,
            endDate = result.endDate,
            card = AdminSalesBoardCardRefResponse.from(result.card),
        )
    }
}
