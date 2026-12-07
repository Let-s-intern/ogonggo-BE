package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * 리드·고객사의 추가 연락수단 한 줄이다(2026-12-07, LC-3706). 종류는 세일즈 옵션의 추가 연락수단(`CONTACT_CHANNEL`)이고,
 * 값은 링크드인 주소나 카카오톡 아이디 같은 글자다. 한 행에 여러 줄이 순서([sortOrder])대로 있다.
 *
 * 이메일·전화는 리드의 전용 칸([SalesLead.email], [SalesLead.phone])에 둔다. 이 줄이 예전의 연락 수단과 그 밖의 연락처 칸을 대신한다.
 * 리드와 JPA 연관관계를 맺지 않고 [salesLeadId]로 가리킨다. 목록 교체로 빠진 줄은 [deletedAt]만 남긴다.
 */
@Entity
@Table(
    name = "sales_lead_contact",
    indexes = [
        Index(name = "idx_sales_lead_contact_sales_lead", columnList = "sales_lead_id"),
        Index(name = "idx_sales_lead_contact_channel_option", columnList = "channel_option_id"),
    ],
)
class SalesLeadContact internal constructor(
    @Column(name = "sales_lead_id", nullable = false)
    val salesLeadId: Long, /* 리드·고객사 식별자(sales_lead.id) */

    channelOptionId: Long,
    value: String,
    sortOrder: Int,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 추가 연락수단 식별자 */
        protected set

    @Column(name = "channel_option_id", nullable = false)
    var channelOptionId: Long = channelOptionId /* 추가 연락수단 종류 옵션(sales_option.id, CONTACT_CHANNEL) */
        protected set

    @Column(name = "contact_value", nullable = false, length = MAX_VALUE_LENGTH)
    var value: String = value /* 연락처 값. 받은 표기 그대로 */
        protected set

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = sortOrder /* 리드 안에서의 순서. 0부터 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        require(salesLeadId > 0) { "리드 식별자는 양수여야 합니다." }
        validate(channelOptionId, value, sortOrder)
    }

    /** 같은 자리의 줄을 새 값으로 바꾼다. 목록을 바꿀 때 행을 지우고 새로 넣지 않고 자리대로 다시 쓴다. */
    fun replace(channelOptionId: Long, value: String, sortOrder: Int) {
        check(deletedAt == null) { "삭제된 추가 연락수단은 바꿀 수 없습니다." }
        validate(channelOptionId, value, sortOrder)
        this.channelOptionId = channelOptionId
        this.value = value
        this.sortOrder = sortOrder
    }

    /** 삭제는 반복해도 최초 삭제 일시를 유지한다. */
    fun delete(now: LocalDateTime) {
        if (deletedAt == null) deletedAt = now
    }

    companion object {
        const val MAX_VALUE_LENGTH = 255

        /** 리드 하나에 둘 수 있는 줄 수. */
        const val MAX_PER_SALES_LEAD = 20
    }
}

private fun validate(channelOptionId: Long, value: String, sortOrder: Int) {
    require(channelOptionId > 0) { "추가 연락수단 옵션 식별자는 양수여야 합니다." }
    require(value.isNotBlank() && value.length <= SalesLeadContact.MAX_VALUE_LENGTH) {
        "추가 연락수단 값은 1자 이상 ${SalesLeadContact.MAX_VALUE_LENGTH}자 이하여야 합니다."
    }
    require(sortOrder >= 0) { "추가 연락수단 순서는 0 이상이어야 합니다." }
}
