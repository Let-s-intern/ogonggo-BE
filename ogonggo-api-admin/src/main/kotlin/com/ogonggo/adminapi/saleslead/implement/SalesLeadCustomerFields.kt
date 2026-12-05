package com.ogonggo.adminapi.saleslead.implement

import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.customer.domain.Customer
import com.ogonggo.core.customer.domain.CustomerCategory
import com.ogonggo.core.customer.domain.CustomerSource
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.saleslead.domain.SalesLead
import com.ogonggo.core.saleslead.domain.SalesLeadContactChannel

/**
 * 리드를 고객사로 보낼 때 만들 고객사 값이다(2026-12-05, LC-3704).
 *
 * 회사명·이름·직함·출처·카테고리·담당자·메모는 그대로 옮긴다. 연락처는 채널이 이메일이면 이메일 칸으로, 전화면 전화 칸으로 옮긴다.
 * 고객사 칸에 들어가지 않는 연락처(링크드인 등)와 웹사이트·사업자등록번호는 메모 끝에 한 줄씩 붙인다.
 */
object SalesLeadCustomerFields {

    fun of(salesLead: SalesLead): CustomerFieldsDto {
        val email = emailOf(salesLead)
        val phone = phoneOf(salesLead)
        val contactLine = salesLead.contact
            ?.takeIf { email == null && phone == null }
            ?.let { contact -> "연락처(${salesLead.contactChannel?.desc ?: "채널 없음"}): $contact" }
        val memo = listOfNotNull(
            salesLead.memo,
            contactLine,
            salesLead.websiteUrl?.let { "웹사이트: $it" },
            salesLead.businessNumber?.let { "사업자등록번호: $it" },
        ).joinToString("\n").takeIf { it.isNotEmpty() }
        return CustomerFieldsDto(
            companyName = salesLead.companyName,
            name = salesLead.name,
            title = salesLead.title,
            email = email,
            phone = phone,
            source = salesLead.source?.let { source -> CustomerSource.entries.firstOrNull { it.name == source.name } },
            category = salesLead.category?.let { category -> CustomerCategory.entries.firstOrNull { it.name == category.name } },
            managerUserId = salesLead.managerUserId,
            memo = memo,
        )
    }

    /** 이메일 채널이고 이메일 모양이면 이메일. 리드 상세의 이메일 칸에도 쓴다. */
    fun emailOf(salesLead: SalesLead): String? = salesLead.contact
        ?.takeIf { salesLead.contactChannel == SalesLeadContactChannel.EMAIL }
        ?.trim()
        ?.takeIf { CompanyIdentity.normalizeEmail(it) != null && it.length <= Customer.MAX_EMAIL_LENGTH }

    /** 전화 채널이고 고객사 전화 칸에 들어가면 전화번호. 리드 상세의 전화 칸에도 쓴다. */
    fun phoneOf(salesLead: SalesLead): String? = salesLead.contact
        ?.takeIf { salesLead.contactChannel == SalesLeadContactChannel.PHONE }
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.length <= Customer.MAX_PHONE_LENGTH }
}
