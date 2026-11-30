package com.ogonggo.core.saleslead.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

/** 리드와 연락한 기록(타임라인) 한 건이다. 고치지 않고 지우고 다시 쓴다. */
@Entity
@Table(
    name = "sales_lead_activity",
    indexes = [
        Index(name = "idx_sales_lead_activity_lead", columnList = "sales_lead_id, contacted_date"),
    ],
)
class SalesLeadActivity internal constructor(
    @Column(name = "sales_lead_id", nullable = false)
    val salesLeadId: Long, /* 리드 식별자 */

    @Column(name = "contacted_date", nullable = false)
    val contactedDate: LocalDate, /* 연락한 날 */

    content: String,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 컨택 기록 식별자 */
        protected set

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    val content: String = content /* 기록 내용 */

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        require(salesLeadId > 0) { "리드 식별자는 양수여야 합니다." }
        require(content.isNotBlank()) { "컨택 기록 내용은 비어 있을 수 없습니다." }
    }

    /** 삭제는 반복해도 최초 삭제 일시를 유지한다. */
    fun delete(now: LocalDateTime) {
        if (deletedAt == null) {
            deletedAt = now
        }
    }
}
