package com.ogonggo.core.user.implement

import com.ogonggo.core.user.domain.CompanyProfile
import com.ogonggo.core.user.implement.dto.CompanyProfileDto
import com.ogonggo.core.user.persistence.CompanyProfileJpaRepository
import org.springframework.stereotype.Component

@Component
class CompanyProfileReader internal constructor(
    private val companyProfileRepository: CompanyProfileJpaRepository,
) {

    /** 기업 회원의 기업 정보를 읽는다. 일반 회원에게는 행이 없으므로 null을 반환한다. */

    fun read(userId: Long): CompanyProfileDto? =
        companyProfileRepository.findByUserId(userId)?.let(CompanyProfileDto::from)

    /** 여러 기업 회원의 기업 정보를 사용자 식별자로 묶어 읽는다. 기업 정보가 없는 회원은 결과에 없다. */
    fun readAll(userIds: Collection<Long>): Map<Long, CompanyProfileDto> =
        if (userIds.isEmpty()) {
            emptyMap()
        } else {
            companyProfileRepository.findAllByUserIdIn(userIds)
                .associate { profile -> profile.userId to CompanyProfileDto.from(profile) }
        }
}
