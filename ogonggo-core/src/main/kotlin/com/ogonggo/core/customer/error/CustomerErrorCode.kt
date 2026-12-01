package com.ogonggo.core.customer.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class CustomerErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    CUSTOMER_NOT_FOUND(HttpStatus.NOT_FOUND, "고객사를 찾을 수 없습니다."),
}
