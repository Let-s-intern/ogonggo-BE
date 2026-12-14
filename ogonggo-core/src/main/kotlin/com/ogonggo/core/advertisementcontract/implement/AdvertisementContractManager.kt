package com.ogonggo.core.advertisementcontract.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractProduct
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractProductPeriod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportSettings
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractJpaRepository
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractProductJpaRepository
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProduct
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.error.EntityNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class AdvertisementContractManager internal constructor(
    private val advertisementContractRepository: AdvertisementContractJpaRepository,
    private val advertisementContractProductRepository: AdvertisementContractProductJpaRepository,
) {

    /** 신청 폼·어드민 계약만 바꾼다. 비즈니스 공고 계약은 409다. */
    fun changeStatus(contract: AdvertisementContract, status: AdvertisementContractStatus) {
        contract.changeStatus(status)
        advertisementContractRepository.save(contract)
    }

    /**
     * 이 이메일로 들어온 비회원 신청을 모두 회원에게 붙이고 붙인 수를 돌려준다.
     * 이메일 비교는 DB 정렬 규칙을 따른다. 운영 MySQL은 대소문자를 구분하지 않는다.
     */
    fun linkGuestApplications(email: String, userId: Long): Int {
        val contracts = advertisementContractRepository.findAllBySourceAndEmailAndUserIdIsNull(
            AdvertisementContractSource.APPLICATION_FORM,
            email,
        )
        contracts.forEach { it.linkMember(userId) }
        advertisementContractRepository.saveAll(contracts)
        return contracts.size
    }

    /** 결제 금액, 결제 완료, 결제일을 함께 바꾼다(2026-12-14, LC-3740). */
    fun changePayment(contract: AdvertisementContract, paymentAmount: Int?, paid: Boolean, paidDate: LocalDate?) {
        contract.changePayment(paymentAmount, paid, paidDate)
        advertisementContractRepository.save(contract)
    }

    /** 운영자가 계약 상세에서 상품을 게시 기간과 함께 붙인다. 같은 상품을 여러 번 붙여도 막지 않는다(기간을 나눠 파는 경우). */
    fun addProduct(contract: AdvertisementContract, product: AdvertisementProduct, period: AdvertisementContractProductPeriod): Long {
        product.checkNotDeleted()
        val saved = advertisementContractProductRepository.save(
            AdvertisementContractProduct(
                contractId = checkNotNull(contract.id) { "광고 계약 식별자가 없습니다." },
                productId = checkNotNull(product.id) { "광고 상품 식별자가 없습니다." },
                period = period,
            ),
        )
        return checkNotNull(saved.id) { "계약 상품 식별자가 없습니다." }
    }

    fun removeProduct(contract: AdvertisementContract, contractProductId: Long, now: LocalDateTime) {
        val contractProduct = readLiveProduct(contract, contractProductId)
        contractProduct.delete(now)
        advertisementContractProductRepository.save(contractProduct)
    }

    /** 계약 상품의 게시 종료일만 바꾼다(계약 연장·단축). 광고 노출 기간은 바꾸지 않는다. */
    fun changeProductEndDate(contract: AdvertisementContract, contractProductId: Long, endDate: LocalDate) {
        val contractProduct = readLiveProduct(contract, contractProductId)
        contractProduct.changeEndDate(endDate)
        advertisementContractProductRepository.save(contractProduct)
    }

    /**
     * 계약 상품의 비즈니스 리포트, CSV, PDF 노출 설정과 집계 기간을 바꾸고 저장한 값을 돌려준다.
     * 비즈니스 리포트를 끄면 CSV, PDF는 무엇을 보내든 꺼진 값이다. 집계 기간을 둘 다 비우면 상품 기간으로 센다. 호출하는 쪽이 계약을 잠그고 부른다.
     */
    fun changeProductReportSettings(
        contract: AdvertisementContract,
        contractProductId: Long,
        businessReportVisible: Boolean,
        csvDownloadVisible: Boolean,
        pdfDownloadVisible: Boolean,
        reportStartDate: LocalDate? = null,
        reportEndDate: LocalDate? = null,
    ): AdvertisementContractReportSettings {
        val contractProduct = readLiveProduct(contract, contractProductId)
        contractProduct.changeReportSettings(businessReportVisible, csvDownloadVisible, pdfDownloadVisible, reportStartDate, reportEndDate)
        return advertisementContractProductRepository.save(contractProduct).reportSettings
    }

    private fun readLiveProduct(contract: AdvertisementContract, contractProductId: Long): AdvertisementContractProduct =
        advertisementContractProductRepository.findByIdAndContractIdAndDeletedAtIsNull(
            contractProductId,
            checkNotNull(contract.id) { "광고 계약 식별자가 없습니다." },
        ) ?: throw EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND)

    /**
     * 비즈니스 공고의 검수 상태가 바뀌면 그 공고의 계약 상태를 맞춘다. 검수 상태를 바꾸는 쪽이 같은 트랜잭션에서 부른다.
     *
     * 계약이 없으면 건너뛴다. 이관 SQL을 적용하기 전에 등록된 공고가 그렇고, 이관이 나중에 현재 검수 상태로 계약을 만든다.
     */
    fun followReview(promotionTarget: AdvertisementContractPromotionTarget, targetId: Long, reviewStatus: ContentReviewStatus) {
        val contract = advertisementContractRepository.findBySourceAndPromotionTargetAndTargetId(
            AdvertisementContractSource.COMPANY_POSTING,
            promotionTarget,
            targetId,
        )
        if (contract == null) {
            log.warn("비즈니스 공고 계약이 없어 검수 상태를 맞추지 않습니다. target={}, targetId={}", promotionTarget, targetId)
            return
        }
        contract.followReview(reviewStatus)
        advertisementContractRepository.save(contract)
    }

    companion object {
        private val log = LoggerFactory.getLogger(AdvertisementContractManager::class.java)
    }
}
