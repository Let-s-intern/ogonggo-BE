package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.enumeration.EnumField
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContact
import com.ogonggo.core.saleslead.domain.SalesLeadKind
import com.ogonggo.core.saleslead.implement.dto.SalesLeadContactDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadFieldsDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportDto
import com.ogonggo.core.saleslead.implement.dto.SalesLeadImportNoteDto
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.Clock
import java.time.DateTimeException
import java.time.LocalDate
import org.springframework.stereotype.Component

/**
 * 관리자 콘솔이 올린 리드 CSV를 읽어 리드 행으로 바꾼다. 양식은 정해져 있고(열 이름 = 리드 필드) AI로 열을 맞추지 않는다.
 * 컨택일·컨택 기록은 기록 메모로, 다음 액션일·다음 액션은 예정 메모로 옮긴다(2026-12-05, 양식은 그대로).
 * 단계·첫 연락 수단·카테고리·추가 연락수단 열은 그 종류의 지우지 않은 세일즈 옵션 이름으로 찾는다(2026-12-07, LC-3705·LC-3706). 옵션 목록은 부르는 쪽이 넘긴다.
 * 이름을 바꾼 열은 예전 이름(`출처`, `연락 채널`, `연락처`)도 같은 열로 읽는다([COLUMN_ALIASES], 2026-12-07, LC-3706).
 * 추가 연락수단·추가 연락처 열은 한 행에 한 줄로 받는다. 종류가 비고 값만 있으면 `기타`, 종류만 있고 값이 없으면 버린다.
 * 단계·첫 연락 수단의 예전 enum 이름(`COLD_EMAIL` 등)은 받지 않는다. 카테고리는 예전 enum 이름도 받는다([LEGACY_CATEGORY_NAMES]). 구분은 enum 그대로다.
 *
 * 하나라도 잘못되면 [SalesLeadCsvParseResult.errors]에 모든 문제를 담는다. 호출하는 쪽은 오류가 있으면 아무것도 넣지 않는다.
 * 되돌리기가 없어 일부만 들어가는 일을 막기 위해서다.
 */
@Component
class SalesLeadCsvParser(
    private val clock: Clock,
) {

    /**
     * 옵션 맵은 그 종류(단계·첫 연락 수단·추가 연락수단·카테고리)의 지우지 않은 옵션 이름과 식별자다.
     * 단계·첫 연락 수단·카테고리·추가 연락수단 열은 앞뒤 공백을 지운 값이 그 이름 중 하나와 같아야 한다.
     */
    fun parse(
        bytes: ByteArray,
        stageOptionIds: Map<String, Long>,
        sourceOptionIds: Map<String, Long>,
        contactChannelOptionIds: Map<String, Long>,
        categoryOptionIds: Map<String, Long>,
    ): SalesLeadCsvParseResult {
        val records = parseRecords(decode(bytes))
            .dropLastWhile { record -> record.all { it.isBlank() } }
        if (records.isEmpty()) {
            return SalesLeadCsvParseResult.failed("파일이 비어 있습니다.")
        }

        val header = records.first().map { it.trim() }.map { COLUMN_ALIASES[it] ?: it }
        validateHeader(header)?.let { return SalesLeadCsvParseResult.failed(it) }

        // 행 번호는 헤더를 1행으로 센 레코드 순서다. 빈 행도 번호를 차지한다.
        val dataRows = records.drop(1).withIndex()
            .map { (index, cells) -> index + 2 to cells }
            .filterNot { (_, cells) -> cells.all { it.isBlank() } }
        if (dataRows.isEmpty()) {
            return SalesLeadCsvParseResult.failed("헤더 아래에 리드 행이 없습니다.")
        }
        if (dataRows.size > MAX_ROWS) {
            return SalesLeadCsvParseResult.failed("리드 행은 ${MAX_ROWS}행 이하여야 합니다. (지금 ${dataRows.size}행)")
        }

        val today = LocalDate.now(clock)
        val errors = mutableListOf<String>()
        val rows = dataRows.mapNotNull { (rowNumber, cells) ->
            RowReader(rowNumber, header, cells, stageOptionIds, sourceOptionIds, contactChannelOptionIds, categoryOptionIds, errors)
                .read(today)
        }
        return SalesLeadCsvParseResult(rows = if (errors.isEmpty()) rows else emptyList(), errors = errors)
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
        if (COMPANY_NAME !in header) {
            return "필수 열 '$COMPANY_NAME'이 없습니다."
        }
        return null
    }

    /** 행 하나의 칸을 읽는다. 문제는 [errors]에 모으고, 문제가 있으면 null을 돌려준다. */
    private class RowReader(
        private val rowNumber: Int,
        private val header: List<String>,
        private val cells: List<String>,
        private val stageOptionIds: Map<String, Long>,
        private val sourceOptionIds: Map<String, Long>,
        private val contactChannelOptionIds: Map<String, Long>,
        private val categoryOptionIds: Map<String, Long>,
        private val errors: MutableList<String>,
    ) {
        private var failed = false

        fun read(today: LocalDate): SalesLeadImportDto? {
            if (cells.size > header.size && cells.drop(header.size).any { it.isNotBlank() }) {
                fail(null, "헤더보다 칸이 많습니다.")
            }

            val companyName = if (raw(COMPANY_NAME) == null) {
                fail(COMPANY_NAME, "비어 있습니다.")
                null
            } else {
                text(COMPANY_NAME, SalesLead.MAX_COMPANY_NAME_LENGTH)
            }
            val name = text(NAME, SalesLead.MAX_NAME_LENGTH)
            val title = text(TITLE, SalesLead.MAX_TITLE_LENGTH)
            val contact = contact()
            val fields = SalesLeadFieldsDto(
                companyName = companyName.orEmpty(),
                name = name,
                title = title,
                email = text(EMAIL, SalesLead.MAX_EMAIL_LENGTH),
                phone = text(PHONE, SalesLead.MAX_PHONE_LENGTH),
                sourceOptionId = optionId(SOURCE, sourceOptionIds),
                categoryOptionId = categoryOptionId(),
                websiteUrl = text(WEBSITE, SalesLead.MAX_WEBSITE_URL_LENGTH),
                businessNumber = text(BUSINESS_NUMBER, SalesLead.MAX_BUSINESS_NUMBER_LENGTH),
                managerUserId = null,
                memo = null,
            )
            // 비면 null이고 새로 만들 때 리드, 덮어쓸 때 그대로다.
            val kind = enumValue<SalesLeadKind>(KIND)
            // 비면 null이고 넣을 때 고정 첫 단계(시작 전)가 된다.
            val stageOptionId = optionId(STAGE, stageOptionIds)
            // 컨택일만 있고 기록이 없으면 남길 것이 없어 날짜는 버린다.
            val contactedDate = date(CONTACTED_DATE)
            val record = text(ACTIVITY, MAX_TEXT_LENGTH)?.let { SalesLeadImportNoteDto(contactedDate ?: today, it) }
            // 다음 액션일이 있으면 예정 메모로 옮기고, 날짜 없이 내용만 있으면 메모 끝에 붙인다.
            val nextActionDate = date(NEXT_ACTION_DATE)
            val nextAction = text(NEXT_ACTION, MAX_TEXT_LENGTH)
            val scheduled = nextActionDate?.let { SalesLeadImportNoteDto(it, nextAction ?: DEFAULT_NEXT_ACTION) }
            val memo = listOfNotNull(
                text(MEMO, MAX_TEXT_LENGTH),
                nextAction?.takeIf { nextActionDate == null }?.let { "$NEXT_ACTION: $it" },
            ).joinToString("\n").takeIf { it.isNotEmpty() }

            return if (failed) null else SalesLeadImportDto(rowNumber, fields.copy(memo = memo), contact, kind, stageOptionId, record, scheduled)
        }

        private fun raw(column: String): String? {
            val index = header.indexOf(column)
            if (index < 0) return null
            return cells.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
        }

        private fun text(column: String, maxLength: Int): String? {
            val value = raw(column) ?: return null
            if (value.length > maxLength) {
                fail(column, "${maxLength}자 이하여야 합니다.")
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

        /** 카테고리 옵션 이름으로 찾는다. 예전 enum 이름(`EDUCATION_PLATFORM`, `ETC`)은 그때의 화면 이름으로 바꿔 찾는다. */
        private fun categoryOptionId(): Long? {
            val value = raw(CATEGORY) ?: return null
            val name = LEGACY_CATEGORY_NAMES[value.uppercase()] ?: value
            return categoryOptionIds[name] ?: run {
                fail(CATEGORY, "'$value'은(는) 없는 ${CATEGORY}입니다. (${categoryOptionIds.keys.joinToString(", ")})")
                null
            }
        }

        /** 추가 연락처 값이 있을 때만 한 줄을 만든다. 종류가 비면 `기타` 옵션이다. */
        private fun contact(): SalesLeadContactDto? {
            val value = text(CONTACT, SalesLeadContact.MAX_VALUE_LENGTH)
            if (value == null) return null
            val channelOptionId = if (raw(CONTACT_CHANNEL) == null) {
                contactChannelOptionIds[DEFAULT_CONTACT_CHANNEL] ?: run {
                    fail(CONTACT_CHANNEL, "비어 있고 '$DEFAULT_CONTACT_CHANNEL' 옵션이 없습니다.")
                    null
                }
            } else {
                optionId(CONTACT_CHANNEL, contactChannelOptionIds)
            }
            return channelOptionId?.let { SalesLeadContactDto(it, value) }
        }

        /** 옵션 이름으로 찾는다. 비면 null이고, 없는 이름이면 고를 수 있는 이름을 담아 행 오류로 남긴다. */
        private fun optionId(column: String, optionIds: Map<String, Long>): Long? {
            val value = raw(column) ?: return null
            return optionIds[value] ?: run {
                fail(column, "'$value'은(는) 없는 ${column}입니다. (${optionIds.keys.joinToString(", ")})")
                null
            }
        }

        private fun date(column: String): LocalDate? {
            val value = raw(column) ?: return null
            val match = DATE_PATTERN.matchEntire(value)
            val parsed = match?.let {
                val (year, month, day) = it.destructured
                try {
                    LocalDate.of(year.toInt(), month.toInt(), day.toInt())
                } catch (_: DateTimeException) {
                    null
                }
            }
            if (parsed == null) fail(column, "'$value'은(는) 날짜가 아닙니다. (예: 2025-11-14)")
            return parsed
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
        const val CONTACT_CHANNEL = "추가 연락수단"
        const val CONTACT = "추가 연락처"
        const val EMAIL = "이메일"
        const val PHONE = "전화"
        const val KIND = "구분"
        const val SOURCE = "첫 연락 수단"
        const val CATEGORY = "카테고리"
        const val WEBSITE = "웹사이트"
        const val BUSINESS_NUMBER = "사업자등록번호"
        const val STAGE = "단계"
        const val NEXT_ACTION_DATE = "다음 액션일"
        const val NEXT_ACTION = "다음 액션"
        const val MEMO = "메모"
        const val CONTACTED_DATE = "컨택일"
        const val ACTIVITY = "컨택 기록"

        /** 예전 양식의 열 이름 → 지금 열 이름. 이름을 바꾼 열의 옛 파일도 그대로 올라가게 한다. */
        val COLUMN_ALIASES: Map<String, String> = mapOf("출처" to SOURCE, "연락 채널" to CONTACT_CHANNEL, "연락처" to CONTACT)

        /** 카테고리가 코드 enum 이던 때(2026-12-07 LC-3706 전)의 이름과 화면 이름. 옛 파일도 그대로 올라가게 한다. */
        val LEGACY_CATEGORY_NAMES: Map<String, String> = mapOf("EDUCATION_PLATFORM" to "교육 플랫폼", "ETC" to "기타")

        /** 추가 연락처만 있고 종류가 빈 행에 쓰는 추가 연락수단 옵션 이름. */
        const val DEFAULT_CONTACT_CHANNEL = "기타"

        /** 다음 액션일만 있고 내용이 없을 때의 예정 메모 내용. */
        const val DEFAULT_NEXT_ACTION = "다음 액션"

        /** 양식의 열. 순서는 자유이고 없는 열은 빈 값이라, 이메일·전화·구분 열이 없는 옛 양식도 읽는다. */
        val COLUMNS: List<String> = listOf(
            COMPANY_NAME, NAME, TITLE, CONTACT_CHANNEL, CONTACT, EMAIL, PHONE, SOURCE, CATEGORY, WEBSITE, BUSINESS_NUMBER,
            KIND, STAGE, NEXT_ACTION_DATE, NEXT_ACTION, MEMO, CONTACTED_DATE, ACTIVITY,
        )

        /** 엑셀이 저장하며 구분자를 바꾸는 일이 있어 `-`, `.`, `/`를 모두 받는다. 두 자리 연도는 받지 않는다. */
        private val DATE_PATTERN = Regex("""(\d{4})[-./](\d{1,2})[-./](\d{1,2})\.?""")

        /** 한국어 엑셀이 CSV를 저장하는 기본 인코딩. EUC-KR을 포함한다. */
        private val MS949: Charset = Charset.forName("MS949")

        /** UTF-8(BOM 포함)로 읽어 보고, UTF-8이 아니면 엑셀 기본 저장인 MS949로 읽는다. */
        internal fun decode(bytes: ByteArray): String {
            val utf8 = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val text = try {
                utf8.decode(ByteBuffer.wrap(bytes)).toString()
            } catch (_: CharacterCodingException) {
                String(bytes, MS949)
            }
            return text.removePrefix("﻿")
        }

        /** RFC 4180 CSV를 레코드로 나눈다. 큰따옴표 안의 쉼표·줄바꿈과 `""` 이스케이프를 처리한다. */
        internal fun parseRecords(text: String): List<List<String>> {
            val records = mutableListOf<List<String>>()
            var record = mutableListOf<String>()
            val cell = StringBuilder()
            var quoted = false
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (quoted) {
                    when {
                        c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                        c == '"' -> quoted = false
                        else -> cell.append(c)
                    }
                } else {
                    when (c) {
                        '"' -> quoted = true
                        ',' -> { record += cell.toString(); cell.clear() }
                        '\r' -> Unit
                        '\n' -> { record += cell.toString(); cell.clear(); records += record; record = mutableListOf() }
                        else -> cell.append(c)
                    }
                }
                i++
            }
            if (cell.isNotEmpty() || record.isNotEmpty()) {
                record += cell.toString()
                records += record
            }
            return records
        }
    }
}

data class SalesLeadCsvParseResult(
    /** 오류가 하나라도 있으면 비어 있다. */
    val rows: List<SalesLeadImportDto>,
    /** 사람이 읽는 문제 설명. `3행 단계: ...`처럼 행 번호와 열을 담는다. */
    val errors: List<String>,
) {
    companion object {
        fun failed(reason: String): SalesLeadCsvParseResult = SalesLeadCsvParseResult(emptyList(), listOf(reason))
    }
}
