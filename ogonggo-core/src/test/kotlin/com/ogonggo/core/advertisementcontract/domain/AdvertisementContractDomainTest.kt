package com.ogonggo.core.advertisementcontract.domain

import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDate

class AdvertisementContractDomainTest {

    @Test
    fun `계약 상품의 게시 종료일을 늘리면 시작일은 그대로 두고 종료일만 바꾼다`() {
        // given
        val product = contractProduct()

        // when
        product.changeEndDate(LocalDate.of(2026, 11, 30))

        // then
        assertEquals(LocalDate.of(2026, 11, 2), product.startDate)
        assertEquals(LocalDate.of(2026, 11, 30), product.endDate)
    }

    @Test
    fun `계약 상품의 게시 종료일을 시작일까지 줄일 수 있다`() {
        // given
        val product = contractProduct()

        // when
        product.changeEndDate(LocalDate.of(2026, 11, 2))

        // then
        assertEquals(LocalDate.of(2026, 11, 2), product.endDate)
    }

    @Test
    fun `게시 종료일을 시작일보다 앞으로 바꿀 수 없다`() {
        // given
        val product = contractProduct()

        // when
        val exception = assertThrows(InvalidValueException::class.java) {
            product.changeEndDate(LocalDate.of(2026, 11, 1))
        }

        // then
        assertEquals(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID, exception.errorCode)
        assertEquals(LocalDate.of(2026, 11, 5), product.endDate)
    }

    @Test
    fun `비즈니스 공고 계약은 검수 대기면 신청, 승인이면 승인, 반려면 반려다`() {
        val contract = companyPostingContract()

        contract.followReview(ContentReviewStatus.APPROVED)
        assertEquals(AdvertisementContractStatus.APPROVED, contract.status)

        contract.followReview(ContentReviewStatus.PENDING)
        assertEquals(AdvertisementContractStatus.REQUESTED, contract.status)

        contract.followReview(ContentReviewStatus.REJECTED)
        assertEquals(AdvertisementContractStatus.REJECTED, contract.status)
    }

    @Test
    fun `비즈니스 공고 계약의 상태는 운영자가 바꿀 수 없다`() {
        val exception = assertThrows(ConflictException::class.java) {
            companyPostingContract().changeStatus(AdvertisementContractStatus.APPROVED)
        }

        assertEquals(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_FOLLOWS_REVIEW, exception.errorCode)
    }

    @Test
    fun `승인된 비즈니스 공고 계약은 운영자가 승인·진행 중·완료 사이에서만 바꾼다`() {
        // given
        val contract = companyPostingContract().apply { followReview(ContentReviewStatus.APPROVED) }

        // when
        contract.changeStatus(AdvertisementContractStatus.IN_PROGRESS)
        contract.changeStatus(AdvertisementContractStatus.COMPLETED)
        val exception = assertThrows(ConflictException::class.java) {
            contract.changeStatus(AdvertisementContractStatus.REJECTED)
        }

        // then
        assertEquals(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_FOLLOWS_REVIEW, exception.errorCode)
        assertEquals(AdvertisementContractStatus.COMPLETED, contract.status)
    }

    @Test
    fun `진행 중·완료인 비즈니스 공고 계약은 공고를 다시 검수해도 상태가 바뀌지 않는다`() {
        listOf(AdvertisementContractStatus.IN_PROGRESS, AdvertisementContractStatus.COMPLETED).forEach { executed ->
            // given
            val contract = companyPostingContract().apply {
                followReview(ContentReviewStatus.APPROVED)
                changeStatus(executed)
            }

            // when
            ContentReviewStatus.entries.forEach(contract::followReview)

            // then
            assertEquals(executed, contract.status)
        }
    }

    @Test
    fun `계약 상태는 신청, 협의 중, 승인, 진행 중, 완료 순이고 반려는 따로 끝에 둔다`() {
        assertEquals(
            listOf(
                AdvertisementContractStatus.REQUESTED,
                AdvertisementContractStatus.NEGOTIATING,
                AdvertisementContractStatus.APPROVED,
                AdvertisementContractStatus.IN_PROGRESS,
                AdvertisementContractStatus.COMPLETED,
                AdvertisementContractStatus.REJECTED,
            ),
            AdvertisementContractStatus.entries,
        )
        assertEquals(
            setOf(AdvertisementContractStatus.APPROVED, AdvertisementContractStatus.IN_PROGRESS, AdvertisementContractStatus.COMPLETED),
            AdvertisementContractStatus.APPROVED_STATUSES,
        )
    }

    @Test
    fun `신청 폼 계약은 운영자가 어느 상태로든 바꾼다`() {
        val contract = formContract()

        contract.changeStatus(AdvertisementContractStatus.REJECTED)
        contract.changeStatus(AdvertisementContractStatus.NEGOTIATING)

        assertEquals(AdvertisementContractStatus.NEGOTIATING, contract.status)
    }

    @Test
    fun `비회원 신청 폼 계약에 회원을 붙인다`() {
        val contract = formContract()

        contract.linkMember(7L)

        assertEquals(7L, contract.userId)
    }

    @Test
    fun `이미 회원이 있는 신청이나 비즈니스 공고 계약에는 회원을 붙이지 않는다`() {
        val linked = formContract().apply { linkMember(7L) }

        assertThrows(IllegalStateException::class.java) { linked.linkMember(8L) }
        assertThrows(IllegalStateException::class.java) { companyPostingContract().linkMember(8L) }
    }

    @Test
    fun `신청 폼 계약은 검수 상태를 따르지 않는다`() {
        assertThrows(IllegalStateException::class.java) {
            formContract().followReview(ContentReviewStatus.APPROVED)
        }
    }

    @Test
    fun `신청 폼 계약은 광고 카테고리를 고르지 않아도 만들 수 있다`() {
        assertEquals(emptySet<AdvertisementProductCategory>(), formContract(categories = emptySet()).categories)
    }

    @Test
    fun `신청 폼 계약은 예정 예산을 적지 않아도 된다`() {
        assertEquals(null, formContract(budgetAmount = null).budgetAmount)
        assertEquals(1_500_000, formContract().budgetAmount)
    }

    @Test
    fun `예정 예산은 1원 이상이어야 한다`() {
        assertThrows(IllegalArgumentException::class.java) { formContract(budgetAmount = 0) }
        assertThrows(IllegalArgumentException::class.java) { formContract(budgetAmount = -1) }
    }

    @Test
    fun `비즈니스 공고 계약은 예정 예산을 갖지 않는다`() {
        assertEquals(null, companyPostingContract().budgetAmount)
        assertThrows(IllegalArgumentException::class.java) {
            AdvertisementContract(
                source = AdvertisementContractSource.COMPANY_POSTING,
                status = AdvertisementContractStatus.REQUESTED,
                userId = 7L,
                promotionTarget = AdvertisementContractPromotionTarget.JOB,
                targetId = 1L,
                companyName = "뱅크",
                contractName = "백엔드 개발자",
                recruitmentTitle = "백엔드 개발자",
                recruitmentUrl = null,
                recruitmentDeadline = null,
                purpose = null,
                budgetAmount = 5_000_000,
                categories = emptySet(),
                scheduleRequest = null,
                advertisementRequest = null,
                managerName = null,
                email = null,
                phoneNumber = null,
                businessNumberType = null,
                businessNumber = null,
                invoiceMethod = null,
                creativeMethod = null,
            )
        }
    }

    @Test
    fun `신청 폼 계약은 사업자 번호 없이도 접수한다`() {
        val contract = formContract()

        assertEquals(null, contract.businessNumberType)
        assertEquals(null, contract.businessNumber)
    }

    @Test
    fun `신청 폼 계약의 사업자 번호는 기업 회원가입과 같이 종류와 자릿수가 맞아야 한다`() {
        val registration = formContract(
            businessNumberType = CompanyBusinessNumberType.BUSINESS_REGISTRATION,
            businessNumber = "1234567890",
        )
        val overseas = formContract(businessNumberType = CompanyBusinessNumberType.OVERSEAS)

        assertEquals(CompanyBusinessNumberType.BUSINESS_REGISTRATION, registration.businessNumberType)
        assertEquals("1234567890", registration.businessNumber)
        assertEquals(null, overseas.businessNumber)
        assertThrows(IllegalArgumentException::class.java) { formContract(businessNumber = "1234567890") }
        assertThrows(IllegalArgumentException::class.java) {
            formContract(businessNumberType = CompanyBusinessNumberType.CORPORATE_REGISTRATION, businessNumber = "1234567890")
        }
        assertThrows(IllegalArgumentException::class.java) {
            formContract(businessNumberType = CompanyBusinessNumberType.OVERSEAS, businessNumber = "1234567890")
        }
    }

    @Test
    fun `신청 폼 계약은 폼 답변을 받은 순서대로 갖고, 빈 목록은 답변 없음으로 둔다`() {
        val answers = listOf(
            AdvertisementContractFormAnswer(key = "desiredProduct", label = "희망 상품", value = "메인 배너"),
            AdvertisementContractFormAnswer(key = "desiredPeriod", label = "희망 기간", value = "2주"),
        )

        assertEquals(answers, requestByForm(answers).formAnswers)
        assertEquals(null, requestByForm(emptyList()).formAnswers)
        assertEquals(null, requestByForm(null).formAnswers)
    }

    @Test
    fun `폼 답변은 30개 이하여야 한다`() {
        val answer = AdvertisementContractFormAnswer(key = "k", label = "문항", value = "답")

        assertEquals(30, requestByForm(List(30) { answer }).formAnswers?.size)
        assertThrows(IllegalArgumentException::class.java) { requestByForm(List(31) { answer }) }
    }

    @Test
    fun `폼 답변의 키·문항 이름·답은 비울 수 없고 길이 제한을 넘을 수 없다`() {
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = " ", label = "문항", value = "답") }
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = "k", label = "", value = "답") }
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = "k", label = "문항", value = " ") }
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = "k".repeat(51), label = "문항", value = "답") }
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = "k", label = "문".repeat(51), value = "답") }
        assertThrows(IllegalArgumentException::class.java) { AdvertisementContractFormAnswer(key = "k", label = "문항", value = "답".repeat(1001)) }
    }

    @Test
    fun `비즈니스 공고 계약은 폼 답변을 갖지 않는다`() {
        assertEquals(null, companyPostingContract().formAnswers)
    }

    @Test
    fun `어드민 계약은 회사명과 계약 이름만으로 승인 상태로 만들고 공고명을 포함한 빈 선택 칸은 값 없음으로 둔다`() {
        // when
        val contract = AdvertisementContract.createByAdmin(
            userId = null,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            companyName = "렛츠커리어",
            contractName = "12월 배너 광고",
            recruitmentTitle = " ",
            recruitmentUrl = " ",
            managerName = null,
            email = "",
            phoneNumber = null,
            paymentAmount = null,
        )

        // then
        assertEquals(AdvertisementContractSource.ADMIN, contract.source)
        assertEquals(AdvertisementContractStatus.APPROVED, contract.status)
        assertEquals("12월 배너 광고", contract.contractName)
        assertEquals(null, contract.recruitmentTitle)
        assertEquals(null, contract.recruitmentUrl)
        assertEquals(null, contract.email)
        assertEquals(null, contract.paymentAmount)
        assertEquals(false, contract.paid)
        assertEquals(null, contract.paidDate)
    }

    @Test
    fun `어드민 계약은 공고 링크, 담당자 칸, 회원, 결제 금액을 선택으로 갖는다`() {
        // when
        val contract = adminContract()

        // then
        assertEquals(7L, contract.userId)
        assertEquals("https://example.com/recruit", contract.recruitmentUrl)
        assertEquals("김담당", contract.managerName)
        assertEquals("marketing@example.com", contract.email)
        assertEquals("010-1234-5678", contract.phoneNumber)
        assertEquals(3_000_000, contract.paymentAmount)
    }

    @Test
    fun `어드민 계약은 회사명과 계약 이름을 비울 수 없고 계약 이름은 255자 이하, 결제 금액은 0 이상이다`() {
        assertThrows(IllegalArgumentException::class.java) { adminContract(companyName = " ") }
        assertThrows(IllegalArgumentException::class.java) { adminContract(contractName = "") }
        assertThrows(IllegalArgumentException::class.java) { adminContract(contractName = "가".repeat(256)) }
        assertThrows(IllegalArgumentException::class.java) { adminContract(paymentAmount = -1) }
        assertEquals(255, adminContract(contractName = "가".repeat(255)).contractName.length)
    }

    @Test
    fun `신청 폼과 비즈니스 공고 계약은 공고명을 계약 이름으로 쓰고 공고명이 있어야 한다`() {
        assertEquals("브랜드 마케팅 인턴 모집", requestByForm(null).contractName)
        assertEquals("백엔드 개발자", companyPostingContract().contractName)
        assertThrows(IllegalArgumentException::class.java) { formContract(recruitmentTitle = null) }
    }

    @Test
    fun `결제는 금액, 결제 완료, 결제일을 함께 바꾸고 결제 완료가 아니어도 결제일을 둘 수 있다`() {
        // given
        val contract = adminContract(paymentAmount = null)

        // when
        contract.changePayment(paymentAmount = 1_000_000, paid = false, paidDate = LocalDate.of(2026, 12, 1))
        val unpaid = Triple(contract.paymentAmount, contract.paid, contract.paidDate)
        contract.changePayment(paymentAmount = 1_000_000, paid = true, paidDate = null)

        // then
        assertEquals(Triple(1_000_000, false, LocalDate.of(2026, 12, 1)), unpaid)
        assertEquals(Triple(1_000_000, true, null), Triple(contract.paymentAmount, contract.paid, contract.paidDate))
        assertThrows(IllegalArgumentException::class.java) { contract.changePayment(-1, paid = true, paidDate = null) }
    }

    @Test
    fun `어드민 계약은 공고 식별자와 신청 폼에서만 받는 값을 갖지 않는다`() {
        assertThrows(IllegalArgumentException::class.java) { adminContractOf(targetId = 1L) }
        assertThrows(IllegalArgumentException::class.java) { adminContractOf(recruitmentDeadline = LocalDate.of(2026, 12, 20)) }
        assertThrows(IllegalArgumentException::class.java) { adminContractOf(purpose = AdvertisementContractPurpose.FAST_APPLICANTS) }
        assertThrows(IllegalArgumentException::class.java) { adminContractOf(budgetAmount = 1_000_000) }
        assertThrows(IllegalArgumentException::class.java) { adminContractOf(categories = setOf(AdvertisementProductCategory.BANNER)) }
        assertThrows(IllegalArgumentException::class.java) {
            adminContractOf(businessNumberType = CompanyBusinessNumberType.OVERSEAS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            adminContractOf(invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE)
        }
        assertThrows(IllegalArgumentException::class.java) {
            adminContractOf(formAnswers = listOf(AdvertisementContractFormAnswer("period", "희망 기간", "2주")))
        }
    }

    @Test
    fun `어드민 계약은 운영자가 어느 상태로든 바꾼다`() {
        // given
        val contract = adminContract()

        // when
        contract.changeStatus(AdvertisementContractStatus.REQUESTED)
        contract.changeStatus(AdvertisementContractStatus.REJECTED)

        // then
        assertEquals(AdvertisementContractStatus.REJECTED, contract.status)
    }

    private fun adminContract(
        companyName: String = "렛츠커리어",
        contractName: String = "12월 배너 광고",
        paymentAmount: Int? = 3_000_000,
    ) = AdvertisementContract.createByAdmin(
        userId = 7L,
        promotionTarget = AdvertisementContractPromotionTarget.JOB,
        companyName = companyName,
        contractName = contractName,
        recruitmentTitle = null,
        recruitmentUrl = "https://example.com/recruit",
        managerName = "김담당",
        email = "marketing@example.com",
        phoneNumber = "010-1234-5678",
        paymentAmount = paymentAmount,
    )

    private fun adminContractOf(
        targetId: Long? = null,
        recruitmentDeadline: LocalDate? = null,
        purpose: AdvertisementContractPurpose? = null,
        budgetAmount: Int? = null,
        categories: Set<AdvertisementProductCategory> = emptySet(),
        businessNumberType: CompanyBusinessNumberType? = null,
        invoiceMethod: AdvertisementContractInvoiceMethod? = null,
        formAnswers: List<AdvertisementContractFormAnswer>? = null,
    ) = AdvertisementContract(
        source = AdvertisementContractSource.ADMIN,
        status = AdvertisementContractStatus.APPROVED,
        userId = null,
        promotionTarget = AdvertisementContractPromotionTarget.JOB,
        targetId = targetId,
        companyName = "렛츠커리어",
        contractName = "12월 배너 광고",
        recruitmentTitle = "12월 배너 광고",
        recruitmentUrl = null,
        recruitmentDeadline = recruitmentDeadline,
        purpose = purpose,
        budgetAmount = budgetAmount,
        categories = categories,
        scheduleRequest = null,
        advertisementRequest = null,
        managerName = null,
        email = null,
        phoneNumber = null,
        businessNumberType = businessNumberType,
        businessNumber = null,
        invoiceMethod = invoiceMethod,
        creativeMethod = null,
        formAnswers = formAnswers,
    )

    private fun requestByForm(formAnswers: List<AdvertisementContractFormAnswer>?) = AdvertisementContract.requestByForm(
        userId = null,
        promotionTarget = AdvertisementContractPromotionTarget.JOB,
        companyName = "렛츠커리어",
        recruitmentTitle = "브랜드 마케팅 인턴 모집",
        recruitmentUrl = "https://example.com/recruit",
        recruitmentDeadline = LocalDate.of(2026, 12, 20),
        purpose = AdvertisementContractPurpose.FAST_APPLICANTS,
        budgetAmount = null,
        categories = setOf(AdvertisementProductCategory.BANNER),
        scheduleRequest = null,
        advertisementRequest = null,
        managerName = "김담당",
        email = "marketing@example.com",
        phoneNumber = "010-1234-5678",
        invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE,
        creativeMethod = AdvertisementContractCreativeMethod.REQUEST_PRODUCTION,
        formAnswers = formAnswers,
    )

    private fun companyPostingContract() = AdvertisementContract.ofCompanyPosting(
        userId = 7L,
        promotionTarget = AdvertisementContractPromotionTarget.JOB,
        targetId = 1L,
        companyName = "뱅크",
        recruitmentTitle = "백엔드 개발자",
        recruitmentDeadline = null,
    )

    private fun formContract(
        categories: Set<AdvertisementProductCategory> = setOf(AdvertisementProductCategory.BANNER),
        budgetAmount: Int? = 1_500_000,
        businessNumberType: CompanyBusinessNumberType? = null,
        businessNumber: String? = null,
        recruitmentTitle: String? = "브랜드 마케팅 인턴 모집",
    ) =
        AdvertisementContract(
            source = AdvertisementContractSource.APPLICATION_FORM,
            status = AdvertisementContractStatus.REQUESTED,
            userId = null,
            promotionTarget = AdvertisementContractPromotionTarget.JOB,
            targetId = null,
            companyName = "렛츠커리어",
            contractName = "브랜드 마케팅 인턴 모집",
            recruitmentTitle = recruitmentTitle,
            recruitmentUrl = "https://example.com/recruit",
            recruitmentDeadline = LocalDate.of(2026, 12, 20),
            purpose = AdvertisementContractPurpose.FAST_APPLICANTS,
            budgetAmount = budgetAmount,
            categories = categories,
            scheduleRequest = null,
            advertisementRequest = null,
            managerName = "김담당",
            email = "marketing@example.com",
            phoneNumber = "010-1234-5678",
            businessNumberType = businessNumberType,
            businessNumber = businessNumber,
            invoiceMethod = AdvertisementContractInvoiceMethod.TAX_INVOICE,
            creativeMethod = AdvertisementContractCreativeMethod.REQUEST_PRODUCTION,
        )

    @Test
    fun `새 계약 상품은 비즈니스 리포트, CSV, PDF가 모두 켜져 있다`() {
        // given, when
        val product = contractProduct()

        // then
        assertEquals(AdvertisementContractReportSettings.DEFAULT, product.reportSettings)
        assertEquals(true, product.reportSettings.businessReportVisible)
        assertEquals(true, product.reportSettings.csvDownloadVisible)
        assertEquals(true, product.reportSettings.pdfDownloadVisible)
    }

    @Test
    fun `비즈니스 리포트를 끄면 CSV와 PDF를 켠 채 보내도 둘 다 꺼진 값으로 저장한다`() {
        // given
        val product = contractProduct()

        // when
        product.changeReportSettings(businessReportVisible = false, csvDownloadVisible = true, pdfDownloadVisible = true)

        // then
        assertEquals(false, product.businessReportVisible)
        assertEquals(false, product.csvDownloadVisible)
        assertEquals(false, product.pdfDownloadVisible)
        assertEquals(AdvertisementContractReportSettings(false, false, false), product.reportSettings)
    }

    @Test
    fun `비즈니스 리포트가 켜져 있으면 CSV와 PDF는 보낸 값대로 저장한다`() {
        // given
        val product = contractProduct()

        // when
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = false, pdfDownloadVisible = true)

        // then
        assertEquals(AdvertisementContractReportSettings(true, false, true), product.reportSettings)
    }

    @Test
    fun `비즈니스 리포트를 다시 켜도 끄기 전의 CSV, PDF 값을 기억하지 않고 보낸 값을 따른다`() {
        // given
        val product = contractProduct()
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = false, pdfDownloadVisible = true)
        product.changeReportSettings(businessReportVisible = false, csvDownloadVisible = true, pdfDownloadVisible = true)

        // when
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = true, pdfDownloadVisible = true)

        // then
        assertEquals(AdvertisementContractReportSettings.DEFAULT, product.reportSettings)
    }

    @Test
    fun `리포트가 꺼졌는데 CSV나 PDF가 켜진 설정 값은 만들 수 없다`() {
        listOf(Triple(false, true, false), Triple(false, false, true), Triple(false, true, true)).forEach { (business, csv, pdf) ->
            assertThrows(IllegalArgumentException::class.java) { AdvertisementContractReportSettings(business, csv, pdf) }
        }
    }

    @Test
    fun `집계 기간을 정하지 않으면 게시 기간으로 세고 정하면 게시 기간 밖이어도 그 기간으로 센다`() {
        // given
        val product = contractProduct()
        val start = LocalDate.of(2026, 10, 20)
        val end = LocalDate.of(2026, 11, 20)

        // when
        val before = product.reportPeriod
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = true, pdfDownloadVisible = true, reportStartDate = start, reportEndDate = end)
        val set = product.reportPeriod
        val settings = product.reportSettings
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = true, pdfDownloadVisible = true)

        // then
        assertEquals(AdvertisementContractProductPeriod(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), before)
        assertEquals(AdvertisementContractProductPeriod(start, end), set)
        assertEquals(start to end, settings.reportStartDate to settings.reportEndDate)
        assertEquals(before, product.reportPeriod)
        assertEquals(AdvertisementContractReportSettings.DEFAULT, product.reportSettings)
    }

    @Test
    fun `집계 기간은 한쪽만 보내거나 시작일이 종료일보다 늦으면 거부하고 저장 값을 바꾸지 않는다`() {
        // given
        val product = contractProduct()
        val day = LocalDate.of(2026, 11, 3)

        // when
        val failures = listOf(day to null, null to day, day to day.minusDays(1)).map { (start, end) ->
            assertThrows(InvalidValueException::class.java) {
                product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = true, pdfDownloadVisible = true, reportStartDate = start, reportEndDate = end)
            }
        }

        // then
        failures.forEach { assertEquals(AdvertisementContractErrorCode.REPORT_AGGREGATION_PERIOD_INVALID, it.errorCode) }
        assertEquals(AdvertisementContractReportSettings.DEFAULT, product.reportSettings)
        product.changeReportSettings(businessReportVisible = true, csvDownloadVisible = true, pdfDownloadVisible = true, reportStartDate = day, reportEndDate = day)
        assertEquals(AdvertisementContractProductPeriod(day, day), product.reportPeriod)
    }

    @Test
    fun `리포트를 열 수 없는 이유는 채널 상품, 기간 없음, 운영자 숨김 순으로 먼저 걸린다`() {
        val start = LocalDate.of(2026, 11, 2)
        val end = LocalDate.of(2026, 11, 5)
        val banner = AdvertisementProductCategory.BANNER

        assertEquals(null, AdvertisementContractReportUnavailableReason.of(banner, start, end))
        assertEquals(
            AdvertisementContractReportUnavailableReason.HIDDEN_BY_ADMIN,
            AdvertisementContractReportUnavailableReason.of(banner, start, end, businessReportVisible = false),
        )
        assertEquals(
            AdvertisementContractReportUnavailableReason.NO_PERIOD,
            AdvertisementContractReportUnavailableReason.of(banner, null, null, businessReportVisible = false),
        )
        assertEquals(3, AdvertisementContractReportUnavailableReason.HIDDEN_BY_ADMIN.code)
        assertEquals("운영자가 숨김", AdvertisementContractReportUnavailableReason.HIDDEN_BY_ADMIN.desc)
    }

    private fun contractProduct() = AdvertisementContractProduct(
        contractId = 1L,
        productId = 2L,
        period = AdvertisementContractProductPeriod(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)),
    )
}
