package com.ogonggo.adminapi.saleslead.presentation.request

import com.ogonggo.core.saleslead.domain.SalesLeadCategory
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel
import com.ogonggo.core.saleslead.domain.SalesLeadSource
import com.ogonggo.core.saleslead.domain.SalesLeadStage
import com.ogonggo.core.saleslead.implement.dto.SalesLeadActivityAppendDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.time.LocalDate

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
    @Schema(description = "이메일. 연락 채널과 상관없이 따로 받습니다. 연락처가 같은 리드 건너뛰기와 오공고 회원 후보 찾기에 씁니다.")
    @field:Size(max = 255)
    @field:Pattern(regexp = EMAIL_OR_BLANK, message = "이메일 형식이 올바르지 않습니다.")
    val email: String? = null,
    @field:Size(max = 20)
    val phone: String? = null,
    val source: SalesLeadSource? = null,
    val category: SalesLeadCategory? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate? = null,
    @Schema(description = "다음 액션 내용. 예: 미팅, 팔로업, 담당자 찾기")
    @field:Size(max = 100)
    val nextAction: String? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
) {
    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.trim(),
        title = title.orNullIfBlank(),
        contactChannel = contactChannel,
        contact = contact.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        source = source,
        category = category,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        stage = stage,
        nextActionDate = nextActionDate,
        nextAction = nextAction.orNullIfBlank(),
        memo = memo.orNullIfBlank(),
    )
}

/** 리드 수정 폼. 리드 정보를 통째로 바꾸며 보내지 않거나 비운 선택 값은 지운다. CSV로 만든 회사만 있는 리드를 고칠 수 있게 이름은 선택이다. */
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
    @Schema(description = "이메일. 연락 채널과 상관없이 따로 받습니다. 연락처가 같은 리드 건너뛰기와 오공고 회원 후보 찾기에 씁니다.")
    @field:Size(max = 255)
    @field:Pattern(regexp = EMAIL_OR_BLANK, message = "이메일 형식이 올바르지 않습니다.")
    val email: String? = null,
    @field:Size(max = 20)
    val phone: String? = null,
    val source: SalesLeadSource? = null,
    val category: SalesLeadCategory? = null,
    @field:Size(max = 2048)
    val websiteUrl: String? = null,
    @field:Size(max = 20)
    val businessNumber: String? = null,
    val stage: SalesLeadStage,
    val nextActionDate: LocalDate? = null,
    @Schema(description = "다음 액션 내용. 예: 미팅, 팔로업, 담당자 찾기")
    @field:Size(max = 100)
    val nextAction: String? = null,
    @field:Size(max = 10_000)
    val memo: String? = null,
) {
    fun toFields(): SalesLeadFieldsDto = SalesLeadFieldsDto(
        companyName = companyName.trim(),
        name = name.orNullIfBlank(),
        title = title.orNullIfBlank(),
        contactChannel = contactChannel,
        contact = contact.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        source = source,
        category = category,
        websiteUrl = websiteUrl.orNullIfBlank(),
        businessNumber = businessNumber.orNullIfBlank(),
        stage = stage,
        nextActionDate = nextActionDate,
        nextAction = nextAction.orNullIfBlank(),
        memo = memo.orNullIfBlank(),
    )
}

data class CreateAdminSalesLeadActivityRequest(
    val contactedDate: LocalDate,
    @field:NotBlank
    @field:Size(max = 10_000)
    val content: String,
) {
    fun toDto(): SalesLeadActivityAppendDto = SalesLeadActivityAppendDto(contactedDate = contactedDate, content = content.trim())
}

/** 컨택 기록 수정 폼. 날짜와 내용을 함께 바꾼다. */
data class ReplaceAdminSalesLeadActivityRequest(
    val contactedDate: LocalDate,
    @field:NotBlank
    @field:Size(max = 10_000)
    val content: String,
) {
    fun toDto(): SalesLeadActivityAppendDto = SalesLeadActivityAppendDto(contactedDate = contactedDate, content = content.trim())
}

/** 리드와 잇거나 후보에서 뺄 오공고 기업 회원. */
data class AdminSalesLeadMemberRequest(
    @Schema(description = "기업 회원 식별자(users.id)")
    @field:Positive
    val userId: Long,
)

/** 도메인(`SalesLead`)의 이메일 검증과 같은 모양이다. 비어 있으면 없는 값으로 본다. */
private const val EMAIL_OR_BLANK = """^\s*$|^\s*[^@\s]+@[^@\s]+\.[^@\s]+\s*$"""

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
