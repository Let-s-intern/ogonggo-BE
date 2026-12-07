package com.ogonggo.core.salesoption.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesOptionErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_OPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "세일즈 옵션을 찾을 수 없습니다."),
    SALES_OPTION_NAME_DUPLICATED(HttpStatus.CONFLICT, "같은 종류에 같은 이름의 옵션이 있습니다."),
    SALES_OPTION_IN_USE(HttpStatus.CONFLICT, "쓰고 있는 카드나 메모가 있어 지울 수 없습니다."),
    SALES_OPTION_FIXED_FIRST(HttpStatus.BAD_REQUEST, "시작 단계는 지우거나 옮길 수 없습니다."),
    SALES_OPTION_ORDER_MISMATCH(HttpStatus.BAD_REQUEST, "순서를 바꿀 때는 그 종류의 옵션을 모두 한 번씩 보내야 합니다."),
    SALES_OPTION_UNAVAILABLE(HttpStatus.BAD_REQUEST, "고를 수 없는 옵션입니다."),
}
