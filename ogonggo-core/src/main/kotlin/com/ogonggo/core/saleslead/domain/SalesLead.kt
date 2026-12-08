package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

/**
 * 운영자가 관리자 콘솔에서 관리하는 영업 리드와 고객사다. 한 행이 담당자 한 명이며, 담당자를 아직 모르면 회사명만 둔다.
 *
 * 리드와 고객사가 이 테이블 하나이고 [kind]로 나눈다(2026-12-07, LC-3705). 구분은 양쪽으로 바꿀 수 있고, 바꿔도 단계는 그대로다.
 * 단계·첫 연락 수단·카테고리는 세일즈 옵션(`sales_option`)을 [stageOptionId]·[sourceOptionId]·[categoryOptionId]로 가리킨다.
 *
 * 이메일과 전화는 각 칸([email], [phone])에 둔다. 그 밖의 연락처는 추가 연락수단([SalesLeadContact]) 줄로 여러 개 둔다.
 * 2026-12-07(LC-3706)에 그 밖의 연락처 칸(`contact`)과 연락 수단 칸(`contact_channel_option_id`)을 추가 연락수단으로 옮겼다.
 *
 * 회사는 행마다 글자로만 가진다. 담당자마다 이메일이 다르고 회사명 표기가 제각각이라 같은 회사로 묶을 기준이 없어서다.
 * 오공고 기업 회원과는 브릿지(`sales_lead_member_link`)로만 잇는다. 다음 액션은 타임라인 예정 메모로 옮겼다.
 *
 * 세일즈 보드 목록 표에서 운영자가 만든 속성의 값은 [customFields] JSON 한 칸에 둔다(2026-12-08, LC-3712).
 * 속성을 더하거나 지워도 스키마가 바뀌지 않게 하려는 것이다. 속성 정의는 표 문서(`sales_board_table`)가 가진다.
 *
 * 테이블 이름 `lead`는 MySQL 8 예약어(윈도 함수)라 `sales_lead`로 둔다.
 */
@Entity
@Table(name = "sales_lead")
class SalesLead internal constructor(
    companyName: String,
    name: String?,
    title: String?,
    email: String?,
    phone: String?,
    sourceOptionId: Long?,
    categoryOptionId: Long?,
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

    @Column(name = "email", length = MAX_EMAIL_LENGTH)
    var email: String? = email /* 담당자 이메일 */
        protected set

    @Column(name = "phone", length = MAX_PHONE_LENGTH)
    var phone: String? = phone /* 담당자 전화번호. 받은 표기 그대로 */
        protected set

    @Column(name = "source_option_id")
    var sourceOptionId: Long? = sourceOptionId /* 출처 옵션(sales_option.id) */
        protected set

    @Column(name = "category_option_id")
    var categoryOptionId: Long? = categoryOptionId /* 카테고리 옵션(sales_option.id, CATEGORY) */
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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_fields")
    var customFields: Map<String, Any>? = null /* 사용자 속성 값. 키는 표 문서의 속성 id. 이 칸 이전 행은 없다 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(companyName, name, title, email, phone, websiteUrl, businessNumber, managerUserId)
        requireSourceOptionId(sourceOptionId)
        requireCategoryOptionId(categoryOptionId)
        requireStageOptionId(stageOptionId)
    }

    /**
     * 리드 정보를 통째로 바꾼다. 넘어오지 않은(null) 선택 값은 지운다. 구분은 [changeKind]로, 단계는 [changeStage]로만 바꾼다.
     * 추가 연락수단은 [SalesLeadContact] 줄이라 여기서 바꾸지 않는다.
     */
    fun replace(
        companyName: String,
        name: String?,
        title: String?,
        email: String?,
        phone: String?,
        sourceOptionId: Long?,
        categoryOptionId: Long?,
        websiteUrl: String?,
        businessNumber: String?,
        managerUserId: Long?,
        memo: String?,
    ) {
        checkEditable()
        validate(companyName, name, title, email, phone, websiteUrl, businessNumber, managerUserId)
        requireSourceOptionId(sourceOptionId)
        requireCategoryOptionId(categoryOptionId)
        this.companyName = companyName
        this.name = name
        this.title = title
        this.email = email
        this.phone = phone
        this.sourceOptionId = sourceOptionId
        this.categoryOptionId = categoryOptionId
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

    /** 사용자 속성 값. 없으면 빈 객체다. */
    fun customFieldValues(): Map<String, Any> = customFields.orEmpty()

    /**
     * 넘긴 키만 사용자 속성 값에 합친다. 값이 `null`인 키는 지우고, 넘기지 않은 키는 그대로 둔다.
     * 값이 속성 타입에 맞는지는 표 문서를 아는 쪽이 합치기 전에 본다.
     */
    fun mergeCustomFields(values: Map<String, Any?>) {
        checkEditable()
        val merged = LinkedHashMap(customFieldValues())
        values.forEach { (key, value) ->
            if (value == null) merged.remove(key) else merged[key] = value
        }
        this.customFields = merged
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
    requireOptional(email, SalesLead.MAX_EMAIL_LENGTH, "이메일")
    requireOptional(phone, SalesLead.MAX_PHONE_LENGTH, "전화번호")
    requireOptional(websiteUrl, SalesLead.MAX_WEBSITE_URL_LENGTH, "웹사이트")
    requireOptional(businessNumber, SalesLead.MAX_BUSINESS_NUMBER_LENGTH, "사업자등록번호")
    require(managerUserId == null || managerUserId > 0) { "담당 관리자 식별자는 양수여야 합니다." }
}

private fun requireSourceOptionId(sourceOptionId: Long?) {
    require(sourceOptionId == null || sourceOptionId > 0) { "출처 옵션 식별자는 양수여야 합니다." }
}

private fun requireCategoryOptionId(categoryOptionId: Long?) {
    require(categoryOptionId == null || categoryOptionId > 0) { "카테고리 옵션 식별자는 양수여야 합니다." }
}

private fun requireStageOptionId(stageOptionId: Long) {
    require(stageOptionId > 0) { "단계 옵션 식별자는 양수여야 합니다." }
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 호출하는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
