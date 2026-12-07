package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.companyname.domain.CompanyIdentity

/**
 * 리드·고객사의 같은 사람 규칙이다(2026-12-07, LC-3707). CSV 가져오기의 중복 판단과 비즈니스 회원 일괄 추가가 쓴다.
 * 프론트의 가져오기 미리보기도 같은 규칙으로 맞춰 보므로 바꿀 때 함께 바꾼다.
 *
 * - 이메일이 둘 다 있고 같으면(앞뒤 공백·대소문자 무시) 같은 사람이다.
 * - 아니면 회사명([CompanyIdentity.normalizeCompanyName])과 이름(앞뒤 공백·대소문자 무시)이 둘 다 같으면 같은 사람이다.
 *   이름이 비면 회사명만으로는 같다고 보지 않는다.
 */
data class SalesLeadPersonKey(
    val email: String?,
    val companyAndName: Pair<String, String>?,
) {
    companion object {
        fun of(email: String?, companyName: String, name: String?): SalesLeadPersonKey {
            val normalizedName = name?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val normalizedCompany = CompanyIdentity.normalizeCompanyName(companyName).takeIf { it.isNotEmpty() }
            return SalesLeadPersonKey(
                email = email?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
                companyAndName = if (normalizedName != null && normalizedCompany != null) normalizedCompany to normalizedName else null,
            )
        }

        fun of(salesLead: SalesLead): SalesLeadPersonKey = of(salesLead.email, salesLead.companyName, salesLead.name)
    }
}

/**
 * 같은 사람 규칙으로 찾는 색인. 같은 키에 여럿이 들어오면 먼저 넣은 것을 지킨다.
 * 등록 순서대로 넣으면 여럿 맞을 때 가장 먼저 등록된 것을 찾는다.
 */
class SalesLeadPersonIndex<T : Any> {
    private val byEmail = mutableMapOf<String, T>()
    private val byCompanyAndName = mutableMapOf<Pair<String, String>, T>()

    fun put(key: SalesLeadPersonKey, item: T) {
        key.email?.let { byEmail.putIfAbsent(it, item) }
        key.companyAndName?.let { byCompanyAndName.putIfAbsent(it, item) }
    }

    /** 이메일로 먼저 찾고, 없으면 회사명·이름으로 찾는다. */
    fun find(key: SalesLeadPersonKey): T? =
        key.email?.let(byEmail::get) ?: key.companyAndName?.let(byCompanyAndName::get)

    companion object {
        fun <T : Any> of(items: List<T>, keyOf: (T) -> SalesLeadPersonKey): SalesLeadPersonIndex<T> =
            SalesLeadPersonIndex<T>().apply { items.forEach { put(keyOf(it), it) } }
    }
}
