package com.ogonggo.core.salesoption.domain

import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.jpa.BaseTimeEntity
import com.ogonggo.core.salesoption.error.SalesOptionErrorCode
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
 * 운영자가 관리자 콘솔에서 이름과 순서를 고치는 세일즈 옵션(단계, 출처, 메모 채널, 연락 수단)이다.
 *
 * 이름은 앞뒤 공백을 지워 저장한다. 같은 종류 안 이름 중복은 지운 옵션을 빼고 애플리케이션이 막는다.
 * 지운 이름을 다시 써야 하는데 MySQL에는 부분 유니크 인덱스가 없어 DB 유니크 제약은 두지 않는다.
 *
 * 고정 첫 단계([fixedFirst])는 단계(`STAGE`)에만 하나 있고 시작 값 SQL로만 만든다. 이름은 바꿀 수 있지만
 * 지울 수 없고 늘 맨 앞에 있다.
 */
@Entity
@Table(
    name = "sales_option",
    indexes = [
        Index(name = "idx_sales_option_kind_name", columnList = "kind, name"),
    ],
)
class SalesOption internal constructor(
    kind: SalesOptionKind,
    name: String,
    sortOrder: Int,
    fixedFirst: Boolean,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 옵션 식별자 */
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 30)
    var kind: SalesOptionKind = kind /* 옵션 종류 */
        protected set

    @Column(name = "name", nullable = false, length = MAX_NAME_LENGTH)
    var name: String = normalizeName(name) /* 화면에 보이는 이름. 앞뒤 공백을 지운 값 */
        protected set

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = sortOrder /* 같은 종류 안 정렬 순서. 작을수록 앞 */
        protected set

    @Column(name = "fixed_first", nullable = false)
    var fixedFirst: Boolean = fixedFirst /* 지우거나 옮길 수 없는 고정 첫 단계인지 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        require(sortOrder >= 0) { "정렬 순서는 0 이상이어야 합니다." }
        require(!fixedFirst || kind == SalesOptionKind.STAGE) { "고정 첫 옵션은 단계에만 둘 수 있습니다." }
    }

    /** 이름을 바꾼다. 고정 첫 단계도 바꿀 수 있다. */
    fun rename(name: String) {
        checkNotDeleted()
        this.name = normalizeName(name)
    }

    fun changeSortOrder(sortOrder: Int) {
        checkNotDeleted()
        require(sortOrder >= 0) { "정렬 순서는 0 이상이어야 합니다." }
        this.sortOrder = sortOrder
    }

    /** 고정 첫 단계는 지울 수 없다. 삭제는 반복해도 최초 삭제 일시를 유지한다. */
    fun delete(now: LocalDateTime) {
        if (fixedFirst) {
            throw InvalidValueException(SalesOptionErrorCode.SALES_OPTION_FIXED_FIRST)
        }
        if (deletedAt == null) {
            deletedAt = now
        }
    }

    private fun checkNotDeleted() {
        check(deletedAt == null) { "삭제된 옵션은 바꿀 수 없습니다." }
    }

    companion object {
        const val MAX_NAME_LENGTH = 30

        /** 앞뒤 공백을 지운 이름. 저장과 중복 비교가 같은 값을 쓴다. */
        fun normalizeName(name: String): String {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= MAX_NAME_LENGTH) {
                "옵션 이름은 앞뒤 공백을 빼고 1자 이상 ${MAX_NAME_LENGTH}자 이하여야 합니다."
            }
            return trimmed
        }
    }
}
