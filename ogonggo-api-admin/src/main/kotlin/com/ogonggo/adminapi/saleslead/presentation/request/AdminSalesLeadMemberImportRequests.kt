package com.ogonggo.adminapi.saleslead.presentation.request

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Size

/** 한 번에 옮길 수 있는 회원 수. 리드에 없는 회원 목록을 모두 골라도 넉넉하고 한 트랜잭션이 길어지지 않을 만큼이다. */
const val MAX_MEMBER_IMPORT_USER_IDS = 500

/** 비즈니스 회원을 리드로 옮기기. 같은 식별자가 여러 번 와도 한 번만 옮긴다. */
data class AdminSalesLeadMemberImportRequest(
    @Schema(description = "옮길 비즈니스 회원 식별자(users.id). 1~500개")
    @field:Size(min = 1, max = MAX_MEMBER_IMPORT_USER_IDS)
    val userIds: List<Long?>,
) {
    /** 배열 요소의 제약은 Bean Validation으로 선언할 수 없어 여기서 확인한다. */
    fun toUserIds(): List<Long> = userIds.map { id ->
        id?.takeIf { it > 0 } ?: throw InvalidRequestFieldException("userIds", "회원 식별자는 양수여야 합니다.")
    }.distinct()
}
