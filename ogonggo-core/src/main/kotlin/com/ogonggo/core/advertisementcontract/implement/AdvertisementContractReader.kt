package com.ogonggo.core.advertisementcontract.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSearchCondition
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractPageDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractJpaRepository
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractProductJpaRepository
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractQueryRepository
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductReader
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.paging.validatePageRequest
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

@Component
class AdvertisementContractReader internal constructor(
    private val advertisementContractRepository: AdvertisementContractJpaRepository,
    private val advertisementContractQueryRepository: AdvertisementContractQueryRepository,
    private val advertisementContractProductRepository: AdvertisementContractProductJpaRepository,
    private val advertisementProductReader: AdvertisementProductReader,
) {

    fun read(contractId: Long): AdvertisementContract =
        advertisementContractRepository.findById(contractId).orElse(null)
            ?: throw EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_NOT_FOUND)

    /**
     * 회원의 계약이다. 광고 신청 폼 계약과 비즈니스 공고 계약을 모두 본다.
     * 다른 회원의 계약은 없는 계약과 같이 404다. 있다는 사실을 남에게 알리지 않기 위해서다.
     */
    fun readOwnedBy(userId: Long, contractId: Long): AdvertisementContract =
        advertisementContractRepository.findByIdAndUserId(contractId, userId)
            ?: throw EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_NOT_FOUND)

    /** 회원의 모든 계약이다. 대시보드의 진행 중 광고처럼 계약을 가로질러 볼 때 쓴다. */
    fun readAllOwnedBy(userId: Long): List<AdvertisementContract> = advertisementContractRepository.findAllByUserId(userId)

    /** 상태·결제 금액을 바꾸거나 상품을 붙일 계약을 잠가 읽는다. 호출한 서비스의 트랜잭션 안에서 부른다. */
    fun readForUpdate(contractId: Long): AdvertisementContract =
        advertisementContractRepository.findForUpdate(contractId)
            ?: throw EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_NOT_FOUND)

    /** 비즈니스 공고의 계약이다. 이관 전에 등록된 공고는 계약이 없을 수 있다. */
    fun readOfCompanyPosting(promotionTarget: AdvertisementContractPromotionTarget, targetId: Long): AdvertisementContract? =
        advertisementContractRepository.findBySourceAndPromotionTargetAndTargetId(
            AdvertisementContractSource.COMPANY_POSTING,
            promotionTarget,
            targetId,
        )

    /** 노출 목록의 광고주처럼 여러 계약을 한 번에 붙일 때 쓴다. */
    fun readAllByIds(contractIds: Collection<Long>): Map<Long, AdvertisementContract> =
        if (contractIds.isEmpty()) emptyMap()
        else advertisementContractRepository.findAllByIdIn(contractIds.toSet()).associateBy { checkNotNull(it.id) }

    /** 최근에 생긴 계약부터 준다. */
    fun readPage(condition: AdvertisementContractSearchCondition, page: Int, size: Int): AdvertisementContractPageDto {
        validatePageRequest(page, size)
        val result = advertisementContractQueryRepository.findPage(condition, PageRequest.of(page, size))
        advertisementContractQueryRepository.initializeCategories(result.content.map { checkNotNull(it.id) })
        return AdvertisementContractPageDto(
            advertisementContracts = result.content,
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    /** 계약에 붙인 상품을 붙인 순서로 준다. 계약에서 뺀 상품은 주지 않는다. */
    fun readProducts(contractId: Long): List<AdvertisementContractProductDto> {
        val contractProducts = advertisementContractProductRepository.findAllByContractIdAndDeletedAtIsNullOrderByIdAsc(contractId)
        val products = advertisementProductReader.readAllByIds(contractProducts.map { it.productId })
        return contractProducts.map {
            AdvertisementContractProductDto.of(
                contractProduct = it,
                product = checkNotNull(products[it.productId]) { "계약에 붙인 광고 상품이 없습니다." },
            )
        }
    }

    /** 여러 계약의 상품을 계약별로, 붙인 순서로 준다. 계약에서 뺀 상품은 주지 않고, 상품이 없는 계약은 맵에 없다. */
    fun readProductsByContractIds(contractIds: Collection<Long>): Map<Long, List<AdvertisementContractProductDto>> {
        if (contractIds.isEmpty()) return emptyMap()
        val contractProducts = contractIds.distinct().chunked(CHUNK_SIZE)
            .flatMap(advertisementContractProductRepository::findAllByContractIdInAndDeletedAtIsNullOrderByIdAsc)
        val products = advertisementProductReader.readAllByIds(contractProducts.map { it.productId }.distinct())
        return contractProducts.groupBy({ it.contractId }) {
            AdvertisementContractProductDto.of(
                contractProduct = it,
                product = checkNotNull(products[it.productId]) { "계약에 붙인 광고 상품이 없습니다." },
            )
        }
    }

    private companion object {
        const val CHUNK_SIZE = 500
    }
}
