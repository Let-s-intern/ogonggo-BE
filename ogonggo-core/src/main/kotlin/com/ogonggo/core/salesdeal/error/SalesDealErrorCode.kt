package com.ogonggo.core.salesdeal.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesDealErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_DEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "딜을 찾을 수 없습니다."),
    SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED(HttpStatus.CONFLICT, "이미 광고 계약이 연결된 딜입니다. 연결을 먼저 해제해 주세요."),
    ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL(HttpStatus.CONFLICT, "다른 딜에 연결된 광고 계약입니다."),
    SALES_DEAL_STAGE_IN_USE(HttpStatus.BAD_REQUEST, "쓰는 딜이 있는 단계는 지울 수 없습니다. 그 딜의 단계를 먼저 바꿔 주세요."),
}
