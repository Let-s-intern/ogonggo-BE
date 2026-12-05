package com.ogonggo.adminapi.salesboard.implement

import com.ogonggo.adminapi.saleslead.implement.SalesLeadCustomerFields
import com.ogonggo.adminapi.salesboard.implement.dto.SalesBoardCardDto
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractReader
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractProductDto
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.customer.implement.dto.CustomerContractDto
import com.ogonggo.core.customer.implement.dto.CustomerContractOwnerDto
import com.ogonggo.core.customer.implement.dto.CustomerOverviewDto
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.implement.SalesLeadMemberReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import org.springframework.stereotype.Component

/**
 * 세일즈 보드 카드를 읽는다. 삭제되지 않고 고객사로 보내지 않은 리드와 삭제되지 않은 고객사를 모두 읽어 메모·광고 계약과 함께 묶는다.
 * 리드·고객사가 수백 건 이하(2026-12 기준)라 쪽을 나누지 않고 한 번에 읽으며, 거르기는 Business Service가 메모리에서 한다.
 */
@Component
class SalesBoardCardReader(
    private val salesLeadReader: SalesLeadReader,
    private val salesLeadMemberReader: SalesLeadMemberReader,
    private val customerReader: CustomerReader,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val advertisementContractReader: AdvertisementContractReader,
) {

    fun readAll(): List<SalesBoardCardDto> =
        cardsOf(salesLeadReader.readAllActive(), customerReader.readOverviews(CustomerManagementSearchCondition()))

    /** 카드 한 장. 없거나 삭제했거나 고객사로 보낸 리드면 그 대상의 404다. */
    fun read(targetType: SalesTimelineNoteTargetType, targetId: Long): SalesBoardCardDto = when (targetType) {
        SalesTimelineNoteTargetType.SALES_LEAD -> cardsOf(listOf(salesLeadReader.read(targetId)), emptyList()).single()
        SalesTimelineNoteTargetType.CUSTOMER -> {
            val overview = customerReader.readDetail(customerReader.read(targetId)).overview
            cardsOf(emptyList(), listOf(overview)).single()
        }
    }

    private fun cardsOf(salesLeads: List<SalesLead>, customers: List<CustomerOverviewDto>): List<SalesBoardCardDto> {
        val leadIds = salesLeads.map { checkNotNull(it.id) }
        val customerIds = customers.map { checkNotNull(it.customer.id) }
        val linkedUserIds = salesLeadMemberReader.readLinkedUserIds(leadIds)
        val leadContracts = customerReader.readPeopleContracts(
            salesLeads.map { CustomerContractOwnerDto(SalesLeadCustomerFields.emailOf(it), linkedUserIds[it.id]) },
        )
        val leadNotes = salesTimelineNoteReader.readAllOf(SalesTimelineNoteTargetType.SALES_LEAD, leadIds).groupBy { it.targetId }
        val customerNotes = salesTimelineNoteReader.readAllOf(SalesTimelineNoteTargetType.CUSTOMER, customerIds).groupBy { it.targetId }
        val contractIds = (leadContracts.flatten() + customers.flatMap { it.contracts })
            .filter { it.status != AdvertisementContractStatus.REJECTED }
            .map { it.contractId }
        val products = advertisementContractReader.readProductsByContractIds(contractIds)

        val leadCards = salesLeads.zip(leadContracts) { salesLead, contracts ->
            val salesLeadId = checkNotNull(salesLead.id)
            leadCard(salesLead, linkedUserIds.containsKey(salesLeadId), leadNotes[salesLeadId].orEmpty(), contracts, products)
        }
        val customerCards = customers.map { overview ->
            customerCard(overview, customerNotes[overview.customer.id].orEmpty(), products)
        }
        return leadCards + customerCards
    }

    private fun leadCard(
        salesLead: SalesLead,
        memberLinked: Boolean,
        notes: List<SalesTimelineNote>,
        contracts: List<CustomerContractDto>,
        products: Map<Long, List<AdvertisementContractProductDto>>,
    ) = SalesBoardCardDto(
        targetType = SalesTimelineNoteTargetType.SALES_LEAD,
        targetId = checkNotNull(salesLead.id),
        companyName = salesLead.companyName,
        name = salesLead.name,
        title = salesLead.title,
        stage = CustomerStage.INITIAL,
        leadStage = salesLead.stage,
        source = salesLead.source?.let { source -> CustomerSource.entries.firstOrNull { it.name == source.name } },
        category = salesLead.category?.let { category -> CustomerCategory.entries.firstOrNull { it.name == category.name } },
        managerUserId = salesLead.managerUserId,
        memberLinked = memberLinked,
        registeredAt = salesLead.createdAt,
        notes = notes,
        contracts = contracts,
        productsByContract = products.filterKeys { contractId -> contracts.any { it.contractId == contractId } },
    )

    private fun customerCard(
        overview: CustomerOverviewDto,
        notes: List<SalesTimelineNote>,
        products: Map<Long, List<AdvertisementContractProductDto>>,
    ): SalesBoardCardDto {
        val customer = overview.customer
        return SalesBoardCardDto(
            targetType = SalesTimelineNoteTargetType.CUSTOMER,
            targetId = checkNotNull(customer.id),
            companyName = customer.companyName,
            name = customer.name,
            title = customer.title,
            stage = customer.stage,
            leadStage = null,
            source = customer.source,
            category = customer.category,
            managerUserId = customer.managerUserId,
            memberLinked = overview.linkedMember != null,
            registeredAt = customer.createdAt,
            notes = notes,
            contracts = overview.contracts,
            productsByContract = products.filterKeys { contractId -> overview.contracts.any { it.contractId == contractId } },
        )
    }
}
