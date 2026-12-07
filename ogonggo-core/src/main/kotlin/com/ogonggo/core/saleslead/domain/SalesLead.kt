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
 * 운영자가 관리자 콘솔에서 관리하는 영업 리드와 고객사다. 한 행이 담당자 한 명이며, 담당자를 아직 모르면 회사명만 둔다.
 *
 * 리드와 고객사가 이 테이블 하나이고 [kind]로 나눈다(2026-12-07, LC-3705). 구분은 양쪽으로 바꿀 수 있고, 바꿔도 단계는 그대로다.
 * 단계·출처는 세일즈 옵션(`sales_option`)을 [stageOptionId]·[sourceOptionId]로 가리킨다.
 * 연락 수단([contactChannelOptionId])은 2026-12-07(LC-3706)부터 받지도 보이지도 않는다. 되돌릴 수 있게 컬럼과 저장된 값만 남긴다.
 *
 * 이메일과 전화는 각 칸([email], [phone])에 둔다. [contact] 칸은 링크드인·기타 연락처를 둔다.
 *
 * 회사는 행마다 글자로만 가진다. 담당자마다 이메일이 다르고 회사명 표기가 제각각이라 같은 회사로 묶을 기준이 없어서다.
 * 오공고 기업 회원과는 브릿지(`sales_lead_member_link`)로만 잇는다. 다음 액션은 타임라인 예정 메모로 옮겼다.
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
    contactChannelOptionId: Long?,
    contact: String?,
    email: String?,
    phone: String?,
    sourceOptionId: Long?,
    category: SalesLeadCategory?,
    websiteUrl: String?,
    businessNumber: String?,
    kind: SalesLeadKind,
    stageOptionId: Long,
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

    @Column(name = "contact_channel_option_id")
    var contactChannelOptionId: Long? = contactChannelOptionId /* 연락 수단 옵션(sales_option.id). 쓰지 않고 저장된 값만 남김(LC-3706) */
        protected set

    @Column(name = "contact", length = MAX_CONTACT_LENGTH)
    var contact: String? = contact /* 링크드인 프로필 URL 같은 그 밖의 연락처. 이메일·전화는 각 칸에 둔다 */
        protected set

    @Column(name = "email", length = MAX_EMAIL_LENGTH)
    var email: String? = email /* 담당자 이메일 */
        protected set

    @Column(name = "phone", length = MAX_PHONE_LENGTH)
    var phone: String? = phone /* 담당자 전화번호. 받은 표기 그대로 */
        protected set

    @Column(name = "source_option_id")
    var sourceOptionId: Long? = sourceOptionId /* 출처 옵션(sales_option.id) */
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
    @Column(name = "kind", nullable = false, length = 20)
    var kind: SalesLeadKind = kind /* 리드인지 고객사인지 */
        protected set

    @Column(name = "stage_option_id", nullable = false)
    var stageOptionId: Long = stageOptionId /* 영업 단계 옵션(sales_option.id) */
        protected set

    @Column(name = "manager_user_id")
    var managerUserId: Long? = managerUserId /* 담당 관리자(users.id) */
        protected set

    @Column(name = "memo", columnDefinition = "TEXT")
    var memo: String? = memo /* 메모 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(companyName, name, title, contact, email, phone, websiteUrl, businessNumber, managerUserId)
        requireOptionIds(sourceOptionId, contactChannelOptionId)
        requireStageOptionId(stageOptionId)
    }

    /**
     * 리드 정보를 통째로 바꾼다. 넘어오지 않은(null) 선택 값은 지운다. 구분은 [changeKind]로, 단계는 [changeStage]로만 바꾼다.
     * 연락 수단([contactChannelOptionId])은 받지 않으므로 저장된 값을 그대로 둔다.
     */
    fun replace(
        companyName: String,
        name: String?,
        title: String?,
        contact: String?,
        email: String?,
        phone: String?,
        sourceOptionId: Long?,
        category: SalesLeadCategory?,
        websiteUrl: String?,
        businessNumber: String?,
        managerUserId: Long?,
        memo: String?,
    ) {
        checkEditable()
        validate(companyName, name, title, contact, email, phone, websiteUrl, businessNumber, managerUserId)
        requireSourceOptionId(sourceOptionId)
        this.companyName = companyName
        this.name = name
        this.title = title
        this.contact = contact
        this.email = email
        this.phone = phone
        this.sourceOptionId = sourceOptionId
        this.category = category
        this.websiteUrl = websiteUrl
        this.businessNumber = businessNumber
        this.managerUserId = managerUserId
        this.memo = memo
    }

    /** 단계를 바꾸고 이전 단계 옵션 식별자를 돌려준다. 같은 단계면 그대로다. */
    fun changeStage(stageOptionId: Long): Long {
        checkEditable()
        requireStageOptionId(stageOptionId)
        val previous = this.stageOptionId
        this.stageOptionId = stageOptionId
        return previous
    }

    /** 구분을 바꾸고 이전 구분을 돌려준다. 리드에서 고객사로, 고객사에서 리드로 둘 다 된다. 같은 구분이면 그대로다. */
    fun changeKind(kind: SalesLeadKind): SalesLeadKind {
        checkEditable()
        val previous = this.kind
        this.kind = kind
        return previous
    }

    private fun checkEditable() {
        check(deletedAt == null) { "삭제된 리드는 바꿀 수 없습니다." }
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
    managerUserId: Long?,
) {
    require(companyName.isNotBlank() && companyName.length <= SalesLead.MAX_COMPANY_NAME_LENGTH) {
        "회사명은 1자 이상 ${SalesLead.MAX_COMPANY_NAME_LENGTH}자 이하여야 합니다."
    }
    requireOptional(name, SalesLead.MAX_NAME_LENGTH, "담당자 이름")
    requireOptional(title, SalesLead.MAX_TITLE_LENGTH, "직함")
    requireOptional(contact, SalesLead.MAX_CONTACT_LENGTH, "연락처")
    requireOptional(email, SalesLead.MAX_EMAIL_LENGTH, "이메일")
    requireOptional(phone, SalesLead.MAX_PHONE_LENGTH, "전화번호")
    requireOptional(websiteUrl, SalesLead.MAX_WEBSITE_URL_LENGTH, "웹사이트")
    requireOptional(businessNumber, SalesLead.MAX_BUSINESS_NUMBER_LENGTH, "사업자등록번호")
    require(managerUserId == null || managerUserId > 0) { "담당 관리자 식별자는 양수여야 합니다." }
}

private fun requireOptionIds(sourceOptionId: Long?, contactChannelOptionId: Long?) {
    requireSourceOptionId(sourceOptionId)
    require(contactChannelOptionId == null || contactChannelOptionId > 0) { "연락 수단 옵션 식별자는 양수여야 합니다." }
}

private fun requireSourceOptionId(sourceOptionId: Long?) {
    require(sourceOptionId == null || sourceOptionId > 0) { "출처 옵션 식별자는 양수여야 합니다." }
}

private fun requireStageOptionId(stageOptionId: Long) {
    require(stageOptionId > 0) { "단계 옵션 식별자는 양수여야 합니다." }
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 호출하는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
