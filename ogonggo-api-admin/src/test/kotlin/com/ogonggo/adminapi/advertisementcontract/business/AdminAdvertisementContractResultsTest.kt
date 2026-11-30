package com.ogonggo.adminapi.advertisementcontract.business

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportSettings
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductPosition
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AdminAdvertisementContractResultsTest {

    @Test
    fun `비즈니스 리포트를 끈 상품도 어드민 응답에서는 리포트를 열 수 있고 숨김 이유를 쓰지 않는다`() {
        // given
        val dto = AdvertisementContractProductDto(
            contractProductId = 31L,
            productId = 3L,
            productName = "상품",
            category = AdvertisementProductCategory.BANNER,
            position = AdvertisementProductPosition.JOB_HOME_TOP_BANNER,
            productDeleted = false,
            startDate = LocalDate.of(2026, 11, 2),
            endDate = LocalDate.of(2026, 11, 5),
            addedAt = LocalDateTime.of(2026, 11, 1, 0, 0),
            reportSettings = AdvertisementContractReportSettings(false, false, false),
        )

        // when
        val result = AdminAdvertisementContractProductResult.from(dto)

        // then
        assertTrue(result.reportAvailable)
        assertNull(result.reportUnavailableReason)
    }
}
