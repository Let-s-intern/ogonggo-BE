package com.ogonggo.core.salestimelinenote.error

import com.ogonggo.core.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesTimelineNoteErrorCode(
    override val httpStatus: HttpStatus,
    override val message: String,
) : ErrorCode {
    SALES_TIMELINE_NOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "타임라인 메모를 찾을 수 없습니다."),
}
