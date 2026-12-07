package com.ogonggo.adminapi.saleslead.business

import com.ogonggo.core.enumeration.EnumField

/**
 * CSV 가져오기에서 이미 있는 같은 사람([com.ogonggo.core.saleslead.domain.SalesLeadPersonKey]) 행을 어떻게 할지다(2026-12-07, LC-3707).
 * 파일 안에서 서로 같은 사람인 행은 정책과 상관없이 앞 행만 쓴다.
 */
enum class AdminSalesLeadCsvDuplicatePolicy(
    override val code: Int,
    override val desc: String,
) : EnumField {
    /** 기존 행을 두고 파일 행을 건너뛴다. 기본값이다. */
    SKIP(1, "기존 유지"),

    /** 파일에서 값이 있는 칸만 기존 행에 덮어쓴다. */
    OVERWRITE(2, "파일 값으로 덮어쓰기"),

    /** 같은 사람이 있어도 새 행을 만든다. */
    CREATE(3, "그래도 새로 추가"),
}
