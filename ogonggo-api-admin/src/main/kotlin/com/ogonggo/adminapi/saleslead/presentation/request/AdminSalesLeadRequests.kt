package com.ogonggo.adminapi.saleslead.presentation.request

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

/**
 * 리드·고객사 추가 폼. 회사명·담당자 이름이 필수다. 선택 값의 빈 글자는 없는 값으로 저장한다.
 * 구분을 보내지 않으면 리드, 단계를 보내지 않으면 고정 첫 단계(시작 전)다.
 * 그 밖의 연락처는 추가 연락수단 목록으로 받는다. 예전 필드(contact, contactChannelOptionId)는 받지 않고 보내도 무시한다(2026-12-07, LC-3706).
 */
data class CreateAdminSalesLeadRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:NotBlank
    @field:Size(max = 50)
    val name: String,
    @field:Size(max = 50)
    val title: String? = null,
    @Schema(description = "이메일. 오공고 회원 후보를 찾을 때 씁니다. 광고 계약은 이메일이 아니라 연결한 회원으로 붙습니다.")
    @field:Email
    @field:Size(max = 255)
    val email: String? = null,
    @Schema(description = "전화번호. 받은 표기 그대로 저장합니다.")
    @field:Size(max = 20)
    val phone: String? = null,
    @Schema(description = "첫 연락 수단 옵션 식별자(sales_option.id, 종류 SOURCE). 보내지 않으면 없습니다.")
    @field:Positive
    val sourceOptionId: Long? = null,
    @Schema(description = "카테고리 옵션 식별자(sales_option.id, 종류 CATEGORY). 보내지 않으면 없습니다.")
    @field:Positive
    val categoryOptionId: Long? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    @Schema(description = "구분. 보내지 않으면 LEAD(리드)입니다. 나중에 바꾸려면 PATCH /sales-leads/{salesLeadId}/kind")
    val kind: SalesLeadKind? = null,
    @Schema(description = "단계 옵션 식별자(sales_option.id, 종류 STAGE). 보내지 않으면 고정 첫 단계(시작 전)입니다.")
    @field:Positive
    val stageOptionId: Long? = null,
    @Schema(description = "담당 관리자 식별자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
    @Schema(description = "추가 연락수단. 순서대로 저장합니다. 보내지 않으면 없습니다.")
    @field:Size(max = SalesLeadContact.MAX_PER_SALES_LEAD)
    @field:Valid
    val additionalContacts: List<AdminSalesLeadContactRequest> = emptyList(),
) {
    fun toContacts(): List<SalesLeadContactDto> = additionalContacts.map(AdminSalesLeadContactRequest::toDto)

    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.trim(),
        title = title.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        sourceOptionId = sourceOptionId,
        categoryOptionId = categoryOptionId,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
    )

    fun kindOrDefault(): SalesLeadKind = kind ?: SalesLeadKind.LEAD
}

/**
 * 리드·고객사 수정 폼. 리드 정보를 통째로 바꾸며 보내지 않거나 비운 선택 값은 지운다. CSV로 만든 회사만 있는 리드를 고칠 수 있게 이름은 선택이다.
 * 구분과 단계는 받지 않는다. 구분 바꾸기·단계 변경 API로 바꿔 타임라인에 기록을 남긴다.
 * 추가 연락수단은 보내면 목록을 통째로 바꾸고, 보내지 않으면(null) 그대로 둔다. 예전 필드(contact, contactChannelOptionId)는 보내도 무시한다(2026-12-07, LC-3706).
 */
data class ReplaceAdminSalesLeadRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:Size(max = 50)
    val name: String? = null,
    @field:Size(max = 50)
    val title: String? = null,
    @Schema(description = "이메일. 오공고 회원 후보를 찾을 때 씁니다. 광고 계약은 이메일이 아니라 연결한 회원으로 붙습니다.")
    @field:Email
    @field:Size(max = 255)
    val email: String? = null,
    @Schema(description = "전화번호. 받은 표기 그대로 저장합니다.")
    @field:Size(max = 20)
    val phone: String? = null,
    @Schema(description = "첫 연락 수단 옵션 식별자(sales_option.id, 종류 SOURCE). 보내지 않으면 없습니다.")
    @field:Positive
    val sourceOptionId: Long? = null,
    @Schema(description = "카테고리 옵션 식별자(sales_option.id, 종류 CATEGORY). 보내지 않으면 없습니다.")
    @field:Positive
    val categoryOptionId: Long? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    @Schema(description = "담당 관리자 식별자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
    @Schema(description = "추가 연락수단. 보내면 목록을 이 순서대로 통째로 바꾸고(빈 배열이면 모두 지움), 보내지 않거나 null이면 그대로 둡니다.")
    @field:Size(max = SalesLeadContact.MAX_PER_SALES_LEAD)
    @field:Valid
    val additionalContacts: List<AdminSalesLeadContactRequest>? = null,
) {
    /** null이면 바꾸지 않는다. */
    fun toContactsOrNull(): List<SalesLeadContactDto>? = additionalContacts?.map(AdminSalesLeadContactRequest::toDto)

    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.orNullIfBlank(),
        title = title.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        sourceOptionId = sourceOptionId,
        categoryOptionId = categoryOptionId,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
    )
}

/** 추가 연락수단 한 줄. 값은 앞뒤 공백을 지워 저장한다. */
data class AdminSalesLeadContactRequest(
    @Schema(description = "추가 연락수단 옵션 식별자(sales_option.id, 종류 CONTACT_CHANNEL)")
    @field:NotNull
    @field:Positive
    val channelOptionId: Long?,
    @Schema(description = "값. 링크드인 주소, 카카오톡 아이디 등")
    @field:NotBlank
    @field:Size(max = SalesLeadContact.MAX_VALUE_LENGTH)
    val value: String,
) {
    fun toDto(): SalesLeadContactDto =
        SalesLeadContactDto(checkNotNull(channelOptionId) { "검증을 거친 추가 연락수단 옵션 식별자가 없습니다." }, value.trim())
}

/** 한 번에 지울 수 있는 행 수. 회원 옮기기와 같게 두었다. 목록 여러 쪽을 골라도 넉넉하고 한 트랜잭션의 잠금이 길어지지 않을 만큼이다. */
private const val MAX_BULK_DELETE_SALES_LEAD_IDS = 500

/** 여러 건 삭제. 같은 식별자가 여러 번 와도 한 번만 지운다. */
data class AdminSalesLeadBulkDeleteRequest(
    @Schema(description = "지울 리드·고객사 식별자(sales_lead.id). 1~500개")
    @field:Size(min = 1, max = MAX_BULK_DELETE_SALES_LEAD_IDS)
    val salesLeadIds: List<Long?>,
) {
    /** 배열 요소의 제약은 Bean Validation으로 선언할 수 없어 여기서 확인한다. */
    fun toSalesLeadIds(): List<Long> = salesLeadIds.map { id ->
        id?.takeIf { it > 0 } ?: throw InvalidRequestFieldException("salesLeadIds", "리드 식별자는 양수여야 합니다.")
    }
}

/** 단계 변경. 바뀐 단계 옵션과 함께 상태변경 메모에 남길 한 줄을 받는다. */
data class AdminSalesLeadStageRequest(
    @Schema(description = "단계 옵션 식별자(sales_option.id, 종류 STAGE)")
    @field:NotNull
    @field:Positive
    val stageOptionId: Long?,
    @Schema(description = "상태변경 메모에 남길 내용. 비워도 됩니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun contentOrNull(): String? = content.orNullIfBlank()

    fun requiredStageOptionId(): Long = checkNotNull(stageOptionId) { "검증을 거친 단계 옵션 식별자가 없습니다." }
}

/** 구분 바꾸기. 리드↔고객사 양쪽으로 바꿀 수 있다. */
data class AdminSalesLeadKindRequest(
    @Schema(description = "바꿀 구분. LEAD 리드, CUSTOMER 고객사")
    @field:NotNull
    val kind: SalesLeadKind?,
) {
    fun requiredKind(): SalesLeadKind = checkNotNull(kind) { "검증을 거친 구분이 없습니다." }
}

/** 세일즈 보드 목록 표의 사용자 속성 값 중 바꿀 것. 보낸 키만 합친다. */
data class AdminSalesLeadCustomFieldsRequest(
    @Schema(
        description = "키는 표 문서의 속성 id, 값은 그 속성 타입의 값입니다. null은 그 키를 지웁니다(정의에 없는 키도 지울 수 있습니다). " +
            "보내지 않은 키는 그대로입니다. TEXT는 2000자 이하 글자, URL은 2048자 이하 글자, NUMBER는 유한한 수, DATE는 YYYY-MM-DD, " +
            "SELECT는 선택지 id 하나, MULTI_SELECT는 겹치지 않는 선택지 id 배열(50개 이하), CHECKBOX는 true·false입니다.",
    )
    val values: Map<String, Any?>,
)

/** 리드와 잇거나 후보에서 뺄 오공고 기업 회원. */
data class AdminSalesLeadMemberRequest(
    @Schema(description = "기업 회원 식별자(users.id)")
    @field:Positive
    val userId: Long,
)

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
