package com.ogonggo.core.salesdeal.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesDealErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_DEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "딜을 찾을 수 없습니다."),
}
