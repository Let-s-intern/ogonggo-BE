package com.ogonggo.core.saleslead.implement.dto

import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import java.time.LocalDate

/** 리드 등록과 전체 교체에 넣는 값이다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다. */
data class SalesLeadFieldsDto(
    val companyName: String,
    val name: String?,
    val title: String?,
    val contactChannel: SalesLeadContactChannel?,
    val contact: String?,
    val source: SalesLeadSource?,
    val category: SalesLeadCategory?,
    val websiteUrl: String?,
    val businessNumber: String?,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate?,
    val nextAction: String?,
    val memo: String?,
)

data class SalesLeadActivityAppendDto(
    val contactedDate: LocalDate,
    val content: String,
)

/** CSV 한 행으로 만드는 리드와, 있으면 그 행의 컨택 기록이다. */
data class SalesLeadImportDto(
    val fields: SalesLeadFieldsDto,
    val activity: SalesLeadActivityAppendDto?,
)

/** 목록 한 쪽. 리드마다 마지막 컨택일(컨택 기록의 가장 늦은 날)을 함께 준다. 기록이 없는 리드는 맵에 없다. */
data class SalesLeadPageDto(
    val salesLeads: List<SalesLead>,
    val lastContactedDates: Map<Long, LocalDate>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)
