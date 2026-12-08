package com.ogonggo.core.salesboardtable.domain

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * 세일즈 보드 목록 표에서 운영자가 만든 속성(컬럼) 하나다. 리드·고객사 행의 사용자 속성 값은 [id]를 키로 저장한다.
 * [id]는 화면이 정하고 `c_`로 시작해 기본 컬럼 키와 겹치지 않는다.
 *
 * `sales_board_table.properties` JSON 칸에 목록으로 저장한다. Hibernate가 Jackson으로 읽으므로
 * Kotlin 모듈이 없는 환경에서도 만들 수 있게 생성자를 직접 알려 준다. 규칙은 [SalesBoardTable.validate]가 본다.
 */
data class SalesBoardTableProperty @JsonCreator constructor(
    @JsonProperty("id") val id: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("type") val type: SalesBoardTablePropertyType,
    /** 선택·다중 선택의 선택지. 다른 타입에서는 쓰지 않지만, 타입을 바꿨다 되돌려도 남도록 그대로 둔다. */
    @JsonProperty("options") val options: List<SalesBoardTablePropertyOption>,
)

/** 선택·다중 선택 속성의 선택지다. 행에는 이름이 아니라 [id]를 저장해 이름을 바꿔도 값이 남는다. */
data class SalesBoardTablePropertyOption @JsonCreator constructor(
    @JsonProperty("id") val id: String,
    @JsonProperty("name") val name: String,
)
