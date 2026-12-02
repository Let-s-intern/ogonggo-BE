package com.ogonggo.adminapi.customer.implement

import com.ogonggo.adminapi.saleslead.implement.SalesLeadCsvParser
import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.enumeration.EnumField
import org.springframework.stereotype.Component

/**
 * 관리자 콘솔이 올린 고객사 CSV를 읽어 고객사 행으로 바꾼다. 양식은 정해져 있고(열 이름 = 고객사 필드) AI로 열을 맞추지 않는다.
 * 파일을 읽는 규칙(인코딩, 따옴표, 행 번호, 한 행이라도 틀리면 전부 거절)은 리드 CSV와 같고, 그 읽기 코드를 함께 쓴다.
 *
 * 하나라도 잘못되면 [CustomerCsvParseResult.errors]에 모든 문제를 담는다. 호출하는 쪽은 오류가 있으면 아무것도 넣지 않는다.
 * 담당 관리자는 CSV로 받지 않는다.
 */
@Component
class CustomerCsvParser {

    fun parse(bytes: ByteArray): CustomerCsvParseResult {
        val records = SalesLeadCsvParser.parseRecords(SalesLeadCsvParser.decode(bytes))
            .dropLastWhile { record -> record.all { it.isBlank() } }
        if (records.isEmpty()) {
            return CustomerCsvParseResult.failed("파일이 비어 있습니다.")
        }

        val header = records.first().map { it.trim() }
        validateHeader(header)?.let { return CustomerCsvParseResult.failed(it) }

        // 행 번호는 헤더를 1행으로 센 레코드 순서다. 빈 행도 번호를 차지한다.
        val dataRows = records.drop(1).withIndex()
            .map { (index, cells) -> index + 2 to cells }
            .filterNot { (_, cells) -> cells.all { it.isBlank() } }
        if (dataRows.isEmpty()) {
            return CustomerCsvParseResult.failed("헤더 아래에 고객사 행이 없습니다.")
        }
        if (dataRows.size > MAX_ROWS) {
            return CustomerCsvParseResult.failed("고객사 행은 ${MAX_ROWS}행 이하여야 합니다. (지금 ${dataRows.size}행)")
        }

        val errors = mutableListOf<String>()
        val rows = dataRows.mapNotNull { (rowNumber, cells) ->
            RowReader(rowNumber, header, cells, errors).read()
        }
        return CustomerCsvParseResult(rows = if (errors.isEmpty()) rows else emptyList(), errors = errors)
    }

    private fun validateHeader(header: List<String>): String? {
        val unknown = header.filter { it.isNotEmpty() && it !in COLUMNS }
        if (unknown.isNotEmpty()) {
            return "양식에 없는 열이 있습니다: ${unknown.joinToString(", ")}. 사용할 수 있는 열: ${COLUMNS.joinToString(", ")}"
        }
        val duplicated = header.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        if (duplicated.isNotEmpty()) {
            return "같은 열이 두 번 있습니다: ${duplicated.joinToString(", ")}"
        }
        REQUIRED_COLUMNS.firstOrNull { it !in header }?.let { return "필수 열 '$it'이 없습니다." }
        return null
    }

    /** 행 하나의 칸을 읽는다. 문제는 [errors]에 모으고, 문제가 있으면 null을 돌려준다. */
    private class RowReader(
        private val rowNumber: Int,
        private val header: List<String>,
        private val cells: List<String>,
        private val errors: MutableList<String>,
    ) {
        private var failed = false

        fun read(): CustomerFieldsDto? {
            if (cells.size > header.size && cells.drop(header.size).any { it.isNotBlank() }) {
                fail(null, "헤더보다 칸이 많습니다.")
            }

            val fields = CustomerFieldsDto(
                companyName = required(COMPANY_NAME, Customer.MAX_COMPANY_NAME_LENGTH).orEmpty(),
                name = required(NAME, Customer.MAX_NAME_LENGTH),
                title = text(TITLE, Customer.MAX_TITLE_LENGTH),
                email = email(EMAIL),
                phone = text(PHONE, Customer.MAX_PHONE_LENGTH),
                source = enumValue<CustomerSource>(SOURCE),
                category = enumValue<CustomerCategory>(CATEGORY),
                managerUserId = null,
                memo = text(MEMO, MAX_TEXT_LENGTH),
            )
            return if (failed) null else fields
        }

        private fun raw(column: String): String? {
            val index = header.indexOf(column)
            if (index < 0) return null
            return cells.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
        }

        private fun required(column: String, maxLength: Int): String? {
            if (raw(column) == null) {
                fail(column, "비어 있습니다.")
                return null
            }
            return text(column, maxLength)
        }

        private fun text(column: String, maxLength: Int): String? {
            val value = raw(column) ?: return null
            if (value.length > maxLength) {
                fail(column, "${maxLength}자 이하여야 합니다.")
                return null
            }
            return value
        }

        private fun email(column: String): String? {
            val value = text(column, Customer.MAX_EMAIL_LENGTH) ?: return null
            if (CompanyIdentity.normalizeEmail(value) == null) {
                fail(column, "'$value'은(는) 이메일 형식이 아닙니다.")
                return null
            }
            return value
        }

        private inline fun <reified E> enumValue(column: String): E? where E : Enum<E>, E : EnumField {
            val value = raw(column) ?: return null
            val entries = enumValues<E>()
            return entries.firstOrNull { it.desc == value || it.name.equals(value, ignoreCase = true) }
                ?: run {
                    fail(column, "'$value'은(는) 쓸 수 없는 값입니다. (${entries.joinToString(", ") { it.desc }})")
                    null
                }
        }

        private fun fail(column: String?, reason: String) {
            failed = true
            errors += if (column == null) "${rowNumber}행: $reason" else "${rowNumber}행 $column: $reason"
        }
    }

    companion object {
        const val MAX_ROWS = 2000
        const val MAX_TEXT_LENGTH = 10_000

        const val COMPANY_NAME = "회사명"
        const val NAME = "이름"
        const val TITLE = "직함"
        const val EMAIL = "이메일"
        const val PHONE = "전화"
        const val SOURCE = "유입 경로"
        const val CATEGORY = "카테고리"
        const val MEMO = "메모"

        /** 양식의 열. 순서는 자유다. */
        val COLUMNS: List<String> = listOf(COMPANY_NAME, NAME, TITLE, EMAIL, PHONE, SOURCE, CATEGORY, MEMO)

        private val REQUIRED_COLUMNS: List<String> = listOf(COMPANY_NAME, NAME)
    }
}

data class CustomerCsvParseResult(
    /** 오류가 하나라도 있으면 비어 있다. */
    val rows: List<CustomerFieldsDto>,
    /** 사람이 읽는 문제 설명. `3행 이메일: ...`처럼 행 번호와 열을 담는다. */
    val errors: List<String>,
) {
    companion object {
        fun failed(reason: String): CustomerCsvParseResult = CustomerCsvParseResult(emptyList(), listOf(reason))
    }
}
