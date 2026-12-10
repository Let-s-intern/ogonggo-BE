package com.ogonggo.core.salesdeal.domain

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty
import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/**
 * 딜 단계 선택지 문서다(2026-12-09, LC-3721). 운영자가 단계를 더하고 이름을 바꾸고 지우며, 목록 전체를 통째로 바꾼다.
 * 순서가 곧 보이는 순서이고 맨 앞 단계가 새 딜의 기본 단계다. 딜은 단계 [SalesDealStage.id] 글자를 가진다.
 *
 * 단계 id는 화면이 정한다. 리드 단계(`sales_option`)와 달리 목록을 한 번에 바꾸는 화면이라 한 행의 JSON 칸으로 둔다.
 * 식별자를 [SINGLETON_ID]로 고정해 한 행만 두며, 행이 없으면 시작 값([defaultStages])으로 본다. 운영 DB에는 시작 값 SQL이 행을 넣는다.
 * 쓰는 딜이 있는 단계를 빼는 것은 딜을 아는 쪽([com.ogonggo.core.salesdeal.implement.SalesDealOptionManager])이 막는다.
 */
@Entity
@Table(name = "sales_deal_option")
class SalesDealOption internal constructor(
    stages: List<SalesDealStage>,
) : BaseTimeEntity() {

    @Id
    var id: Long = SINGLETON_ID /* 딜 단계 문서 식별자 */
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stages", nullable = false)
    var stages: List<SalesDealStage> = emptyList() /* 단계 선택지. 보이는 순서대로 */
        protected set

    init {
        replace(stages)
    }

    /** 단계 목록을 통째로 바꾼다. 이름은 앞뒤 공백을 지워 저장한다. 규칙을 어기면 호출한 쪽이 먼저 [validate]로 걸렀어야 한다. */
    fun replace(stages: List<SalesDealStage>) {
        validate(stages) { _, reason -> throw IllegalArgumentException(reason) }
        this.stages = stages.map { it.copy(name = it.name.trim()) }
    }

    companion object {
        const val SINGLETON_ID = 1L
        const val MAX_STAGE_COUNT = 50
        const val MAX_STAGE_NAME_LENGTH = 30

        /** 처음 단계. 옛 세일즈 대시보드의 딜 단계 8개이고 id도 그때 값이다. Drop·Fail만 미결제 금액에서 뺀다. */
        fun defaultStages(): List<SalesDealStage> = listOf(
            SalesDealStage("NOT_STARTED", "시작 전", false),
            SalesDealStage("DISCUSSING", "논의 진행 중", false),
            SalesDealStage("IN_PROGRESS", "사업 진행 중", false),
            SalesDealStage("AD_DONE", "광고 완료", false),
            SalesDealStage("REPORT_DONE", "보고 완료", false),
            SalesDealStage("DONE", "완료", false),
            SalesDealStage("DROP", "Drop", true),
            SalesDealStage("FAIL", "Fail", true),
        )

        /** 저장한 적이 없을 때의 문서다. 시작 값을 가진다. 저장하지 않는다. */
        fun initial(): SalesDealOption = SalesDealOption(defaultStages())

        /**
         * 저장할 단계 목록이 규칙에 맞는지 본다. 처음 어긴 규칙을 [invalid]에 칸 이름(`stages[0].name` 모양)과 이유로 넘긴다.
         * 비울 수 없고, id는 1~40자로 겹치지 않으며, 이름은 앞뒤 공백을 지운 1~30자로 겹치지 않는다.
         */
        fun validate(stages: List<SalesDealStage>, invalid: (field: String, reason: String) -> Nothing) {
            if (stages.isEmpty()) invalid("stages", "비울 수 없습니다.")
            if (stages.size > MAX_STAGE_COUNT) invalid("stages", "단계는 ${MAX_STAGE_COUNT}개 이하여야 합니다.")
            val ids = mutableSetOf<String>()
            val names = mutableSetOf<String>()
            stages.forEachIndexed { index, stage ->
                val field = "stages[$index]"
                if (stage.id.isEmpty() || stage.id.length > SalesDeal.MAX_STAGE_ID_LENGTH) {
                    invalid("$field.id", "1~${SalesDeal.MAX_STAGE_ID_LENGTH}자 글자여야 합니다.")
                }
                val name = stage.name.trim()
                if (name.isEmpty() || name.length > MAX_STAGE_NAME_LENGTH) {
                    invalid("$field.name", "1~${MAX_STAGE_NAME_LENGTH}자여야 합니다.")
                }
                if (!ids.add(stage.id)) invalid("$field.id", "겹치는 id 입니다.")
                if (!names.add(name)) invalid("$field.name", "같은 이름이 이미 있습니다.")
            }
        }
    }
}

/**
 * 딜 단계 선택지 하나다. [excludeFromUnpaid]는 미결제 금액에서 뺄지(Drop·Fail처럼 매출이 되지 않을 딜)다.
 * `sales_deal_option.stages` JSON 칸에 목록으로 저장한다. Hibernate가 Jackson으로 읽으므로 생성자를 직접 알려 준다.
 */
data class SalesDealStage @JsonCreator constructor(
    @JsonProperty("id") val id: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("excludeFromUnpaid") val excludeFromUnpaid: Boolean,
)
