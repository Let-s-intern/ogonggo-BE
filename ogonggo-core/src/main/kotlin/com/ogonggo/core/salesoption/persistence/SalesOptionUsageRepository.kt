package com.ogonggo.core.salesoption.persistence

import com.ogonggo.core.saleslead.domain.SalesLead
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository

/**
 * 옵션을 가리키는 다른 테이블의 행을 센다. 옵션 삭제를 막을지 판단하는 데 쓴다.
 * 읽기만 하므로 저장 메서드가 없는 [Repository]로 둔다.
 */
internal interface SalesOptionUsageRepository : Repository<SalesLead, Long> {

    /** 단계 옵션마다 그 단계인 지우지 않은 리드·고객사 행 수. 쓰는 행이 없는 옵션은 빠진다. */
    @Query(
        "select l.stageOptionId as salesOptionId, count(l) as usageCount from SalesLead l " +
            "where l.stageOptionId in :stageOptionIds and l.deletedAt is null " +
            "group by l.stageOptionId",
    )
    fun countStageUsages(stageOptionIds: Collection<Long>): List<SalesOptionUsageCount>

    /** 출처 옵션마다 그 출처인 지우지 않은 리드·고객사 행 수. 쓰는 행이 없는 옵션은 빠진다. */
    @Query(
        "select l.sourceOptionId as salesOptionId, count(l) as usageCount from SalesLead l " +
            "where l.sourceOptionId in :sourceOptionIds and l.deletedAt is null " +
            "group by l.sourceOptionId",
    )
    fun countSourceUsages(sourceOptionIds: Collection<Long>): List<SalesOptionUsageCount>

    /** 연락 수단 옵션마다 그 연락 수단인 지우지 않은 리드·고객사 행 수. 쓰는 행이 없는 옵션은 빠진다. */
    @Query(
        "select l.contactChannelOptionId as salesOptionId, count(l) as usageCount from SalesLead l " +
            "where l.contactChannelOptionId in :contactChannelOptionIds and l.deletedAt is null " +
            "group by l.contactChannelOptionId",
    )
    fun countContactChannelUsages(contactChannelOptionIds: Collection<Long>): List<SalesOptionUsageCount>

    /**
     * 메모 채널 옵션마다 그 채널을 고른 지우지 않은 타임라인 메모 수. 쓰는 메모가 없는 옵션은 빠진다.
     * 메모의 리드·고객사 행을 지웠는지는 보지 않는다. 행을 지워도 메모는 따로 지우지 않기 때문이다.
     */
    @Query(
        "select c as salesOptionId, count(n) as usageCount from SalesTimelineNote n join n.channelOptionIds c " +
            "where c in :noteChannelOptionIds and n.deletedAt is null " +
            "group by c",
    )
    fun countNoteChannelUsages(noteChannelOptionIds: Collection<Long>): List<SalesOptionUsageCount>
}

internal interface SalesOptionUsageCount {
    val salesOptionId: Long
    val usageCount: Long
}
