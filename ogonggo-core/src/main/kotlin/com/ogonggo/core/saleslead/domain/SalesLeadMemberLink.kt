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
import jakarta.persistence.UniqueConstraint

/**
 * 리드와 오공고 기업 회원을 잇는 브릿지다. 리드 테이블에는 회원 식별자를 두지 않는다.
 * 리드 하나에 연결(LINKED)은 하나뿐이고, 후보 아님(DISMISSED)은 그 리드의 후보에서 회원을 뺀다.
 */
@Entity
@Table(
    name = "sales_lead_member_link",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_sales_lead_member_link", columnNames = ["sales_lead_id", "user_id"]),
    ],
)
class SalesLeadMemberLink internal constructor(
    @Column(name = "sales_lead_id", nullable = false)
    val salesLeadId: Long, /* 리드 식별자 */

    @Column(name = "user_id", nullable = false)
    val userId: Long, /* 기업 회원 식별자(users.id) */

    status: SalesLeadMemberLinkStatus,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 연결 식별자 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    var status: SalesLeadMemberLinkStatus = status /* 연결 또는 후보 아님 */
        protected set

    init {
        require(salesLeadId > 0) { "리드 식별자는 양수여야 합니다." }
        require(userId > 0) { "회원 식별자는 양수여야 합니다." }
    }

    fun changeStatus(status: SalesLeadMemberLinkStatus) {
        this.status = status
    }
}
