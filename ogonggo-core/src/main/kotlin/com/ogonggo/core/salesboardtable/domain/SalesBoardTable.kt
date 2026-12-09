package com.ogonggo.core.salesboardtable.domain

import com.fasterxml.jackson.databind.ObjectMapper
import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * 세일즈 보드 목록 표(노션식)의 팀 공용 표 문서다(2026-12-08, LC-3712). 운영자가 만든 속성 정의([properties])와
 * 팀이 함께 보는 뷰 설정([viewSettings]: 컬럼 순서·숨김·정렬·필터·폭)을 둔다. 운영자마다 다른 뷰는 없다.
 *
 * 속성 정의는 리드·고객사 행의 사용자 속성 값을 검사하는 데 쓰므로 타입을 둔다. 뷰 설정은 화면만 해석하므로
 * 모양을 정하지 않고 JSON 객체 그대로 두며 크기만 본다. FE가 뷰 모양을 바꿀 때마다 서버를 배포하지 않게 하려는 것이다.
 *
 * 식별자를 [SINGLETON_ID]로 고정해 한 행만 둔다. 처음 저장할 때 만들고, 행이 없으면 빈 문서로 본다.
 * 저장은 통째로 바꾸고 마지막 저장이 이긴다. 지우는 경로가 없어 삭제 일시를 두지 않는다.
 */
@Entity
@Table(name = "sales_board_table")
class SalesBoardTable internal constructor(
    properties: List<SalesBoardTableProperty>,
    viewSettings: Map<String, Any?>,
) : BaseTimeEntity() {

    @Id
    var id: Long = SINGLETON_ID /* 표 문서 식별자 */
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", nullable = false)
    var properties: List<SalesBoardTableProperty> = emptyList() /* 운영자가 만든 속성 정의. 화면 순서대로 */
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "view_settings", nullable = false)
    var viewSettings: Map<String, Any?> = emptyMap() /* 팀 공용 뷰 설정. 화면만 해석한다 */
        protected set

    init {
        replace(properties, viewSettings)
    }

    /** 문서를 통째로 바꾼다. 이름은 앞뒤 공백을 지워 저장한다. 규칙을 어기면 호출한 쪽이 먼저 [validate]로 걸렀어야 한다. */
    fun replace(properties: List<SalesBoardTableProperty>, viewSettings: Map<String, Any?>) {
        validate(properties, viewSettings) { _, reason -> throw IllegalArgumentException(reason) }
        this.properties = trimNames(properties)
        this.viewSettings = viewSettings.toMap()
    }

    /**
     * 리드·고객사 행에 합칠 사용자 속성 값이 이 문서의 속성 정의에 맞는지 본다. 처음 어긴 값을 [invalid]에
     * 칸 이름(`values.c_priority` 모양)과 이유로 넘긴다.
     *
     * `null`은 그 키를 지우는 것이라 정의에 없는 키여도 받는다. 속성을 지우거나 타입을 바꿔도 행에 남은 값은
     * 서버가 지우지 않으므로, 남은 값을 화면이 지울 수 있게 하려는 것이다.
     */
    fun validateCustomFieldValues(values: Map<String, Any?>, invalid: (field: String, reason: String) -> Nothing) =
        validateCustomFieldValues(properties, values, invalid)

    companion object {
        /** 하나뿐인 표 문서 행의 식별자다. */
        const val SINGLETON_ID = 1L

        const val MAX_PROPERTY_COUNT = 50
        const val MAX_PROPERTY_NAME_LENGTH = 50
        const val MAX_OPTION_COUNT = 100
        const val MAX_OPTION_NAME_LENGTH = 30

        const val MAX_TEXT_VALUE_LENGTH = 2000
        const val MAX_URL_VALUE_LENGTH = 2048
        const val MAX_MULTI_SELECT_VALUE_COUNT = 50

        /** 뷰 설정을 JSON으로 직렬화한 크기(UTF-8 바이트)의 상한. 64KB. */
        const val MAX_VIEW_SETTINGS_BYTES = 64 * 1024

        /** 속성 id: `c_`로 시작하는 42자 이하의 영문·숫자·`_`·`-`. 요청 검증(`@Pattern`)도 이 값을 쓴다. */
        const val PROPERTY_ID_REGEXP = "^c_[A-Za-z0-9_-]{0,40}$"

        /** 선택지 id: `o_`로 시작하는 42자 이하의 영문·숫자·`_`·`-`. 요청 검증(`@Pattern`)도 이 값을 쓴다. */
        const val OPTION_ID_REGEXP = "^o_[A-Za-z0-9_-]{0,40}$"

        private val PROPERTY_ID_PATTERN = Regex(PROPERTY_ID_REGEXP)
        private val OPTION_ID_PATTERN = Regex(OPTION_ID_REGEXP)

        private val VIEW_SETTINGS_MAPPER = ObjectMapper()

        /** 저장한 적이 없을 때의 문서다. 속성도 뷰 설정도 비어 있다. 저장하지 않는다. */
        fun empty(): SalesBoardTable = SalesBoardTable(emptyList(), emptyMap())

        /** 속성·선택지 이름의 앞뒤 공백을 지운다. 저장하는 값이다. 딜 표 문서(LC-3721)도 같은 규칙으로 저장한다. */
        fun trimNames(properties: List<SalesBoardTableProperty>): List<SalesBoardTableProperty> =
            properties.map { property ->
                property.copy(
                    name = property.name.trim(),
                    options = property.options.map { it.copy(name = it.name.trim()) },
                )
            }

        /**
         * 행에 합칠 사용자 속성 값이 [properties] 정의에 맞는지 본다. 처음 어긴 값을 [invalid]에 칸 이름(`values.c_priority` 모양)과
         * 이유로 넘긴다. `null`은 그 키를 지우는 것이라 정의에 없는 키여도 받는다. 딜 표 문서(LC-3721)도 같은 규칙을 쓴다.
         */
        fun validateCustomFieldValues(
            properties: List<SalesBoardTableProperty>,
            values: Map<String, Any?>,
            invalid: (field: String, reason: String) -> Nothing,
        ) {
            val propertiesById = properties.associateBy { it.id }
            values.forEach { (key, value) ->
                if (value == null) return@forEach
                val field = "values.$key"
                val property = propertiesById[key] ?: invalid(field, "표 문서에 없는 속성입니다.")
                if (!property.accepts(value)) {
                    invalid(field, "${property.type.desc} 속성에 맞지 않는 값입니다. ${property.type.valueRule()}")
                }
            }
        }

        /**
         * 저장할 문서가 규칙에 맞는지 본다. 처음 어긴 규칙을 [invalid]에 칸 이름(`properties[0].name` 모양)과 이유로 넘긴다.
         * 요청 필드 검증 오류라 응답 형식을 정하는 API가 [invalid]로 예외를 정한다.
         */
        fun validate(
            properties: List<SalesBoardTableProperty>,
            viewSettings: Map<String, Any?>,
            invalid: (field: String, reason: String) -> Nothing,
        ) {
            if (properties.size > MAX_PROPERTY_COUNT) {
                invalid("properties", "속성은 ${MAX_PROPERTY_COUNT}개 이하여야 합니다.")
            }
            val propertyIds = mutableSetOf<String>()
            properties.forEachIndexed { index, property ->
                val field = "properties[$index]"
                if (!PROPERTY_ID_PATTERN.matches(property.id)) {
                    invalid("$field.id", "속성 id는 c_로 시작하는 42자 이하의 영문·숫자·_·-여야 합니다.")
                }
                if (!propertyIds.add(property.id)) {
                    invalid("$field.id", "속성 id ${property.id}가 겹칩니다.")
                }
                if (property.name.trim().length !in 1..MAX_PROPERTY_NAME_LENGTH) {
                    invalid("$field.name", "속성 이름은 앞뒤 공백을 빼고 1자 이상 ${MAX_PROPERTY_NAME_LENGTH}자 이하여야 합니다.")
                }
                validateOptions(field, property.options, invalid)
            }
            if (VIEW_SETTINGS_MAPPER.writeValueAsBytes(viewSettings).size > MAX_VIEW_SETTINGS_BYTES) {
                invalid("view", "뷰 설정은 JSON으로 ${MAX_VIEW_SETTINGS_BYTES}바이트 이하여야 합니다.")
            }
        }

        private fun validateOptions(
            propertyField: String,
            options: List<SalesBoardTablePropertyOption>,
            invalid: (field: String, reason: String) -> Nothing,
        ) {
            if (options.size > MAX_OPTION_COUNT) {
                invalid("$propertyField.options", "선택지는 ${MAX_OPTION_COUNT}개 이하여야 합니다.")
            }
            val optionIds = mutableSetOf<String>()
            val optionNames = mutableSetOf<String>()
            options.forEachIndexed { index, option ->
                val field = "$propertyField.options[$index]"
                if (!OPTION_ID_PATTERN.matches(option.id)) {
                    invalid("$field.id", "선택지 id는 o_로 시작하는 42자 이하의 영문·숫자·_·-여야 합니다.")
                }
                if (!optionIds.add(option.id)) {
                    invalid("$field.id", "선택지 id ${option.id}가 겹칩니다.")
                }
                val name = option.name.trim()
                if (name.length !in 1..MAX_OPTION_NAME_LENGTH) {
                    invalid("$field.name", "선택지 이름은 앞뒤 공백을 빼고 1자 이상 ${MAX_OPTION_NAME_LENGTH}자 이하여야 합니다.")
                }
                if (!optionNames.add(name)) {
                    invalid("$field.name", "선택지 이름 ${name}이(가) 겹칩니다.")
                }
            }
        }
    }
}

/** 속성 타입에 맞는 값인지. 값은 JSON에서 읽은 그대로(글자, 수, 참·거짓, 목록)다. */
private fun SalesBoardTableProperty.accepts(value: Any): Boolean = when (type) {
    SalesBoardTablePropertyType.TEXT -> value is String && value.length <= SalesBoardTable.MAX_TEXT_VALUE_LENGTH
    SalesBoardTablePropertyType.URL -> value is String && value.length <= SalesBoardTable.MAX_URL_VALUE_LENGTH
    SalesBoardTablePropertyType.NUMBER -> value is Number && value.isFiniteNumber()
    SalesBoardTablePropertyType.DATE -> value is String && value.isDate()
    SalesBoardTablePropertyType.SELECT -> value is String && options.any { it.id == value }
    SalesBoardTablePropertyType.MULTI_SELECT -> value is List<*> &&
        value.size <= SalesBoardTable.MAX_MULTI_SELECT_VALUE_COUNT &&
        value.toSet().size == value.size &&
        value.all { selected -> selected is String && options.any { it.id == selected } }
    SalesBoardTablePropertyType.CHECKBOX -> value is Boolean
}

private fun SalesBoardTablePropertyType.valueRule(): String = when (this) {
    SalesBoardTablePropertyType.TEXT -> "${SalesBoardTable.MAX_TEXT_VALUE_LENGTH}자 이하의 글자여야 합니다."
    SalesBoardTablePropertyType.URL -> "${SalesBoardTable.MAX_URL_VALUE_LENGTH}자 이하의 글자여야 합니다."
    SalesBoardTablePropertyType.NUMBER -> "유한한 수여야 합니다."
    SalesBoardTablePropertyType.DATE -> "YYYY-MM-DD 날짜여야 합니다."
    SalesBoardTablePropertyType.SELECT -> "그 속성 선택지의 id 하나여야 합니다."
    SalesBoardTablePropertyType.MULTI_SELECT ->
        "그 속성 선택지 id 의 겹치지 않는 목록(${SalesBoardTable.MAX_MULTI_SELECT_VALUE_COUNT}개 이하)이어야 합니다."
    SalesBoardTablePropertyType.CHECKBOX -> "참·거짓이어야 합니다."
}

private fun Number.isFiniteNumber(): Boolean = when (this) {
    is Double -> isFinite()
    is Float -> isFinite()
    else -> true
}

private val DATE_VALUE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")

private fun String.isDate(): Boolean {
    if (!DATE_VALUE_PATTERN.matches(this)) return false
    return try {
        LocalDate.parse(this)
        true
    } catch (_: DateTimeParseException) {
        false
    }
}
