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

    /** CSV 가져오기처럼 여러 행을 한 번에 넣는다. 중복 판단은 호출하는 쪽이 이미 했다. */
    fun appendAll(dtos: List<CustomerFieldsDto>): List<Customer> = customerRepository.saveAll(
        dtos.map {
            Customer(
                companyName = it.companyName,
                name = it.name,
                title = it.title,
                email = it.email,
                phone = it.phone,
                source = it.source,
                category = it.category,
                managerUserId = it.managerUserId,
                memo = it.memo,
            )
        },
    )
}
