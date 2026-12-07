package com.ogonggo.core.salestimelinenote.domain

import com.ogonggo.core.jpa.BaseTimeEntity
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime
import org.hibernate.annotations.BatchSize

/**
 * 리드·고객사의 세일즈 상세 모달에 쌓는 타임라인 메모 한 건이다(2026-12-05, LC-3704).
 *
 * 리드와 고객사는 한 테이블(`sales_lead`)의 행이고 메모는 그 행을 [targetId]로 가리킨다(2026-12-07, LC-3705).
 * 구분을 바꿔도 같은 행이라 타임라인이 그대로 이어진다. 세일즈 대시보드 캘린더는 이 테이블을 날짜로 읽는다.
 *
 * 채널은 세일즈 옵션(`sales_option`)의 메모 채널 옵션을 [channelOptionIds]로 가리킨다. 한 메모에 여러 개다.
 *
 * 상태변경 메모는 단계를 바꿀 때 서버가 만들며, 이전·이후 단계는 그때 단계 옵션의 이름 글자로 남긴다.
 * 옵션 이름을 바꿔도 옛 메모는 그대로다.
 */
@Entity
@Table(
    name = "sales_timeline_note",
    indexes = [
        Index(name = "idx_sales_timeline_note_target", columnList = "target_id, note_date"),
        Index(name = "idx_sales_timeline_note_date", columnList = "note_date"),
    ],
)
class SalesTimelineNote internal constructor(
    targetId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "note_type", nullable = false, length = 20)
    val noteType: SalesTimelineNoteType, /* 기록·예정·상태변경. 바꿀 수 없다 */

    noteDate: LocalDate,
    channelOptionIds: Set<Long>,
    content: String?,

    @Column(name = "from_stage", length = 30)
    val fromStage: String?, /* 상태변경 전 단계 옵션의 그때 이름. 상태변경 메모만 있다 */

    @Column(name = "to_stage", length = 30)
    val toStage: String?, /* 상태변경 후 단계 옵션의 그때 이름. 상태변경 메모만 있다 */

    @Column(name = "author_user_id")
    val authorUserId: Long?, /* 작성한 관리자(users.id). 컨택 기록에서 옮긴 메모는 없다 */
) : BaseTimeEntity() {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null /* 타임라인 메모 식별자 */
        protected set

    @Column(name = "target_id", nullable = false)
    val targetId: Long = targetId /* 리드·고객사 행(sales_lead.id) */

    @Column(name = "note_date", nullable = false)
    var noteDate: LocalDate = noteDate /* 메모 날짜. 기록은 한 날, 예정은 할 날 */
        protected set

    /** 상세에서 메모마다 읽으므로 함께 읽는다. 쪽마다 메모가 수십 건이라 묶어 읽는다. */
    @ElementCollection(fetch = FetchType.EAGER)
    @BatchSize(size = 100)
    @CollectionTable(name = "sales_timeline_note_channel", joinColumns = [JoinColumn(name = "note_id")])
    @Column(name = "channel_option_id", nullable = false)
    var channelOptionIds: MutableSet<Long> = channelOptionIds.toMutableSet() /* 메모 채널 옵션(sales_option.id). 여러 개 */
        get() = field.toMutableSet()
        protected set

    @Column(name = "content", columnDefinition = "TEXT")
    var content: String? = content /* 내용. 상태변경 메모는 없을 수 있다 */
        protected set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null /* 삭제 일시 */
        protected set

    init {
        require(targetId > 0) { "대상 식별자는 양수여야 합니다." }
        requireChannelOptionIds(channelOptionIds)
        val isStageChange = noteType == SalesTimelineNoteType.STAGE_CHANGE
        require(isStageChange == (fromStage != null && toStage != null)) { "상태변경 메모만 이전·이후 단계를 가집니다." }
        requireContent(noteType, content)
    }

    /** 날짜·채널·내용을 통째로 바꾼다. 구분은 바꾸지 않는다. */
    fun replace(noteDate: LocalDate, channelOptionIds: Set<Long>, content: String?) {
        check(deletedAt == null) { "삭제된 타임라인 메모는 수정할 수 없습니다." }
        requireChannelOptionIds(channelOptionIds)
        requireContent(noteType, content)
        this.noteDate = noteDate
        this.channelOptionIds = channelOptionIds.toMutableSet()
        this.content = content
    }

    /** 삭제는 반복해도 최초 삭제 일시를 유지한다. 상태변경 메모를 지워도 대상의 단계는 그대로다. */
    fun delete(now: LocalDateTime) {
        if (deletedAt == null) {
            deletedAt = now
        }
    }

    companion object {
        /** 기록·예정은 내용이 있어야 한다. 상태변경은 단계가 곧 내용이라 비워도 된다. */
        fun isContentRequired(noteType: SalesTimelineNoteType): Boolean = noteType != SalesTimelineNoteType.STAGE_CHANGE
    }
}

private fun requireChannelOptionIds(channelOptionIds: Set<Long>) {
    require(channelOptionIds.all { it > 0 }) { "메모 채널 옵션 식별자는 양수여야 합니다." }
}

private fun requireContent(noteType: SalesTimelineNoteType, content: String?) {
    require(content == null || content.isNotBlank()) { "타임라인 메모 내용은 비어 있을 수 없습니다. 없으면 null로 넘깁니다." }
    require(!SalesTimelineNote.isContentRequired(noteType) || content != null) { "기록·예정 메모는 내용이 있어야 합니다." }
}
