package com.ogonggo.core.advertisementcontract.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class AdvertisementContractErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    ADVERTISEMENT_CONTRACT_NOT_FOUND(HttpStatus.NOT_FOUND, "광고 계약을 찾을 수 없습니다."),
    ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "계약에 붙인 광고 상품을 찾을 수 없습니다."),
    ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID(HttpStatus.BAD_REQUEST, "게시 시작일은 종료일보다 늦을 수 없습니다."),
    ADVERTISEMENT_CONTRACT_FOLLOWS_REVIEW(HttpStatus.CONFLICT, "비즈니스 공고 계약의 상태는 공고 검수로 바뀝니다. 승인된 뒤에는 승인·진행 중·완료 사이에서만 바꿀 수 있습니다."),
    ADVERTISEMENT_CONTRACT_TARGET_DUPLICATED(HttpStatus.CONFLICT, "이미 이 계약에 연결한 대상입니다."),
    ADVERTISEMENT_CONTRACT_TARGET_FIXED(HttpStatus.CONFLICT, "비즈니스 공고 계약의 공고는 대상에서 뺄 수 없습니다."),
    REPORT_NOT_AVAILABLE(HttpStatus.CONFLICT, "리포트를 볼 수 없는 상품입니다. 기간이 없거나 오공고 화면에 노출하지 않는 상품입니다."),
    REPORT_HIDDEN_BY_ADMIN(HttpStatus.CONFLICT, "운영자가 비즈니스 리포트를 숨긴 상품입니다."),
    REPORT_PERIOD_INVALID(HttpStatus.BAD_REQUEST, "조회 기간이 집계 기간 밖이거나 시작일이 종료일보다 늦습니다."),
    REPORT_AGGREGATION_PERIOD_INVALID(HttpStatus.BAD_REQUEST, "집계 시작일과 종료일은 함께 넣어야 하고, 시작일은 종료일보다 늦을 수 없습니다."),
    BUSINESS_ACCOUNT_NOT_ISSUABLE(HttpStatus.CONFLICT, "비회원이 광고 신청 폼으로 낸 계약에만 비즈니스 계정을 발급할 수 있습니다."),
    BUSINESS_ACCOUNT_MEMBER_NOT_ACTIVE(HttpStatus.CONFLICT, "신청 이메일로 가입한 비즈니스 회원이 정지·탈퇴 상태라 연결할 수 없습니다."),
}
