package com.ogonggo.core.customer.implement

import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.customer.persistence.CustomerJpaRepository
import org.springframework.stereotype.Component

@Component
class CustomerAppender internal constructor(
    private val customerRepository: CustomerJpaRepository,
) {

    /** 같은 회사 사람 추가도 회사명을 채워 이걸로 만든다. 중복은 막지 않는다. */
    fun append(dto: CustomerFieldsDto): Customer = customerRepository.save(
        Customer(
            companyName = dto.companyName,
            name = dto.name,
            title = dto.title,
            email = dto.email,
            phone = dto.phone,
            source = dto.source,
            category = dto.category,
            managerUserId = dto.managerUserId,
            memo = dto.memo,
        ),
    )
}
