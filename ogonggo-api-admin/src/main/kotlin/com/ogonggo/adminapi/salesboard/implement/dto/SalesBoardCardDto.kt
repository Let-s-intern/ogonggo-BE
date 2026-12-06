package com.ogonggo.adminapi.salesboard.implement.dto

import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import java.time.LocalDateTime

/**
 * 세일즈 보드 카드 한 장의 원재료다. 카드 하나가 리드나 고객사 담당자 한 명이다(2026-12-05, LC-3684).
 * 리드는 늘 컨택 시작 칸이고, 리드 출처·카테고리는 이름이 같은 고객사 값으로 바꿔 둔다.
 */
data class SalesBoardCardDto(
    val targetType: SalesTimelineNoteTargetType,
    val targetId: Long,
    val companyName: String,
    val name: String?,
    val title: String?,
    val stage: CustomerStage,
    /** 리드면 리드 단계, 고객사면 null. */
    val leadStage: SalesLeadStage?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    val managerUserId: Long?,
    /** 오공고 기업 회원과 연결했는지. */
    val memberLinked: Boolean,
    val registeredAt: LocalDateTime,
    /** 삭제되지 않은 메모. 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터. */
    val notes: List<SalesTimelineNote>,
    /** 이 사람의 광고 계약 전부. 등록 역순. */
    val contracts: List<CustomerContractDto>,
    /** 계약별 상품. 상품이 없는 계약은 맵에 없다. */
    val productsByContract: Map<Long, List<AdvertisementContractProductDto>>,
)
