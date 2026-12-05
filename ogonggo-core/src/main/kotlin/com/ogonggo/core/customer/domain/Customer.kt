package com.ogonggo.core.customer.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * 운영자가 관리자 콘솔에서 관리하는 고객사 담당자다. 한 행이 담당자 한 명이고 회사는 행마다 글자로 가진다.
 * 같은 회사인지는 법인 표기와 공백을 뺀 회사명으로 본다.
 *
 * 리드를 고객사로 보내면 새 고객사가 생기고 리드가 그 고객사를 가리킨다(2026-12-05). 고객사는 리드를 모른다.
 * 단계는 고객사 단계([CustomerStage])로 따로 두고, 컨택 시작에서 출발한다.
 * 오공고 가입·진행 중 딜·누적 거래액은 저장하지 않고 조회할 때 기업 회원과 광고 계약에서 센다.
 */
@Entity
@Table(name = "customer")
class Customer internal constructor(
    companyName: String,
    name: String?,
    title: String?,
    email: String?,
    phone: String?,
    source: CustomerSource?,
    category: CustomerCategory?,
    managerUserId: Long?,
    memo: String?,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 고객사 담당자 식별자 */
        protected set

    @Column(name = "company_name", nullable = false, length = MAX_COMPANY_NAME_LENGTH)
    var companyName: String = companyName /* 회사명. 받은 표기 그대로 */
        protected set

    @Column(name = "name", length = MAX_NAME_LENGTH)
    var name: String? = name /* 담당자 이름 */
        protected set

    @Column(name = "title", length = MAX_TITLE_LENGTH)
    var title: String? = title /* 직함 */
        protected set

    @Column(name = "email", length = MAX_EMAIL_LENGTH)
    var email: String? = email /* 이메일. 광고 계약 담당자 이메일과 견줘 이 사람의 계약을 찾는다 */
        protected set

    @Column(name = "phone", length = MAX_PHONE_LENGTH)
    var phone: String? = phone /* 전화번호. 받은 그대로 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 30)
    var source: CustomerSource? = source /* 출처 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 30)
    var category: CustomerCategory? = category /* 회사 분류 */
        protected set

    @Column(name = "manager_user_id")
    var managerUserId: Long? = managerUserId /* 담당 관리자(users.id). 목록 필터에 쓴다 */
        protected set

    @Column(name = "memo", columnDefinition = "TEXT")
    var memo: String? = memo /* 고정 메모 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 30)
    var stage: CustomerStage = CustomerStage.INITIAL /* 영업 단계. 단계 변경으로만 바꾼다 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(companyName, name, title, email, phone, managerUserId)
    }

    /** 고객사 정보를 통째로 바꾼다. 넘어오지 않은(null) 선택 값은 지운다. */
    fun replace(
        companyName: String,
        name: String?,
        title: String?,
        email: String?,
        phone: String?,
        source: CustomerSource?,
        category: CustomerCategory?,
        managerUserId: Long?,
        memo: String?,
    ) {
        check(deletedAt == null) { "삭제된 고객사는 수정할 수 없습니다." }
        validate(companyName, name, title, email, phone, managerUserId)
        this.companyName = companyName
        this.name = name
        this.title = title
        this.email = email
        this.phone = phone
        this.source = source
        this.category = category
        this.managerUserId = managerUserId
        this.memo = memo
    }

    /** 단계를 바꾸고 이전 단계를 돌려준다. 같은 단계면 그대로다. */
    fun changeStage(stage: CustomerStage): CustomerStage {
        check(deletedAt == null) { "삭제된 고객사는 단계를 바꿀 수 없습니다." }
        val previous = this.stage
        this.stage = stage
        return previous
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
    }
}

private fun validate(
    companyName: String,
    name: String?,
    title: String?,
    email: String?,
    phone: String?,
    managerUserId: Long?,
) {
    require(companyName.isNotBlank() && companyName.length <= Customer.MAX_COMPANY_NAME_LENGTH) {
        "회사명은 1자 이상 ${Customer.MAX_COMPANY_NAME_LENGTH}자 이하여야 합니다."
    }
    requireOptional(name, Customer.MAX_NAME_LENGTH, "담당자 이름")
    requireOptional(title, Customer.MAX_TITLE_LENGTH, "직함")
    requireOptional(email, Customer.MAX_EMAIL_LENGTH, "이메일")
    requireOptional(phone, Customer.MAX_PHONE_LENGTH, "전화번호")
    require(managerUserId == null || managerUserId > 0) { "담당 관리자 식별자는 양수여야 합니다." }
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 호출하는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
