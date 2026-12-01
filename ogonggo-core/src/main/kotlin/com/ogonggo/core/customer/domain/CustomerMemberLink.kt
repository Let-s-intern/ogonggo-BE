package com.ogonggo.core.customer.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

/**
 * 고객사 담당자와 오공고 기업 회원을 잇는 브릿지다. 고객사 테이블에는 회원 식별자를 두지 않는다.
 * 담당자 한 명에 연결은 하나뿐이다. 리드와 달리 후보 아님(DISMISSED)은 두지 않는다.
 */
@Entity
@Table(
    name = "customer_member_link",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_customer_member_link_customer", columnNames = ["customer_id"]),
    ],
)
class CustomerMemberLink internal constructor(
    @Column(name = "customer_id", nullable = false)
    val customerId: Long, /* 고객사 담당자 식별자 */

    userId: Long,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 연결 식별자 */
        protected set

    @Column(name = "user_id", nullable = false)
    var userId: Long = userId /* 기업 회원 식별자(users.id) */
        protected set

    init {
        require(customerId > 0) { "고객사 식별자는 양수여야 합니다." }
        require(userId > 0) { "회원 식별자는 양수여야 합니다." }
    }

    fun changeUser(userId: Long) {
        require(userId > 0) { "회원 식별자는 양수여야 합니다." }
        this.userId = userId
    }
}
