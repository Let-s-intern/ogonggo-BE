package com.ogonggo.userapi.advertisementcontract.business

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportSettings
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportUnavailableReason
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductPosition
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class MyAdvertisementContractResultsTest {

    @Test
    fun `비즈니스 리포트를 끈 상품은 reportAvailable이 false이고 이유는 HIDDEN_BY_ADMIN이다`() {
        // given
        val dto = product(AdvertisementProductCategory.BANNER, AdvertisementContractReportSettings(false, false, false))

        // when
        val result = MyAdvertisementContractProductResult.from(dto)

        // then
        assertFalse(result.reportAvailable)
        assertEquals(AdvertisementContractReportUnavailableReason.HIDDEN_BY_ADMIN, result.reportUnavailableReason)
    }

    @Test
    fun `설정이 모두 켜진 상품과 CSV나 PDF만 끈 상품은 리포트를 열 수 있다`() {
        listOf(AdvertisementContractReportSettings.DEFAULT, AdvertisementContractReportSettings(true, false, true)).forEach { settings ->
            // when
            val result = MyAdvertisementContractProductResult.from(product(AdvertisementProductCategory.BANNER, settings))

            // then
            assertTrue(result.reportAvailable)
            assertNull(result.reportUnavailableReason)
        }
    }

    @Test
    fun `채널 상품은 리포트를 꺼 두었어도 집계 대상 아님 이유가 먼저다`() {
        // given
        val dto = product(AdvertisementProductCategory.KAKAO_1, AdvertisementContractReportSettings(false, false, false))

        // when
        val result = MyAdvertisementContractProductResult.from(dto)

        // then
        assertEquals(AdvertisementContractReportUnavailableReason.NOT_EXPOSABLE, result.reportUnavailableReason)
    }

    private fun product(category: AdvertisementProductCategory, settings: AdvertisementContractReportSettings) = AdvertisementContractProductDto(
        contractProductId = 31L,
        productId = 3L,
        productName = "상품",
        category = category,
        position = if (category == AdvertisementProductCategory.BANNER) AdvertisementProductPosition.JOB_HOME_TOP_BANNER else null,
        productDeleted = false,
        startDate = LocalDate.of(2026, 11, 2),
        endDate = LocalDate.of(2026, 11, 5),
        addedAt = LocalDateTime.of(2026, 11, 1, 0, 0),
        reportSettings = settings,
    )
}
