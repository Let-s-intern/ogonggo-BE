package com.ogonggo.core.salesdeal.implement.dto

/**
 * 딜의 고정 칸이다. 만들 때와 고칠 때(지금 값과 합친 뒤) 넣는다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다.
 * [stageId]는 딜 단계 옵션 문서의 단계 id, [managerUserId]는 관리자 회원(users.id)이다.
 */
data class SalesDealFieldsDto(
    val salesLeadId: Long,
    val name: String,
    val stageId: String,
    val managerUserId: Long?,
    val memo: String?,
    val legacyId: String?,
)

/** 딜을 만들 때 넣는 값. 사용자 속성 값은 딜 표 문서로 검사한 뒤 넣으며 `null` 값은 넣지 않는다. */
data class SalesDealAppendDto(
    val fields: SalesDealFieldsDto,
    val customFields: Map<String, Any>,
)
