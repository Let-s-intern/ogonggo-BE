package com.ogonggo.core.saleslead.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesLeadErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_LEAD_NOT_FOUND(HttpStatus.NOT_FOUND, "리드를 찾을 수 없습니다."),
    SALES_LEAD_ACTIVITY_NOT_FOUND(HttpStatus.NOT_FOUND, "컨택 기록을 찾을 수 없습니다."),
}
