package com.ogonggo.core.salesdeal.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesDealErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_DEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "딜을 찾을 수 없습니다."),
    SALES_DEAL_STAGE_IN_USE(HttpStatus.BAD_REQUEST, "쓰는 딜이 있는 단계는 지울 수 없습니다. 그 딜의 단계를 먼저 바꿔 주세요."),
}
