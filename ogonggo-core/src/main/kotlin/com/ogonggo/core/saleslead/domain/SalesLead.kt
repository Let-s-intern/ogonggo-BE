package com.ogonggo.core.saleslead.domain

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
import java.time.LocalDateTime

/**
 * 운영자가 관리자 콘솔에서 관리하는 영업 리드다. 한 행이 담당자 한 명이며, 담당자를 아직 모르면 회사명만 둔다.
 *
 * 회사는 행마다 글자로만 가진다. 담당자마다 이메일이 다르고 회사명 표기가 제각각이라 같은 회사로 묶을 기준이 없어서다.
 * 오공고 기업 회원과는 브릿지(`sales_lead_member_link`)로만 잇는다.
 *
 * 고객사로 보내면(2026-12-05, LC-3704) 새 고객사를 [customerId]로 가리키고 리드 목록·조회에서 빠진다.
 * 다음 액션은 타임라인 예정 메모로 옮겼다.
 *
 * 테이블 이름 `lead`는 MySQL 8 예약어(윈도 함수)라 `sales_lead`로 둔다.
 */
@Entity
@Table(
    name = "sales_lead",
    indexes = [
        Index(name = "idx_sales_lead_contact", columnList = "contact"),
    ],
)
class SalesLead internal constructor(
    companyName: String,
    name: String?,
    title: String?,
    contactChannel: SalesLeadContactChannel?,
    contact: String?,
    source: SalesLeadSource?,
    category: SalesLeadCategory?,
    websiteUrl: String?,
    businessNumber: String?,
    stage: SalesLeadStage,
    managerUserId: Long?,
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

    @Column(name = "manager_user_id")
    var managerUserId: Long? = managerUserId /* 담당 관리자(users.id) */
        protected set

    @Column(name = "memo", columnDefinition = "TEXT")
    var memo: String? = memo /* 메모 */
        protected set

    @Column(name = "customer_id")
    var customerId: Long? = null /* 보낸 고객사 식별자. 없으면 아직 리드다 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(companyName, name, title, contact, websiteUrl, businessNumber, managerUserId)
    }

    /** 리드 정보를 통째로 바꾼다. 넘어오지 않은(null) 선택 값은 지운다. 단계는 [changeStage]로만 바꾼다. */
    fun replace(
        companyName: String,
        name: String?,
        title: String?,
        contactChannel: SalesLeadContactChannel?,
        contact: String?,
        source: SalesLeadSource?,
        category: SalesLeadCategory?,
        websiteUrl: String?,
        businessNumber: String?,
        managerUserId: Long?,
        memo: String?,
    ) {
        checkEditable()
        validate(companyName, name, title, contact, websiteUrl, businessNumber, managerUserId)
        this.companyName = companyName
        this.name = name
        this.title = title
        this.contactChannel = contactChannel
        this.contact = contact
        this.source = source
        this.category = category
        this.websiteUrl = websiteUrl
        this.businessNumber = businessNumber
        this.managerUserId = managerUserId
        this.memo = memo
    }

    /** 단계를 바꾸고 이전 단계를 돌려준다. 같은 단계면 그대로다. */
    fun changeStage(stage: SalesLeadStage): SalesLeadStage {
        checkEditable()
        val previous = this.stage
        this.stage = stage
        return previous
    }

    /** 고객사로 보낸다. 한 번만 보낼 수 있다. */
    fun convertTo(customerId: Long) {
        checkEditable()
        require(customerId > 0) { "고객사 식별자는 양수여야 합니다." }
        this.customerId = customerId
    }

    private fun checkEditable() {
        check(deletedAt == null) { "삭제된 리드는 바꿀 수 없습니다." }
        check(customerId == null) { "고객사로 보낸 리드는 바꿀 수 없습니다." }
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
        const val MAX_WEBSITE_URL_LENGTH = 2048
        const val MAX_BUSINESS_NUMBER_LENGTH = 20
    }
}

private fun validate(
    companyName: String,
    name: String?,
    title: String?,
    contact: String?,
    websiteUrl: String?,
    businessNumber: String?,
    managerUserId: Long?,
) {
    require(companyName.isNotBlank() && companyName.length <= SalesLead.MAX_COMPANY_NAME_LENGTH) {
        "회사명은 1자 이상 ${SalesLead.MAX_COMPANY_NAME_LENGTH}자 이하여야 합니다."
    }
    requireOptional(name, SalesLead.MAX_NAME_LENGTH, "담당자 이름")
    requireOptional(title, SalesLead.MAX_TITLE_LENGTH, "직함")
    requireOptional(contact, SalesLead.MAX_CONTACT_LENGTH, "연락처")
    requireOptional(websiteUrl, SalesLead.MAX_WEBSITE_URL_LENGTH, "웹사이트")
    requireOptional(businessNumber, SalesLead.MAX_BUSINESS_NUMBER_LENGTH, "사업자등록번호")
    require(managerUserId == null || managerUserId > 0) { "담당 관리자 식별자는 양수여야 합니다." }
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 호출하는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
