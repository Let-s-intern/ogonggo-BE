package com.ogonggo.core.saleslead.implement

import com.ogonggo.core.saleslead.domain.SalesLeadMemberLink
import com.ogonggo.core.saleslead.domain.SalesLeadMemberLinkStatus
import com.ogonggo.core.saleslead.persistence.SalesLeadMemberLinkJpaRepository
import org.springframework.stereotype.Component

/** 리드와 기업 회원의 연결을 바꾼다. 같은 리드를 동시에 바꾸지 않도록 부르는 쪽이 리드 행을 잠근다. */
@Component
class SalesLeadMemberLinkManager internal constructor(
    private val salesLeadMemberLinkRepository: SalesLeadMemberLinkJpaRepository,
) {

    /** 리드를 회원과 잇는다. 다른 회원과 이어져 있으면 그 연결을 끊고, 후보 아님으로 둔 회원이어도 연결로 바꾼다. */
    fun link(salesLeadId: Long, userId: Long) {
        val links = salesLeadMemberLinkRepository.findAllBySalesLeadId(salesLeadId)
        links.filter { it.status == SalesLeadMemberLinkStatus.LINKED && it.userId != userId }
            .forEach(salesLeadMemberLinkRepository::delete)
        save(links.firstOrNull { it.userId == userId }, salesLeadId, userId, SalesLeadMemberLinkStatus.LINKED)
    }

    /** 연결을 끊는다. 연결이 없어도 그대로 끝난다. */
    fun unlink(salesLeadId: Long) {
        salesLeadMemberLinkRepository.findAllBySalesLeadId(salesLeadId)
            .filter { it.status == SalesLeadMemberLinkStatus.LINKED }
            .forEach(salesLeadMemberLinkRepository::delete)
    }

    /** 이 리드의 후보에서 회원을 뺀다. 연결한 회원이면 연결도 끊긴다. */
    fun dismiss(salesLeadId: Long, userId: Long) {
        save(
            salesLeadMemberLinkRepository.findBySalesLeadIdAndUserId(salesLeadId, userId),
            salesLeadId,
            userId,
            SalesLeadMemberLinkStatus.DISMISSED,
        )
    }

    private fun save(existing: SalesLeadMemberLink?, salesLeadId: Long, userId: Long, status: SalesLeadMemberLinkStatus) {
        if (existing == null) {
            salesLeadMemberLinkRepository.save(SalesLeadMemberLink(salesLeadId, userId, status))
        } else {
            existing.changeStatus(status)
            salesLeadMemberLinkRepository.save(existing)
        }
    }
}
