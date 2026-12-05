package com.ogonggo.core.customer.implement

import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerMemberLink
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.customer.persistence.CustomerJpaRepository
import com.ogonggo.core.customer.persistence.CustomerMemberLinkJpaRepository
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class CustomerManager internal constructor(
    private val customerRepository: CustomerJpaRepository,
    private val customerMemberLinkRepository: CustomerMemberLinkJpaRepository,
) {

    fun replace(customer: Customer, dto: CustomerFieldsDto) {
        customer.replace(
            companyName = dto.companyName,
            name = dto.name,
            title = dto.title,
            email = dto.email,
            phone = dto.phone,
            source = dto.source,
            category = dto.category,
            managerUserId = dto.managerUserId,
            memo = dto.memo,
        )
        customerRepository.save(customer)
    }

    /** 단계를 바꾸고 이전 단계를 돌려준다. */
    fun changeStage(customer: Customer, stage: CustomerStage): CustomerStage {
        val previous = customer.changeStage(stage)
        customerRepository.save(customer)
        return previous
    }

    /** 고객사를 지우고 회원 연결도 끊는다. 지운 고객사의 연결은 다시 볼 일이 없다. */
    fun delete(customer: Customer, now: LocalDateTime) {
        customer.delete(now)
        customerRepository.save(customer)
        unlinkMember(checkNotNull(customer.id))
    }

    /** 담당자를 기업 회원과 잇는다. 다른 회원과 이어져 있으면 바꾼다. 같은 담당자를 동시에 바꾸지 않도록 부르는 쪽이 고객사 행을 잠근다. */
    fun linkMember(customerId: Long, userId: Long) {
        val existing = customerMemberLinkRepository.findByCustomerId(customerId)
        if (existing == null) {
            customerMemberLinkRepository.save(CustomerMemberLink(customerId, userId))
        } else {
            existing.changeUser(userId)
            customerMemberLinkRepository.save(existing)
        }
    }

    /** 연결을 끊는다. 연결이 없어도 그대로 끝난다. */
    fun unlinkMember(customerId: Long) {
        customerMemberLinkRepository.findByCustomerId(customerId)?.let(customerMemberLinkRepository::delete)
    }
}
