package com.ogonggo.adminapi.advertisementcontract.business

import com.ogonggo.adminapi.salesdeal.implement.SalesDealChangeNoteAppender
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractProductPeriod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSearchCondition
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractAppender
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractTargetManager
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractTargetReader
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractAdminAppendDto
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductReader
import com.ogonggo.core.salesdeal.implement.SalesDealManager
import com.ogonggo.core.salesdeal.implement.SalesDealReader
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class AdminAdvertisementContractService(
    private val advertisementContractReader: AdvertisementContractReader,
    private val advertisementContractAppender: AdvertisementContractAppender,
    private val advertisementContractManager: AdvertisementContractManager,
    private val advertisementProductReader: AdvertisementProductReader,
    private val advertisementContractTargetReader: AdvertisementContractTargetReader,
    private val advertisementContractTargetManager: AdvertisementContractTargetManager,
    private val salesDealReader: SalesDealReader,
    private val salesDealManager: SalesDealManager,
    private val salesDealChangeNoteAppender: SalesDealChangeNoteAppender,
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val clock: Clock,
) {

    /**
     * 세일즈가 협의를 마친 계약을 승인 상태로 만들고 상품을 붙인다(2026-12-11, LC-3730). 상품은 상품 추가와 같은 규칙이다
     * (게시 기간 400 `ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID`, 없거나 지운 상품 404 `ADVERTISEMENT_PRODUCT_NOT_FOUND`).
     *
     * 딜을 주면 같은 트랜잭션에서 그 딜에 연결하고 딜 변경 메모를 남긴다. 회원은 그 딜의 리드에 연결한 오공고 회원이고 없으면 비운다.
     * 딜이 없거나 지웠으면 404 `SALES_DEAL_NOT_FOUND`, 딜의 리드를 지웠으면 404 `SALES_LEAD_NOT_FOUND`,
     * 딜에 이미 계약이 있으면 409 `SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED`이고 아무것도 만들지 않는다.
     */
    @Transactional
    fun createContract(adminUserId: Long, command: AdminAdvertisementContractCreateCommand): Long {
        val periods = command.products.map { AdvertisementContractProductPeriod(it.startDate, it.endDate) }
        val salesDeal = command.salesDealId?.let(salesDealReader::readForUpdate)
        val userId = salesDeal?.let {
            salesLeadReader.read(it.salesLeadId)
            salesLeadMemberReader.readLinkedUserId(it.salesLeadId)
        }
        val products = command.products.map { it.productId }.distinct().sorted()
            .associateWith(advertisementProductReader::readForUpdate)

        val contractId = advertisementContractAppender.appendForAdmin(
            AdvertisementContractAdminAppendDto(
                userId = userId,
                promotionTarget = command.promotionTarget,
                companyName = command.companyName,
                contractName = command.contractName,
                recruitmentTitle = command.recruitmentTitle,
                recruitmentUrl = command.recruitmentUrl,
                managerName = command.managerName,
                email = command.email,
                phoneNumber = command.phoneNumber,
                paymentAmount = command.paymentAmount,
                paid = command.paid,
                paidDate = command.paidDate,
            ),
        )
        val contract = advertisementContractReader.readForUpdate(contractId)
        command.products.zip(periods).forEach { (product, period) ->
            advertisementContractManager.addProduct(contract, products.getValue(product.productId), period)
        }
        salesDeal?.let {
            val before = it.state()
            salesDealManager.linkAdvertisementContract(it, contractId)
            salesDealChangeNoteAppender.appendChanged(before, it, adminUserId)
        }
        return contractId
    }

    @Transactional(readOnly = true)
    fun getContracts(
        condition: AdvertisementContractSearchCondition,
        page: Int,
        size: Int,
    ): AdminAdvertisementContractPageResult {
        val result = advertisementContractReader.readPage(condition, page, size)
        return AdminAdvertisementContractPageResult.from(result)
    }

    @Transactional(readOnly = true)
    fun getContract(contractId: Long): AdminAdvertisementContractDetailResult {
        val contract = advertisementContractReader.read(contractId)
        val products = advertisementContractReader.readProducts(contractId)
        val targets = advertisementContractTargetReader.readTargets(contract)
        return AdminAdvertisementContractDetailResult.from(contract, products, targets)
    }

    @Transactional
    fun changeStatus(contractId: Long, status: AdvertisementContractStatus) {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractManager.changeStatus(contract, status)
    }

    /** 결제 금액, 결제 완료, 결제일을 함께 바꾼다(2026-12-14, LC-3740). */
    @Transactional
    fun changePayment(contractId: Long, paymentAmount: Int?, paid: Boolean, paidDate: LocalDate?) {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractManager.changePayment(contract, paymentAmount, paid, paidDate)
    }

    @Transactional
    fun addProduct(contractId: Long, productId: Long, startDate: LocalDate, endDate: LocalDate): Long {
        val period = AdvertisementContractProductPeriod(startDate, endDate)
        val contract = advertisementContractReader.readForUpdate(contractId)
        val product = advertisementProductReader.readForUpdate(productId)
        return advertisementContractManager.addProduct(contract, product, period)
    }

    @Transactional
    fun changeProductEndDate(contractId: Long, contractProductId: Long, endDate: LocalDate): Long {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractManager.changeProductEndDate(contract, contractProductId, endDate)
        return contractProductId
    }

    @Transactional
    fun removeProduct(contractId: Long, contractProductId: Long) {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractManager.removeProduct(contract, contractProductId, LocalDateTime.now(clock))
    }

    @Transactional
    fun addTarget(contractId: Long, targetType: AdvertisementContractPromotionTarget, targetId: Long) {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractTargetManager.add(contract, targetType, targetId)
    }

    @Transactional
    fun removeTarget(contractId: Long, targetType: AdvertisementContractPromotionTarget, targetId: Long) {
        val contract = advertisementContractReader.readForUpdate(contractId)
        advertisementContractTargetManager.remove(contract, targetType, targetId, LocalDateTime.now(clock))
    }
}
