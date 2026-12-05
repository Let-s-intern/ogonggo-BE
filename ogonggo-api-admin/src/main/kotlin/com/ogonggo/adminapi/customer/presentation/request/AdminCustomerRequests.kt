package com.ogonggo.adminapi.customer.presentation.request

import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

/**
 * 고객사 추가·수정 폼. 회사명과 담당자 이름이 필수다. 단계는 받지 않는다(추가는 컨택 시작, 변경은 단계 변경 API). 수정은 통째로 바꾸며 보내지 않거나 비운 선택 값은 지운다.
 * 같은 회사 사람 추가도 회사명을 채워 이 폼으로 보낸다.
 */
data class AdminCustomerRequest(
    @field:NotBlank
    @field:Size(max = 150)
    val companyName: String,
    @field:NotBlank
    @field:Size(max = 50)
    val name: String,
    @Schema(description = "직함")
    @field:Size(max = 50)
    val title: String? = null,
    @Schema(description = "이메일. 광고 계약의 담당자 이메일과 견줘 이 사람의 딜·거래액을 셉니다.")
    @field:Email
    @field:Size(max = 255)
    val email: String? = null,
    @field:Size(max = 20)
    val phone: String? = null,
    val source: CustomerSource? = null,
    val category: CustomerCategory? = null,
    @Schema(description = "담당 관리자 식별자(users.id). 관리자 회원이어야 합니다.")
    @field:Positive
    val managerUserId: Long? = null,
    @Schema(description = "고정 메모")
    @field:Size(max = 10_000)
    val memo: String? = null,
) {
    fun toFields(): CustomerFieldsDto = CustomerFieldsDto(
        companyName = companyName.trim(),
        name = name.trim(),
        title = title.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        source = source,
        category = category,
        managerUserId = managerUserId,
        memo = memo.orNullIfBlank(),
    )
}

/** 단계 변경. 바뀐 단계와 함께 상태변경 메모에 남길 한 줄을 받는다. */
data class AdminCustomerStageRequest(
    val stage: CustomerStage,
    @Schema(description = "상태변경 메모에 남길 내용. 비워도 됩니다.")
    @field:Size(max = 10_000)
    val content: String? = null,
) {
    fun contentOrNull(): String? = content.orNullIfBlank()
}

/** 고객사 담당자와 이을 오공고 기업 회원. */
data class AdminCustomerMemberRequest(
    @Schema(description = "기업 회원 식별자(users.id)")
    @field:Positive
    val userId: Long,
)

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
