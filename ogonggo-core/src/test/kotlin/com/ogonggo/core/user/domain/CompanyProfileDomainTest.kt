package com.ogonggo.core.user.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class CompanyProfileDomainTest {

    @Test
    fun `사업자등록번호는 숫자 10자리, 법인등록번호는 숫자 13자리다`() {
        val business = profile(CompanyBusinessNumberType.BUSINESS_REGISTRATION, "1234567890")
        val corporate = profile(CompanyBusinessNumberType.CORPORATE_REGISTRATION, "1101111234567")

        assertEquals("1234567890", business.businessNumber)
        assertEquals("1101111234567", corporate.businessNumber)
        listOf(
            CompanyBusinessNumberType.BUSINESS_REGISTRATION to "123456789",
            CompanyBusinessNumberType.BUSINESS_REGISTRATION to "1101111234567",
            CompanyBusinessNumberType.BUSINESS_REGISTRATION to "123-45-6789",
            CompanyBusinessNumberType.CORPORATE_REGISTRATION to "1234567890",
            CompanyBusinessNumberType.CORPORATE_REGISTRATION to "110111-1234567",
            CompanyBusinessNumberType.BUSINESS_REGISTRATION to null,
        ).forEach { (type, number) ->
            assertThrows(IllegalArgumentException::class.java, { profile(type, number) }, "$type $number")
        }
    }

    @Test
    fun `해외 기업은 번호 없이 두고 번호가 있으면 거부한다`() {
        val overseas = profile(CompanyBusinessNumberType.OVERSEAS, null)

        assertEquals(CompanyBusinessNumberType.OVERSEAS, overseas.businessNumberType)
        assertNull(overseas.businessNumber)
        assertThrows(IllegalArgumentException::class.java) {
            profile(CompanyBusinessNumberType.OVERSEAS, "1234567890")
        }
    }

    @Test
    fun `번호 종류 없이 번호만 둘 수 없고 둘 다 없으면 이전 가입처럼 비워 둔다`() {
        assertThrows(IllegalArgumentException::class.java) { profile(null, "1234567890") }

        val legacy = profile(null, null)
        assertNull(legacy.businessNumberType)
        assertNull(legacy.businessNumber)
    }

    @Test
    fun `가입 정보의 글자 값은 비워 둘 수 있지만 공백일 수 없다`() {
        listOf<(String) -> CompanyProfile>(
            { profileWith(industry = it) },
            { profileWith(address = it) },
            { profileWith(homepageUrl = it) },
            { profileWith(managerTitle = it) },
            { profileWith(recommender = it) },
        ).forEach { create ->
            assertThrows(IllegalArgumentException::class.java) { create(" ") }
        }
    }

    @Test
    fun `기업 정보 수정은 보낸 값만 바꾸고 보내지 않은 값은 그대로 둔다`() {
        // given
        val profile = CompanyProfile(
            userId = 1L,
            organizationName = "렛츠커리어",
            managerName = "김담당",
            businessNumberType = CompanyBusinessNumberType.BUSINESS_REGISTRATION,
            businessNumber = "1234567890",
            companyType = CompanyType.STARTUP,
            industry = "IT·정보통신",
            address = "서울특별시 마포구 양화로 1",
            managerTitle = "인사팀 매니저",
            managerDuty = CompanyManagerDuty.HR,
            recommender = "홍길동",
        )

        // when
        profile.updateBusinessDetails(
            businessNumberType = null,
            businessNumber = null,
            companyType = null,
            employeeCountRange = CompanyEmployeeCountRange.RANGE_300_999,
            industry = null,
            address = "세종특별자치시 도움6로 11",
            homepageUrl = null,
        )
        profile.updateManagerDetails(managerTitle = "채용 담당", managerDuty = null, recommender = null)

        // then
        assertEquals(CompanyBusinessNumberType.BUSINESS_REGISTRATION, profile.businessNumberType)
        assertEquals("1234567890", profile.businessNumber)
        assertEquals(CompanyType.STARTUP, profile.companyType)
        assertEquals(CompanyEmployeeCountRange.RANGE_300_999, profile.employeeCountRange)
        assertEquals("IT·정보통신", profile.industry)
        assertEquals("세종특별자치시 도움6로 11", profile.address)
        assertEquals("채용 담당", profile.managerTitle)
        assertEquals(CompanyManagerDuty.HR, profile.managerDuty)
        assertEquals("홍길동", profile.recommender)
    }

    @Test
    fun `번호 종류를 보내면 번호도 함께 바꾸고 해외 기업이면 번호를 비운다`() {
        // given
        val profile = profile(CompanyBusinessNumberType.BUSINESS_REGISTRATION, "1234567890")

        // when
        profile.updateBusinessDetails(CompanyBusinessNumberType.OVERSEAS, null, null, null, null, null, null)

        // then
        assertEquals(CompanyBusinessNumberType.OVERSEAS, profile.businessNumberType)
        assertNull(profile.businessNumber)
        assertThrows(IllegalArgumentException::class.java) {
            profile.updateBusinessDetails(null, "1234567890", null, null, null, null, null)
        }
        assertThrows(IllegalArgumentException::class.java) {
            profile.updateBusinessDetails(CompanyBusinessNumberType.CORPORATE_REGISTRATION, "1234567890", null, null, null, null, null)
        }
    }

    @Test
    fun `마케팅 수신에 동의하면 동의 일시를 함께 둔다`() {
        val agreedAt = LocalDateTime.of(2026, 12, 11, 10, 0)

        val agreed = profileWithConsent(true, agreedAt)

        assertEquals(true, agreed.marketingAgreed)
        assertEquals(agreedAt, agreed.marketingAgreedAt)
        assertThrows(IllegalArgumentException::class.java) { profileWithConsent(true, null) }
    }

    @Test
    fun `마케팅 수신을 거부하면 동의 일시를 둘 수 없다`() {
        val declined = profileWithConsent(false, null)

        assertEquals(false, declined.marketingAgreed)
        assertNull(declined.marketingAgreedAt)
        assertThrows(IllegalArgumentException::class.java) {
            profileWithConsent(false, LocalDateTime.of(2026, 12, 11, 10, 0))
        }
    }

    @Test
    fun `마케팅 수신 동의를 묻지 않은 가입은 여부와 일시를 모두 비워 둔다`() {
        val notAsked = profileWithConsent(null, null)

        assertNull(notAsked.marketingAgreed)
        assertNull(notAsked.marketingAgreedAt)
        assertThrows(IllegalArgumentException::class.java) {
            profileWithConsent(null, LocalDateTime.of(2026, 12, 11, 10, 0))
        }
    }

    private fun profileWithConsent(agreed: Boolean?, agreedAt: LocalDateTime?): CompanyProfile = CompanyProfile(
        userId = 1L,
        organizationName = "렛츠커리어",
        managerName = "김담당",
        marketingAgreed = agreed,
        marketingAgreedAt = agreedAt,
    )

    private fun profile(type: CompanyBusinessNumberType?, number: String?): CompanyProfile = CompanyProfile(
        userId = 1L,
        organizationName = "렛츠커리어",
        managerName = "김담당",
        businessNumberType = type,
        businessNumber = number,
    )

    private fun profileWith(
        industry: String? = null,
        address: String? = null,
        homepageUrl: String? = null,
        managerTitle: String? = null,
        recommender: String? = null,
    ): CompanyProfile = CompanyProfile(
        userId = 1L,
        organizationName = "렛츠커리어",
        managerName = "김담당",
        industry = industry,
        address = address,
        homepageUrl = homepageUrl,
        managerTitle = managerTitle,
        recommender = recommender,
    )
}
