package com.ogonggo.core.customer.implement.dto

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
    val recruitmentTitle: String,
    /** 신청 때 적은 예정 예산. 없을 수 있다. */
    val budgetAmount: Int?,
    /** 협의로 정한 실제 결제 금액. 없을 수 있다. */
    val paymentAmount: Int?,
    val registeredAt: LocalDateTime,
)

/**
 * 고객사 담당자 한 명과 조회할 때 센 값이다.
 * 진행 중 딜은 등록 역순이고, 누적 거래액은 승인한 계약의 결제 금액 합이다.
 */
data class CustomerOverviewDto(
    val customer: Customer,
    val joined: Boolean,
    val linkedMember: CustomerMemberDto?,
    val activeDeals: List<CustomerContractDto>,
    val totalPaymentAmount: Long,
)

/**
 * 고객사 회사 단위 한 줄이다. 법인 표기·공백을 뺀 회사명이 같은 담당자를 한 회사로 묶는다.
 * 가입·진행 중 딜·총 결제액은 목록의 검색어·담당자 조건과 관계없이 그 회사의 모든 담당자로 센다.
 * [contacts]만 검색어·담당자 조건에 맞는 담당자이고 등록 역순이다.
 */
data class CustomerCompanyOverviewDto(
    /** 회사를 가리키는 값. 법인 표기·공백을 뺀 소문자 회사명이고, 그 결과가 비면 `#`과 담당자 식별자라 그 담당자 혼자 한 회사가 된다. */
    val companyKey: String,
    /** 대표 표기. 가장 많이 적힌 표기이고, 같으면 가장 먼저 등록된 표기다. */
    val companyName: String,
    /** 이 회사의 담당자 수(삭제되지 않은 전체). */
    val contactCount: Int,
    /** 담당자 중 한 명이라도 오공고에 가입했으면 true. */
    val joined: Boolean,
    /** 담당자들의 진행 중 계약 수. 같은 계약은 한 번만 센다. */
    val activeDealCount: Int,
    /** 담당자들의 승인 계약 결제 금액 합. 같은 계약은 한 번만 더한다. */
    val totalPaymentAmount: Long,
    val contacts: List<Customer>,
)

data class CustomerCompanyPageDto(
    val items: List<CustomerCompanyOverviewDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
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
