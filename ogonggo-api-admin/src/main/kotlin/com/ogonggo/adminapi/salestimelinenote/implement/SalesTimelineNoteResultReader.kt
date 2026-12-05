package com.ogonggo.adminapi.salestimelinenote.implement

import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesTimelineNoteResult
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.user.implement.UserProfileReader
import org.springframework.stereotype.Component

/** 리드·고객사 상세가 같이 싣는 타임라인을 작성자 이름과 함께 읽는다. */
@Component
class SalesTimelineNoteResultReader(
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val userProfileReader: UserProfileReader,
) {

    /** 날짜가 늦은 순, 같은 날은 나중에 쓴 것부터다. */
    fun readAll(targetType: SalesTimelineNoteTargetType, targetId: Long): List<AdminSalesTimelineNoteResult> {
        val notes = salesTimelineNoteReader.readAll(targetType, targetId)
        val authorNames = readAdminNames(notes.mapNotNull { it.authorUserId })
        return notes.map { AdminSalesTimelineNoteResult.from(it, authorNames) }
    }

    /** 관리자 이름. 프로필 이름이 없으면 닉네임이다. 프로필이 없으면 맵에 없다. */
    fun readAdminNames(userIds: Collection<Long>): Map<Long, String?> =
        userProfileReader.readAll(userIds.toSet()).mapValues { (_, profile) -> profile.name ?: profile.nickname }
}
