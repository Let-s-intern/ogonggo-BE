package com.ogonggo.core.customer.implement.dto

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerMemberMatchReason
import com.ogonggo.core.customer.domain.CustomerMemberMatchTarget
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.user.domain.UserStatus
import java.time.LocalDateTime

/** 고객사 등록과 전체 교체에 넣는 값이다. 선택 값의 빈 글자는 넣기 전에 null로 바꾼다. */
data class CustomerFieldsDto(
    val companyName: String,
    val name: String?,
    val title: String?,
    val email: String?,
    val phone: String?,
    val source: CustomerSource?,
    val category: CustomerCategory?,
    val managerUserId: Long?,
    val memo: String?,
)

/** 고객사와 견주거나 연결한 오공고 기업 회원이다. 기업 정보가 없는 계정이면 기업 정보 칸이 null이다. */
data class CustomerMemberDto(
    val userId: Long,
    val email: String?,
    val status: UserStatus,
    val organizationName: String?,
    val managerName: String?,
    val notificationEmail: String?,
) {
    fun toMatchTarget(): CustomerMemberMatchTarget = CustomerMemberMatchTarget(
        email = email,
        notificationEmail = notificationEmail,
        organizationName = organizationName,
        managerName = managerName,
    )
}

/** 고객사 담당자의 광고 계약(딜)이다. 계약은 지우지 않는다. */
data class CustomerContractDto(
    val contractId: Long,
    val userId: Long?,
    val email: String?,
    val status: AdvertisementContractStatus,
    /** 계약이 생긴 경로(광고 신청 폼·비즈니스 공고 등). */
    val source: AdvertisementContractSource,
    val recruitmentTitle: String,
    /** 신청 때 적은 예정 예산. 없을 수 있다. */
    val budgetAmount: Int?,
    /** 협의로 정한 실제 결제 금액. 없을 수 있다. */
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
)

/** 광고 계약을 찾을 사람. 계약 담당자 이메일이 같거나 연결 회원이 신청한 계약이 그 사람의 계약이다. */
data class CustomerContractOwnerDto(
    val email: String?,
    val linkedUserId: Long?,
)

/**
 * 고객사 담당자 한 명과 조회할 때 센 값이다.
 * 계약과 진행 중 딜은 등록 역순이고, 누적 거래액은 승인한 계약의 결제 금액 합이다.
 */
data class CustomerOverviewDto(
    val customer: Customer,
    val joined: Boolean,
    val linkedMember: CustomerMemberDto?,
    /** 이 사람의 광고 계약 전부. */
    val contracts: List<CustomerContractDto>,
    val activeDeals: List<CustomerContractDto>,
    val totalPaymentAmount: Long,
)

data class CustomerPageDto(
    val items: List<CustomerOverviewDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

/** 목록 필터 칩 숫자다. 검색어·담당자 조건을 걸고 센다. */
data class CustomerFilterCountDto(
    val total: Int,
    val joined: Int,
    val notJoined: Int,
    val activeDeal: Int,
)

data class CustomerMemberCandidateDto(
    val member: CustomerMemberDto,
    val reasons: Set<CustomerMemberMatchReason>,
)

/** 고객사 상세. 회원 후보는 연결이 있으면 비어 있다. 같은 회사는 이 담당자를 뺀 등록 역순이다. */
data class CustomerDetailDto(
    val overview: CustomerOverviewDto,
    val memberCandidates: List<CustomerMemberCandidateDto>,
    val sameCompanyCustomers: List<Customer>,
)
