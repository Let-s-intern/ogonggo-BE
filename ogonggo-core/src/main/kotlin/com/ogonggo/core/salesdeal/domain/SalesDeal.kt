package com.ogonggo.core.salesdeal.domain

import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.jpa.BaseTimeEntity
import com.ogonggo.core.salesdeal.error.SalesDealErrorCode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

/**
 * 리드·고객사 한 행에 붙는 세일즈 딜이다(2026-12-09, LC-3721). 리드 하나에 딜이 여럿 붙는다. 딜은 세일즈가 시도하는 건이고
 * 성사 여부는 단계로 둔다.
 *
 * 리드·고객사 행은 [salesLeadId]로 가리키고 다른 행으로 옮길 수 있다. 단계는 딜 단계 옵션 문서([SalesDealOption])의 단계 id
 * 글자를 [stageId]로 둔다. 담당자는 관리자 회원(users.id)이다.
 *
 * 금액·결제 완료·결제일·기간은 2026-12-14(LC-3740)부터 딜에 두지 않는다. 돈과 진행 상태는 연결한 광고 계약이 가지고,
 * 매출도 계약으로 센다. 캘린더의 기간은 계약 상품의 기간이다.
 *
 * 딜 표(노션식)에서 운영자가 만든 속성의 값은 [customFields] JSON 한 칸에 둔다. 속성 정의는 딜 표 문서([SalesDealTable])가 가진다.
 * 옛 세일즈 대시보드에서 옮겨 온 딜은 그때 id를 [legacyId]에 둔다. CSV 가져오기가 같은 딜을 두 번 넣지 않게 한다.
 *
 * 딜 하나는 광고 계약 하나를 [advertisementContractId]로 가리킬 수 있다(2026-12-11, LC-3730). 계약 하나는 지우지 않은 딜 하나에만
 * 붙는다. 지운 딜도 가리키던 계약을 남기지만 풀린 것으로 보므로, 이 규칙은 DB 유니크가 아니라 `SalesDealManager`가 지킨다.
 */
@Entity
@Table(
    name = "sales_deal",
    indexes = [
        Index(name = "idx_sales_deal_sales_lead", columnList = "sales_lead_id"),
        Index(name = "idx_sales_deal_legacy_id", columnList = "legacy_id"),
        Index(name = "idx_sales_deal_advertisement_contract", columnList = "advertisement_contract_id"),
    ],
)
class SalesDeal internal constructor(
    salesLeadId: Long,
    name: String,
    stageId: String,
    managerUserId: Long?,
    memo: String?,
    legacyId: String?,
    customFields: Map<String, Any>,
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 딜 식별자 */
        protected set

    @Column(name = "sales_lead_id", nullable = false)
    var salesLeadId: Long = salesLeadId /* 리드·고객사 행(sales_lead.id) */
        protected set

    @Column(name = "name", nullable = false, length = MAX_NAME_LENGTH)
    var name: String = name /* 딜 이름 */
        protected set

    @Column(name = "stage_id", nullable = false, length = MAX_STAGE_ID_LENGTH)
    var stageId: String = stageId /* 딜 단계 id(sales_deal_option.stages[].id) */
        protected set

    @Column(name = "manager_user_id")
    var managerUserId: Long? = managerUserId /* 딜 담당 관리자(users.id) */
        protected set

    @Column(name = "memo", length = MAX_MEMO_LENGTH)
    var memo: String? = memo /* 메모 */
        protected set

    @Column(name = "legacy_id", length = MAX_LEGACY_ID_LENGTH)
    var legacyId: String? = legacyId /* 옛 세일즈 대시보드의 딜 id. 옮겨 온 딜만 있다 */
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_fields", nullable = false)
    var customFields: Map<String, Any> = LinkedHashMap(customFields) /* 사용자 속성 값. 키는 딜 표 문서의 속성 id */
        protected set

    @Column(name = "advertisement_contract_id")
    var advertisementContractId: Long? = null /* 연결한 광고 계약(advertisement_contracts.id) */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        validate(salesLeadId, name, stageId, managerUserId, memo, legacyId)
    }

    /** 고정 칸을 통째로 바꾼다. 일부만 바꾸는 요청은 부르는 쪽이 지금 값과 합쳐 넘긴다. */
    fun replace(
        salesLeadId: Long,
        name: String,
        stageId: String,
        managerUserId: Long?,
        memo: String?,
        legacyId: String?,
    ) {
        checkEditable()
        validate(salesLeadId, name, stageId, managerUserId, memo, legacyId)
        this.salesLeadId = salesLeadId
        this.name = name
        this.stageId = stageId
        this.managerUserId = managerUserId
        this.memo = memo
        this.legacyId = legacyId
    }

    /** 사용자 속성 값. 넘긴 키만 합치고 값이 `null`인 키는 지운다. 값이 속성 타입에 맞는지는 표 문서를 아는 쪽이 먼저 본다. */
    fun mergeCustomFields(values: Map<String, Any?>) {
        checkEditable()
        val merged = LinkedHashMap(customFields)
        values.forEach { (key, value) ->
            if (value == null) merged.remove(key) else merged[key] = value
        }
        this.customFields = merged
    }

    /**
     * 광고 계약을 연결한다. 같은 계약을 다시 연결하면 그대로 두고, 이미 다른 계약이 붙은 딜이면 409다(딜 1 : 계약 1).
     * 그 계약이 다른 딜에 붙어 있는지는 딜을 모두 아는 `SalesDealManager`가 먼저 본다.
     */
    fun linkAdvertisementContract(advertisementContractId: Long) {
        checkEditable()
        require(advertisementContractId > 0) { "광고 계약 식별자는 양수여야 합니다." }
        if (this.advertisementContractId == advertisementContractId) return
        if (this.advertisementContractId != null) {
            throw ConflictException(SalesDealErrorCode.SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED)
        }
        this.advertisementContractId = advertisementContractId
    }

    /** 연결한 광고 계약을 푼다. 연결이 없어도 성공한다. 계약은 그대로 남는다. */
    fun unlinkAdvertisementContract() {
        checkEditable()
        advertisementContractId = null
    }

    /** 딜 변경 메모([SalesDealChangeNote])가 견주는 지금 값. */
    fun state(): SalesDealState = SalesDealState(
        salesLeadId = salesLeadId,
        name = name,
        stageId = stageId,
        managerUserId = managerUserId,
        memo = memo,
        advertisementContractId = advertisementContractId,
        customFields = LinkedHashMap(customFields),
    )

    /** 삭제는 반복해도 최초 삭제 일시를 유지한다. */
    fun delete(now: LocalDateTime) {
        if (deletedAt == null) {
            deletedAt = now
        }
    }

    private fun checkEditable() {
        check(deletedAt == null) { "삭제된 딜은 바꿀 수 없습니다." }
    }

    companion object {
        const val MAX_NAME_LENGTH = 200
        const val MAX_STAGE_ID_LENGTH = 40
        const val MAX_MEMO_LENGTH = 2000
        const val MAX_LEGACY_ID_LENGTH = 100
    }
}

private fun validate(
    salesLeadId: Long,
    name: String,
    stageId: String,
    managerUserId: Long?,
    memo: String?,
    legacyId: String?,
) {
    require(salesLeadId > 0) { "리드 식별자는 양수여야 합니다." }
    require(name.isNotBlank() && name.length <= SalesDeal.MAX_NAME_LENGTH) {
        "딜 이름은 1자 이상 ${SalesDeal.MAX_NAME_LENGTH}자 이하여야 합니다."
    }
    require(stageId.isNotEmpty() && stageId.length <= SalesDeal.MAX_STAGE_ID_LENGTH) {
        "딜 단계 id는 1자 이상 ${SalesDeal.MAX_STAGE_ID_LENGTH}자 이하여야 합니다."
    }
    require(managerUserId == null || managerUserId > 0) { "담당 관리자 식별자는 양수여야 합니다." }
    requireOptional(memo, SalesDeal.MAX_MEMO_LENGTH, "메모")
    requireOptional(legacyId, SalesDeal.MAX_LEGACY_ID_LENGTH, "옛 딜 id")
}

/** 선택 값은 없거나, 있으면 비어 있지 않고 상한 이하다. 빈 글자는 부르는 쪽이 null로 바꿔 넘긴다. */
private fun requireOptional(value: String?, maxLength: Int, label: String) {
    if (value == null) return
    require(value.isNotBlank() && value.length <= maxLength) { "${label}은(는) 1자 이상 ${maxLength}자 이하여야 합니다." }
}
