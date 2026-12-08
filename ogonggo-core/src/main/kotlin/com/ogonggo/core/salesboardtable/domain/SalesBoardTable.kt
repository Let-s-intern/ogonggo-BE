package com.ogonggo.core.salesboardtable.domain

import com.fasterxml.jackson.databind.ObjectMapper
import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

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
        this.properties = properties.map { property ->
            property.copy(
                name = property.name.trim(),
                options = property.options.map { it.copy(name = it.name.trim()) },
            )
        }
        this.viewSettings = viewSettings.toMap()
    }

    companion object {
        /** 하나뿐인 표 문서 행의 식별자다. */
        const val SINGLETON_ID = 1L

        const val MAX_PROPERTY_COUNT = 50
        const val MAX_PROPERTY_NAME_LENGTH = 50
        const val MAX_OPTION_COUNT = 100
        const val MAX_OPTION_NAME_LENGTH = 30

        /** 뷰 설정을 JSON으로 직렬화한 크기(UTF-8 바이트)의 상한. 64KB. */
        const val MAX_VIEW_SETTINGS_BYTES = 64 * 1024

        /** 속성 id: `c_`로 시작하는 42자 이하의 영문·숫자·`_`·`-`. */
        val PROPERTY_ID_PATTERN = Regex("^c_[A-Za-z0-9_-]{0,40}$")

        /** 선택지 id: `o_`로 시작하는 42자 이하의 영문·숫자·`_`·`-`. */
        val OPTION_ID_PATTERN = Regex("^o_[A-Za-z0-9_-]{0,40}$")

        private val VIEW_SETTINGS_MAPPER = ObjectMapper()

        /** 저장한 적이 없을 때의 문서다. 속성도 뷰 설정도 비어 있다. 저장하지 않는다. */
        fun empty(): SalesBoardTable = SalesBoardTable(emptyList(), emptyMap())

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
