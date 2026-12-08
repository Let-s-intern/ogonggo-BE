package com.ogonggo.adminapi.salesboard.implement.dto

import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContractDto
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import java.time.LocalDateTime

/**
 * 세일즈 보드 카드 한 장의 원재료다. 카드 하나가 리드·고객사(sales_lead 한 행) 담당자 한 명이다(2026-12-05, LC-3684).
 * 리드와 고객사 모두 자기 단계 옵션 칸에 놓이고 구분([kind])으로 나눈다(2026-12-07, LC-3705).
 */
data class SalesBoardCardDto(
    val salesLeadId: Long,
    val kind: SalesLeadKind,
    val companyName: String,
    val name: String?,
    val title: String?,
    /** 칸. 단계 옵션(sales_option.id)이다. */
    val stageOptionId: Long,
    /** 출처 옵션(sales_option.id). 고르지 않았으면 null이다. */
    val sourceOptionId: Long?,
    /** 카테고리 옵션(sales_option.id). 고르지 않았으면 null이다. */
    val categoryOptionId: Long?,
    val managerUserId: Long?,
    /** 오공고 기업 회원과 연결했는지. */
    val memberLinked: Boolean,
    val registeredAt: LocalDateTime,
    /** 삭제되지 않은 메모. 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터. */
    val notes: List<SalesTimelineNote>,
    /** 이 사람의 광고 계약 전부. 등록 역순. */
    val contracts: List<SalesLeadContractDto>,
    /** 계약별 상품. 상품이 없는 계약은 맵에 없다. */
    val productsByContract: Map<Long, List<AdvertisementContractProductDto>>,
    /** 세일즈 보드 목록 표의 사용자 속성 값. 키는 속성 id이고 없으면 빈 맵이다. */
    val customFields: Map<String, Any>,
)
