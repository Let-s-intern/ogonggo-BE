package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 운영자가 관리자 콘솔에서 관리하는 영업 리드다. 한 행이 담당자 한 명이며, 담당자를 아직 모르면 회사명만 둔다.
 *
 * 세일즈·고객사·오공고 기업 회원과 연관을 두지 않는다(2026-11-30 결정). 회사도 행마다 글자로만 가진다.
 * 담당자마다 이메일이 다르고 회사명 표기가 제각각이라 지금은 같은 회사로 묶을 기준이 없어서다.
 *
 * 연락처는 두 갈래다. 이메일(`email`)과 전화(`phone`)는 각각 한 칸이고, 연락 채널(`contactChannel`)과 연락처(`contact`)는
 * 링크드인 URL 같은 그 밖의 연락 수단을 위해 남겼다(2026-12-02). 이메일·전화는 연락 채널과 상관없이 둘 다 가질 수 있다.
 *
 * 테이블 이름 `lead`는 MySQL 8 예약어(윈도 함수)라 `sales_lead`로 둔다.
 */
@Entity
@Table(
    name = "sales_lead",
    indexes = [
        Index(name = "idx_sales_lead_contact", columnList = "contact"),
        Index(name = "idx_sales_lead_email", columnList = "email"),
    ],
)
class SalesLead internal constructor(
    companyName: String,
    name: String?,
    title: String?,
    contactChannel: SalesLeadContactChannel?,
    contact: String?,
    email: String?,
    phone: String?,
    source: SalesLeadSource?,
    category: SalesLeadCategory?,
    websiteUrl: String?,
    businessNumber: String?,
    stage: SalesLeadStage,
    nextActionDate: LocalDate?,
    nextAction: String?,
    memo: String?,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 리드 식별자 */
        protected set

    @Column(name = "company_name", nullable = false, length = MAX_COMPANY_NAME_LENGTH)
    var companyName: String = companyName /* 회사명. 받은 표기 그대로 */
        protected set

    @Column(name = "name", length = MAX_NAME_LENGTH)
    var name: String? = name /* 담당자 이름. 회사만 있는 리드면 없다 */
        protected set

    @Column(name = "title", length = MAX_TITLE_LENGTH)
    var title: String? = title /* 직함 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_channel", length = 20)
    var contactChannel: SalesLeadContactChannel? = contactChannel /* 연락 채널 */
        protected set

    @Column(name = "contact", length = MAX_CONTACT_LENGTH)
    var contact: String? = contact /* 연락처 또는 프로필 URL */
        protected set

    @Column(name = "email", length = MAX_EMAIL_LENGTH)
    var email: String? = email /* 이메일 */
        protected set

    @Column(name = "phone", length = MAX_PHONE_LENGTH)
    var phone: String? = phone /* 전화번호. 받은 그대로 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 30)
    var source: SalesLeadSource? = source /* 출처 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 30)
    var category: SalesLeadCategory? = category /* 회사 분류 */
        protected set

    @Column(name = "website_url", length = MAX_WEBSITE_URL_LENGTH)
    var websiteUrl: String? = websiteUrl /* 회사 웹사이트 */
        protected set

    @Column(name = "business_number", length = MAX_BUSINESS_NUMBER_LENGTH)
    var businessNumber: String? = businessNumber /* 사업자등록번호. 받은 그대로 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 20)
    var stage: SalesLeadStage = stage /* 영업 단계 */
        protected set

    @Column(name = "next_action_date")
    var nextActionDate: LocalDate? = nextActionDate /* 다음 액션일 */
        protected set

    @Column(name = "next_action", length = MAX_NEXT_ACTION_LENGTH)
    var nextAction: String? = nextAction /* 다음 액션 내용 */
        protected set

    @Column(name = "memo", columnDefinition = "TEXT")
    var memo: String? = memo /* 메모 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(companyName, name, title, contact, email, phone, websiteUrl, businessNumber, nextAction)
    }

    /** 리드 정보를 통째로 바꾼다. 넘어오지 않은(null) 선택 값은 지운다. */
    fun replace(
        companyName: String,
        name: String?,
        title: String?,
        contactChannel: SalesLeadContactChannel?,
        contact: String?,
        email: String?,
        phone: String?,
        source: SalesLeadSource?,
        category: SalesLeadCategory?,
        websiteUrl: String?,
        businessNumber: String?,
        stage: SalesLeadStage,
        nextActionDate: LocalDate?,
        nextAction: String?,
        memo: String?,
    ) {
        check(deletedAt == null) { "삭제된 리드는 수정할 수 없습니다." }
        validate(companyName, name, title, contact, email, phone, websiteUrl, businessNumber, nextAction)
        this.companyName = companyName
        this.name = name
        this.title = title
        this.contactChannel = contactChannel
        this.contact = contact
        this.email = email
        this.phone = phone
        this.source = source
        this.category = category
        this.websiteUrl = websiteUrl
        this.businessNumber = businessNumber
        this.stage = stage
        this.nextActionDate = nextActionDate
        this.nextAction = nextAction
        this.memo = memo
    }

    /** 삭제는 반복해도 최초 삭제 일시를 유지한다. */
    fun delete(now: LocalDateTime) {
        if (deletedAt == null) {
            deletedAt = now
        }
    }

    companion object {
        const val MAX_COMPANY_NAME_LENGTH = 150
        const val MAX_NAME_LENGTH = 50
        const val MAX_TITLE_LENGTH = 50
        const val MAX_CONTACT_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 255
        const val MAX_PHONE_LENGTH = 20
        const val MAX_WEBSITE_URL_LENGTH = 2048
        const val MAX_BUSINESS_NUMBER_LENGTH = 20
        const val MAX_NEXT_ACTION_LENGTH = 100
    }
}

private fun validate(
    companyName: String,
    name: String?,
    title: String?,
    contact: String?,
    email: String?,
    phone: String?,
    websiteUrl: String?,
    businessNumber: String?,
    nextAction: String?,
) {
    require(companyName.isNotBlank() && companyName.length <= SalesLead.MAX_COMPANY_NAME_LENGTH) {
        "회사명은 1자 이상 ${SalesLead.MAX_COMPANY_NAME_LENGTH}자 이하여야 합니다."
    }
    requireOptional(name, SalesLead.MAX_NAME_LENGTH, "담당자 이름")
    requireOptional(title, SalesLead.MAX_TITLE_LENGTH, "직함")
    requireOptional(contact, SalesLead.MAX_CONTACT_LENGTH, "연락처")
    requireOptional(email, SalesLead.MAX_EMAIL_LENGTH, "이메일")
    require(email == null || CompanyIdentity.normalizeEmail(email) != null) { "이메일 형식이 올바르지 않습니다." }
    requireOptional(phone, SalesLead.MAX_PHONE_LENGTH, "전화번호")
    requireOptional(websiteUrl, SalesLead.MAX_WEBSITE_URL_LENGTH, "웹사이트")
    requireOptional(businessNumber, SalesLead.MAX_BUSINESS_NUMBER_LENGTH, "사업자등록번호")
    requireOptional(nextAction, SalesLead.MAX_NEXT_ACTION_LENGTH, "다음 액션")
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 호출하는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
