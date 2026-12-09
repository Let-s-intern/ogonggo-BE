package com.ogonggo.core.salesdeal.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import com.ogonggo.core.salesboardtable.domain.SalesBoardTable
import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/**
 * 딜 표(노션식)의 팀 공용 표 문서다(2026-12-09, LC-3721). 리드·고객사 표 문서([SalesBoardTable])와 모양과 검사가 같다.
 * 운영자가 만든 속성 정의([properties])와 화면만 해석하는 뷰 설정([viewSettings])을 둔다. 속성 값은 딜의 `custom_fields`에 둔다.
 *
 * 리드 표와 속성이 서로 다르므로 행을 따로 둔다. 식별자를 [SINGLETON_ID]로 고정해 한 행만 두고, 처음 저장할 때 만든다.
 * 행이 없으면 빈 문서로 본다. 저장은 통째로 바꾸고 마지막 저장이 이긴다.
 */
@Entity
@Table(name = "sales_deal_table")
class SalesDealTable internal constructor(
    properties: List<SalesBoardTableProperty>,
    viewSettings: Map<String, Any?>,
) : BaseTimeEntity() {

    @Id
    var id: Long = SINGLETON_ID /* 딜 표 문서 식별자 */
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

    /** 문서를 통째로 바꾼다. 규칙은 리드 표 문서와 같다([SalesBoardTable.validate]). */
    fun replace(properties: List<SalesBoardTableProperty>, viewSettings: Map<String, Any?>) {
        SalesBoardTable.validate(properties, viewSettings) { _, reason -> throw IllegalArgumentException(reason) }
        this.properties = SalesBoardTable.trimNames(properties)
        this.viewSettings = viewSettings.toMap()
    }

    /** 딜에 합칠 사용자 속성 값이 이 문서의 속성 정의에 맞는지 본다([SalesBoardTable.validateCustomFieldValues]). */
    fun validateCustomFieldValues(values: Map<String, Any?>, invalid: (field: String, reason: String) -> Nothing) =
        SalesBoardTable.validateCustomFieldValues(properties, values, invalid)

    companion object {
        const val SINGLETON_ID = 1L

        /** 저장한 적이 없을 때의 문서다. 저장하지 않는다. */
        fun empty(): SalesDealTable = SalesDealTable(emptyList(), emptyMap())
    }
}
