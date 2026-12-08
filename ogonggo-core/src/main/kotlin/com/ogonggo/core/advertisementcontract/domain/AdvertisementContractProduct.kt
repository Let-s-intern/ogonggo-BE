package com.ogonggo.core.advertisementcontract.domain

import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 운영자가 계약 상세에서 계약에 붙인 광고 상품이다. 무엇을 팔았는지의 기록이다.
 *
 * 게시 기간([startDate]~[endDate])은 계약한 기간이다. 하루 단위이고 종료일도 포함한다. 이 칼럼을 넣기 전에 붙인 상품은 기간이 없다.
 * 리포트는 집계 기간([reportPeriod])의 데이터만 보여 준다. 운영자가 정하지 않으면 게시 기간이다.
 * 노출 기간(광고 노출의 startAt~endAt)과는 다르다. 노출 기간은 실제로 광고가 화면에 노출되는 기간이다.
 *
 * 실제로 언제 어떻게 노출하는지는 노출 설정([com.ogonggo.core.advertisementexposure.domain.AdvertisementExposure])이 가진다.
 * 인스타그램·카카오톡처럼 오공고 화면에 노출하지 않는 상품은 이 기록만 남는다.
 * 금액은 계약 하나에 하나만 두므로 여기에 두지 않는다.
 */
@Entity
@Table(
    name = "advertisement_contract_products",
    indexes = [
        Index(name = "idx_advertisement_contract_products_contract", columnList = "contract_id"),
    ],
)
class AdvertisementContractProduct internal constructor(
    contractId: Long,
    productId: Long,
    period: AdvertisementContractProductPeriod,
) : BaseTimeEntity() {

    init {
        require(contractId > 0 && productId > 0) { "계약과 상품 식별자는 양수여야 합니다." }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 계약 상품 식별자 */
        protected set

    @Column(name = "contract_id", nullable = false)
    val contractId: Long = contractId /* 광고 계약 식별자 */

    @Column(name = "product_id", nullable = false)
    val productId: Long = productId /* 광고 상품 식별자 */

    /** 게시 시작일. 기간을 넣기 전에 붙인 상품은 없다. */
    @Column(name = "start_date")
    var startDate: LocalDate? = period.startDate
        protected set

    /** 게시 종료일(포함). 기간을 넣기 전에 붙인 상품은 없다. */
    @Column(name = "end_date")
    var endDate: LocalDate? = period.endDate
        protected set

    /** 이 상품의 성과 리포트를 기업 회원에게 보일지다. 끄면 [csvDownloadVisible]과 [pdfDownloadVisible]도 꺼진다. */
    @Column(name = "business_report_visible", nullable = false)
    var businessReportVisible: Boolean = true
        protected set

    /** 비즈니스 리포트에 CSV로 내려받기 버튼을 보일지다. 버튼 노출 설정이고 서버의 CSV 접근을 막지 않는다. */
    @Column(name = "report_csv_visible", nullable = false)
    var csvDownloadVisible: Boolean = true
        protected set

    /** 비즈니스 리포트에 PDF로 저장하기 버튼을 보일지다. 버튼 노출 설정이다. PDF는 브라우저에서 만든다. */
    @Column(name = "report_pdf_visible", nullable = false)
    var pdfDownloadVisible: Boolean = true
        protected set

    /** 운영자가 정한 리포트 집계 시작일. [reportEndDate]와 함께 있거나 함께 없다. 없으면 게시 시작일이다. */
    @Column(name = "report_start_date")
    var reportStartDate: LocalDate? = null
        protected set

    /** 운영자가 정한 리포트 집계 종료일(포함). 게시 종료일보다 뒤여도 된다. 없으면 게시 종료일이다. */
    @Column(name = "report_end_date")
    var reportEndDate: LocalDate? = null
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 계약에서 뺀 일시 */
        protected set

    val reportSettings: AdvertisementContractReportSettings
        get() = AdvertisementContractReportSettings(businessReportVisible, csvDownloadVisible, pdfDownloadVisible, reportStartDate, reportEndDate)

    /** 리포트가 데이터를 세는 기간이다. 운영자가 정한 집계 기간이 없으면 게시 기간이고, 게시 기간도 없으면 null이다. */
    val reportPeriod: AdvertisementContractProductPeriod?
        get() {
            val start = reportStartDate ?: startDate ?: return null
            val end = reportEndDate ?: endDate ?: return null
            return AdvertisementContractProductPeriod(start, end)
        }

    /**
     * 비즈니스 리포트, CSV, PDF 노출 설정과 집계 기간을 바꾼다. [businessReportVisible]이 거짓이면 CSV와 PDF는 무엇을 보내든 꺼진 값으로 저장한다.
     * 다시 켤 때 끄기 전의 값은 기억하지 않고 보낸 값을 따른다. 집계 기간을 둘 다 비우면 게시 기간으로 돌아간다.
     */
    fun changeReportSettings(
        businessReportVisible: Boolean,
        csvDownloadVisible: Boolean,
        pdfDownloadVisible: Boolean,
        reportStartDate: LocalDate? = null,
        reportEndDate: LocalDate? = null,
    ) {
        val settings = AdvertisementContractReportSettings.of(businessReportVisible, csvDownloadVisible, pdfDownloadVisible, reportStartDate, reportEndDate)
        this.businessReportVisible = settings.businessReportVisible
        this.csvDownloadVisible = settings.csvDownloadVisible
        this.pdfDownloadVisible = settings.pdfDownloadVisible
        this.reportStartDate = settings.reportStartDate
        this.reportEndDate = settings.reportEndDate
    }

    /**
     * 게시 종료일만 바꾼다(계약 연장·단축). 시작일과 노출 기간은 그대로 둔다.
     * 기간이 없는 상품이거나 새 종료일이 시작일보다 앞이면 [AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID]다.
     */
    fun changeEndDate(endDate: LocalDate) {
        val startDate = startDate
            ?: throw InvalidValueException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID)
        this.endDate = AdvertisementContractProductPeriod(startDate, endDate).endDate
    }

    fun delete(now: LocalDateTime) {
        if (deletedAt == null) {
            deletedAt = now
        }
    }
}

/** 계약 상품의 게시 기간이다. 하루 단위이고 시작일과 종료일이 같아도 된다(하루 게시). */
data class AdvertisementContractProductPeriod(
    val startDate: LocalDate,
    val endDate: LocalDate,
) {
    init {
        if (startDate.isAfter(endDate)) {
            throw InvalidValueException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID)
        }
    }
}

/**
 * 계약 상품의 성과 리포트 노출 설정과 집계 기간이다. 비즈니스 리포트가 꺼져 있으면 CSV와 PDF도 꺼져 있다.
 * 집계 기간([reportStartDate]~[reportEndDate])은 함께 있거나 함께 없다. 없으면 리포트는 게시 기간을 센다.
 * 만들 때 값을 바로잡아 주는 쪽은 [of]다. 생성자는 어긋난 값을 거부한다.
 */
data class AdvertisementContractReportSettings(
    val businessReportVisible: Boolean,
    val csvDownloadVisible: Boolean,
    val pdfDownloadVisible: Boolean,
    val reportStartDate: LocalDate? = null,
    val reportEndDate: LocalDate? = null,
) {
    init {
        require(businessReportVisible || (!csvDownloadVisible && !pdfDownloadVisible)) {
            "비즈니스 리포트가 꺼지면 CSV와 PDF도 꺼져야 합니다."
        }
        require((reportStartDate == null) == (reportEndDate == null)) { "집계 시작일과 종료일은 함께 있어야 합니다." }
        require(reportStartDate == null || !reportStartDate.isAfter(reportEndDate)) { "집계 시작일은 종료일보다 늦을 수 없습니다." }
    }

    companion object {
        /** 이미 있는 상품과 새 상품의 설정이다. 모두 켜짐이다. */
        val DEFAULT = AdvertisementContractReportSettings(true, true, true)

        /**
         * 비즈니스 리포트가 꺼져 있으면 CSV, PDF를 꺼진 값으로 바로잡는다.
         * 집계 기간이 한쪽만 있거나 시작일이 종료일보다 늦으면 [AdvertisementContractErrorCode.REPORT_AGGREGATION_PERIOD_INVALID]다.
         */
        fun of(
            businessReportVisible: Boolean,
            csvDownloadVisible: Boolean,
            pdfDownloadVisible: Boolean,
            reportStartDate: LocalDate? = null,
            reportEndDate: LocalDate? = null,
        ): AdvertisementContractReportSettings {
            if ((reportStartDate == null) != (reportEndDate == null) ||
                (reportStartDate != null && reportStartDate.isAfter(reportEndDate))
            ) {
                throw InvalidValueException(AdvertisementContractErrorCode.REPORT_AGGREGATION_PERIOD_INVALID)
            }
            return AdvertisementContractReportSettings(
                businessReportVisible = businessReportVisible,
                csvDownloadVisible = businessReportVisible && csvDownloadVisible,
                pdfDownloadVisible = businessReportVisible && pdfDownloadVisible,
                reportStartDate = reportStartDate,
                reportEndDate = reportEndDate,
            )
        }
    }
}
