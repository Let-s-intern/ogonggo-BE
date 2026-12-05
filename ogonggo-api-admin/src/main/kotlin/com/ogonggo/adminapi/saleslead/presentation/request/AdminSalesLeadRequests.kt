package com.ogonggo.adminapi.saleslead.presentation.request

import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

/** 리드 추가 폼. 회사명·담당자 이름·단계가 필수다. 선택 값의 빈 글자는 없는 값으로 저장한다. */
data class CreateAdminSalesLeadRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:NotBlank
    @field:Size(max = 50)
    val name: String,
    @field:Size(max = 50)
    val title: String? = null,
    val contactChannel: SalesLeadContactChannel? = null,
    @Schema(description = "연락처 또는 프로필 URL. 무엇인지는 contactChannel로 구분합니다.")
    @field:Size(max = 255)
    val contact: String? = null,
    val source: SalesLeadSource? = null,
    val category: SalesLeadCategory? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    val stage: SalesLeadStage,
    @Schema(description = "담당 관리자 식별자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
) {
    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.trim(),
        title = title.orNullIfBlank(),
        contactChannel = contactChannel,
        contact = contact.orNullIfBlank(),
        source = source,
        category = category,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
    )
}

/**
 * 리드 수정 폼. 리드 정보를 통째로 바꾸며 보내지 않거나 비운 선택 값은 지운다. CSV로 만든 회사만 있는 리드를 고칠 수 있게 이름은 선택이다.
 * 단계는 단계 변경 API로 바꾼다.
 */
data class ReplaceAdminSalesLeadRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:Size(max = 50)
    val name: String? = null,
    @field:Size(max = 50)
    val title: String? = null,
    val contactChannel: SalesLeadContactChannel? = null,
    @Schema(description = "연락처 또는 프로필 URL. 무엇인지는 contactChannel로 구분합니다.")
    @field:Size(max = 255)
    val contact: String? = null,
    val source: SalesLeadSource? = null,
    val category: SalesLeadCategory? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    @Schema(description = "담당 관리자 식별자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
) {
    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.orNullIfBlank(),
        title = title.orNullIfBlank(),
        contactChannel = contactChannel,
        contact = contact.orNullIfBlank(),
        source = source,
        category = category,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
    )
}

/** 단계 변경. 바뀐 단계와 함께 상태변경 메모에 남길 한 줄을 받는다. */
data class AdminSalesLeadStageRequest(
    val stage: SalesLeadStage,
    @Schema(description = "상태변경 메모에 남길 내용. 비워도 됩니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun contentOrNull(): String? = content.orNullIfBlank()
}

/** 리드와 잇거나 후보에서 뺄 오공고 기업 회원. */
data class AdminSalesLeadMemberRequest(
    @Schema(description = "기업 회원 식별자(users.id)")
    @field:Positive
    val userId: Long,
)

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
