package com.ogonggo.core.salesdeal.domain

import com.ogonggo.core.salesboardtable.domain.SalesBoardTableProperty
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyOption
import com.ogonggo.core.salesboardtable.domain.SalesBoardTablePropertyType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 프론트 목(`mocks/admin/salesDeals.ts`)이 남기는 딜 변경 메모와 글자 하나까지 같은지 본다. */
class SalesDealChangeNoteTest {

    private val labels = SalesDealChangeLabels(
        stageNames = mapOf("NOT_STARTED" to "시작 전", "DONE" to "완료"),
        managerNames = mapOf(1L to "김매니저", 2L to null),
        leadNames = mapOf(3L to "클래스101 김하늘", 4L to "와디즈"),
        properties = listOf(
            SalesBoardTableProperty(
                "c_type",
                "유형",
                SalesBoardTablePropertyType.SELECT,
                listOf(SalesBoardTablePropertyOption("o_edu", "취업 교육"), SalesBoardTablePropertyOption("o_hire", "채용 연계")),
            ),
            SalesBoardTableProperty(
                "c_tags",
                "태그",
                SalesBoardTablePropertyType.MULTI_SELECT,
                listOf(SalesBoardTablePropertyOption("o_a", "가"), SalesBoardTablePropertyOption("o_b", "나")),
            ),
            SalesBoardTableProperty("c_check", "세금계산서", SalesBoardTablePropertyType.CHECKBOX, emptyList()),
            SalesBoardTableProperty("c_count", "인원", SalesBoardTablePropertyType.NUMBER, emptyList()),
        ),
    )

    @Test
    fun `만들기와 지우기는 딜 이름과 만듦·지움 한 줄이다`() {
        assertEquals("딜 '취업 특강 6월' 만듦", SalesDealChangeNote.created("취업 특강 6월"))
        assertEquals("딜 '취업 특강 6월' 지움", SalesDealChangeNote.deleted("취업 특강 6월"))
    }

    @Test
    fun `바뀐 칸이 하나면 딜 이름 뒤에 한 줄로 적는다`() {
        val content = SalesDealChangeNote.changed(state(), state().copy(stageId = "DONE"), labels)

        assertEquals("딜 '취업 특강' 단계: 시작 전 → 완료", content)
    }

    @Test
    fun `바뀐 칸이 여럿이면 첫 줄에 고친 뒤 딜 이름, 그 아래 줄마다 적는다`() {
        val content = SalesDealChangeNote.changed(
            state(),
            state().copy(
                name = "취업 특강 7월",
                salesLeadId = 4,
                periodStartDate = LocalDate.of(2026, 7, 1),
                managerUserId = 1,
                memo = "메모",
            ),
            labels,
        )

        assertEquals(
            listOf(
                "딜 '취업 특강 7월'",
                "이름: 취업 특강 → 취업 특강 7월",
                "리드: 클래스101 김하늘 → 와디즈",
                "기간 시작일: 없음 → 2026-07-01",
                "담당자: 없음 → 김매니저",
                "메모: 없음 → 메모",
            ).joinToString("\n"),
            content,
        )
    }

    @Test
    fun `금액은 원 단위 쉼표, 결제 완료는 체크·체크 해제, 결제일은 날짜로 적는다`() {
        val paid = SalesDealChangeNote.changed(
            state(),
            state().copy(paymentAmount = 500_000, paid = true, paidDate = LocalDate.of(2026, 12, 9)),
            labels,
        )
        val unpaid = SalesDealChangeNote.changed(state().copy(paymentAmount = 0, paid = true), state().copy(paymentAmount = null), labels)

        assertEquals("딜 '취업 특강'\n금액: 없음 → 500,000원\n결제 완료: 체크\n결제일: 없음 → 2026-12-09", paid)
        assertEquals("딜 '취업 특강'\n금액: 0원 → 없음\n결제 완료: 체크 해제", unpaid)
    }

    @Test
    fun `사용자 속성은 속성 이름으로, 선택은 선택지 이름, 다중 선택은 쉼표, 체크박스는 체크로 적는다`() {
        val content = SalesDealChangeNote.changed(
            state().copy(customFields = mapOf("c_type" to "o_edu", "c_count" to 3)),
            state().copy(
                customFields = mapOf(
                    "c_type" to "o_hire",
                    "c_count" to 3.5,
                    "c_tags" to listOf("o_a", "o_b"),
                    "c_check" to true,
                    "c_gone" to "남은 값",
                ),
            ),
            labels,
        )

        assertEquals(
            listOf(
                "딜 '취업 특강'",
                "유형: 취업 교육 → 채용 연계",
                "인원: 3 → 3.5",
                "태그: 없음 → 가, 나",
                "세금계산서: 없음 → 체크",
                "c_gone: 없음 → 남은 값",
            ).joinToString("\n"),
            content,
        )
    }

    @Test
    fun `글 값은 앞뒤 공백을 지우고 50자에서 잘라 견준다`() {
        val long = "가".repeat(50)
        val cut = SalesDealChangeNote.changed(state(), state().copy(memo = "  ${long}나  "), labels)
        val sameAfterCut = SalesDealChangeNote.changed(state().copy(memo = "${long}나"), state().copy(memo = "${long}다"), labels)

        assertEquals("딜 '취업 특강' 메모: 없음 → ${long}…", cut)
        assertNull(sameAfterCut)
    }

    @Test
    fun `바뀐 것이 없거나 옛 딜 id 만 바뀌면 메모를 남기지 않는다`() {
        assertNull(SalesDealChangeNote.changed(state(), state(), labels))
    }

    @Test
    fun `모르는 단계는 id, 이름 없는 담당자는 회원 번호, 모르는 리드는 리드 번호로 적는다`() {
        val content = SalesDealChangeNote.changed(
            state().copy(salesLeadId = 9),
            state().copy(salesLeadId = 3, stageId = "GONE", managerUserId = 2),
            labels,
        )

        assertEquals("딜 '취업 특강'\n리드: 리드 9 → 클래스101 김하늘\n단계: 시작 전 → GONE\n담당자: 없음 → 회원 2", content)
    }

    @Test
    fun `광고 계약 연결과 해제는 한 줄이고 계약 글이 없으면 #id로 적는다`() {
        val linked = SalesDealChangeNote.changed(state(), state().copy(advertisementContractId = 12), labels)
        val named = SalesDealChangeNote.changed(
            state().copy(advertisementContractId = 12),
            state().copy(advertisementContractId = 13),
            labels.copy(contractNames = mapOf(13L to "#13 렛츠커리어 · 12월 배너 광고")),
        )
        val unlinked = SalesDealChangeNote.changed(state().copy(advertisementContractId = 12), state(), labels)

        assertEquals("딜 '취업 특강' 광고 계약: 없음 → #12", linked)
        assertEquals("딜 '취업 특강' 광고 계약: #12 → #13 렛츠커리어 · 12월 배너 광고", named)
        assertEquals("딜 '취업 특강' 광고 계약: #12 → 없음", unlinked)
    }

    @Test
    fun `리드는 회사명과 담당자 이름을 띄어 적고 이름이 없으면 회사명만 적는다`() {
        assertEquals("클래스101 김하늘", SalesDealChangeNote.leadLabel("클래스101", "김하늘"))
        assertEquals("와디즈", SalesDealChangeNote.leadLabel("와디즈", null))
    }

    private fun state() = SalesDealState(
        salesLeadId = 3,
        name = "취업 특강",
        stageId = "NOT_STARTED",
        periodStartDate = null,
        periodEndDate = null,
        managerUserId = null,
        memo = null,
        paymentAmount = null,
        paid = false,
        paidDate = null,
        advertisementContractId = null,
        customFields = emptyMap(),
    )
}
