package com.ogonggo.adminapi.salesoption.business

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin-sales-option-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
class AdminSalesOptionServicePersistenceTest @Autowired constructor(
    private val service: AdminSalesOptionService,
    private val jdbcTemplate: JdbcTemplate,
) {

    @BeforeEach
    fun clean() {
        jdbcTemplate.update("delete from sales_option")
    }

    @Test
    fun `목록은 kind를 주면 그 종류만, 빼면 종류 정의 순서와 정렬 순서로 모두 준다`() {
        // given
        service.createSalesOption(SalesOptionKind.CONTACT_CHANNEL, "이메일")
        service.createSalesOption(SalesOptionKind.SOURCE, "콜드 메일")
        insertFixedFirstStage()
        service.createSalesOption(SalesOptionKind.STAGE, "컨택")
        service.createSalesOption(SalesOptionKind.SOURCE, "콜드콜")

        // when
        val all = service.getSalesOptions(kind = null)
        val sources = service.getSalesOptions(SalesOptionKind.SOURCE)

        // then
        assertEquals(listOf("시작 전", "컨택", "콜드 메일", "콜드콜", "이메일"), all.map { it.name })
        assertEquals(listOf(true, false, false, false, false), all.map { it.fixedFirst })
        assertEquals(listOf(0L), all.map { it.usageCount }.distinct())
        assertEquals(listOf("콜드 메일", "콜드콜"), sources.map { it.name })
        assertEquals(listOf(0, 1), sources.map { it.sortOrder })
    }

    @Test
    fun `추가한 옵션은 앞뒤 공백을 지운 이름으로 그 종류의 맨 뒤에 붙는다`() {
        // given
        insertFixedFirstStage()

        // when
        val created = service.createSalesOption(SalesOptionKind.STAGE, " 계약 진행 ")

        // then
        assertEquals("계약 진행", created.name)
        assertEquals(SalesOptionKind.STAGE, created.kind)
        assertEquals(1, created.sortOrder)
        assertEquals(0L, created.usageCount)
        assertEquals(listOf("시작 전", "계약 진행"), service.getSalesOptions(SalesOptionKind.STAGE).map { it.name })
    }

    @Test
    fun `이름 수정은 같은 종류의 다른 옵션 이름과 겹치면 막고 고정 첫 단계도 이름은 바꿀 수 있다`() {
        // given
        val fixedFirstId = insertFixedFirstStage()
        service.createSalesOption(SalesOptionKind.STAGE, "컨택")
        val response = service.createSalesOption(SalesOptionKind.STAGE, "응답")

        // when
        val duplicated = assertThrows(ConflictException::class.java) { service.renameSalesOption(response.id, "컨택") }
        val renamed = service.renameSalesOption(fixedFirstId, "발굴")

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NAME_DUPLICATED, duplicated.errorCode)
        assertEquals("발굴", renamed.name)
        assertEquals(true, renamed.fixedFirst)
        assertEquals(listOf("발굴", "컨택", "응답"), service.getSalesOptions(SalesOptionKind.STAGE).map { it.name })
    }

    @Test
    fun `순서 변경은 그 종류를 새 순서로 돌려주고 지운 옵션이 섞이면 찾을 수 없다`() {
        // given
        val a = service.createSalesOption(SalesOptionKind.SOURCE, "A")
        val b = service.createSalesOption(SalesOptionKind.SOURCE, "B")
        val c = service.createSalesOption(SalesOptionKind.SOURCE, "C")

        // when
        val reordered = service.replaceSalesOptionOrder(SalesOptionKind.SOURCE, listOf(c.id, a.id, b.id))

        // then
        assertEquals(listOf("C", "A", "B"), reordered.map { it.name })
        assertEquals(listOf(0, 1, 2), reordered.map { it.sortOrder })
        assertEquals(listOf("C", "A", "B"), service.getSalesOptions(SalesOptionKind.SOURCE).map { it.name })

        // when
        service.deleteSalesOption(b.id)
        val exception = assertThrows(EntityNotFoundException::class.java) {
            service.replaceSalesOptionOrder(SalesOptionKind.SOURCE, listOf(c.id, a.id, b.id))
        }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `지운 옵션은 목록에서 빠지고 다시 지워도 성공한다`() {
        // given
        val kept = service.createSalesOption(SalesOptionKind.NOTE_CHANNEL, "통화")
        val deleted = service.createSalesOption(SalesOptionKind.NOTE_CHANNEL, "이메일")

        // when
        service.deleteSalesOption(deleted.id)
        service.deleteSalesOption(deleted.id)

        // then
        assertEquals(listOf(kept.id), service.getSalesOptions(SalesOptionKind.NOTE_CHANNEL).map { it.id })
        val renameDeleted = assertThrows(EntityNotFoundException::class.java) { service.renameSalesOption(deleted.id, "메일") }
        assertEquals(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND, renameDeleted.errorCode)
    }

    @Test
    fun `처음부터 없던 옵션을 지우면 찾을 수 없다`() {
        val exception = assertThrows(EntityNotFoundException::class.java) { service.deleteSalesOption(999_999L) }

        assertEquals(SalesOptionErrorCode.SALES_OPTION_NOT_FOUND, exception.errorCode)
    }

    @Test
    fun `고정 첫 단계는 지울 수 없다`() {
        // given
        val fixedFirstId = insertFixedFirstStage()

        // when
        val exception = assertThrows(InvalidValueException::class.java) { service.deleteSalesOption(fixedFirstId) }

        // then
        assertEquals(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST, exception.errorCode)
        assertEquals(listOf(fixedFirstId), service.getSalesOptions(SalesOptionKind.STAGE).map { it.id })
    }

    @Test
    fun `지운 옵션의 이름으로 다시 추가할 수 있다`() {
        // given
        val deleted = service.createSalesOption(SalesOptionKind.CONTACT_CHANNEL, "링크드인")
        service.deleteSalesOption(deleted.id)

        // when
        val recreated = service.createSalesOption(SalesOptionKind.CONTACT_CHANNEL, "링크드인")

        // then
        assertEquals(listOf(recreated.id), service.getSalesOptions(SalesOptionKind.CONTACT_CHANNEL).map { it.id })
    }

    /** 고정 첫 단계는 시작 값 SQL로만 생기므로 테스트도 같은 칼럼으로 행을 넣는다. */
    private fun insertFixedFirstStage(): Long {
        jdbcTemplate.update(
            """
            insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at)
            values ('STAGE', '시작 전', 0, true, current_timestamp, current_timestamp)
            """,
        )
        return checkNotNull(jdbcTemplate.queryForObject("select id from sales_option where fixed_first = true", Long::class.java))
    }
}
