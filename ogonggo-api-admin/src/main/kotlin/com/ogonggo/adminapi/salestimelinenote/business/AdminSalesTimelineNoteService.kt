package com.ogonggo.adminapi.salestimelinenote.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salesoption.business.AdminSalesOptionNames
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.salesdeal.domain.SalesDeal
import com.ogonggo.core.salesdeal.implement.SalesDealReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salesoption.domain.SalesOptionKind
import com.ogonggo.core.salesoption.implement.SalesOptionReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteManager
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteUpdateDto
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 메모 추가·수정 폼 값이다. 날짜가 없으면 기록은 오늘이고 예정은 400이다. 채널은 메모 채널 옵션(sales_option.id)이다.
 * [salesDealId]는 붙일 그 리드의 딜이고, [salesDealIdSent]는 수정에서 그 칸을 보냈는지다(보내지 않으면 붙은 딜을 그대로 둔다).
 */
data class AdminSalesTimelineNoteCommand(
    val type: SalesTimelineNoteType,
    val date: LocalDate?,
    val channelOptionIds: Set<Long>,
    val content: String?,
    val salesDealId: Long? = null,
    val salesDealIdSent: Boolean = false,
)

/**
 * 리드·고객사(sales_lead 한 행)의 타임라인 메모를 쓰고 고치고 지운다. 상태변경 메모는 단계 변경 API만 만든다.
 * 딜 변경 메모는 딜 API만 만들고 여기서는 만들거나 고치거나 지울 수 없다(400 `[type]`, 2026-12-09, LC-3721).
 * 메모에는 그 리드의 지우지 않은 딜 하나를 붙일 수 있고, 아니면 400 `[salesDealId]`다. 붙일 때의 딜 이름을 함께 남긴다.
 * 지운 리드·고객사의 메모는 없는 대상과 같이 404다. 채널이 없거나 지웠거나 메모 채널이 아닌 옵션이면 400 `SALES_OPTION_UNAVAILABLE`이다.
 */
@Service
class AdminSalesTimelineNoteService(
    private val salesLeadReader: SalesLeadReader,
    private val salesDealReader: SalesDealReader,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteManager: SalesTimelineNoteManager,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val salesOptionReader: SalesOptionReader,
    private val clock: Clock,
) {

    @Transactional
    fun createNote(salesLeadId: Long, adminUserId: Long, command: AdminSalesTimelineNoteCommand): AdminSalesTimelineNoteResult {
        salesLeadReader.read(salesLeadId)
        if (command.type == SalesTimelineNoteType.STAGE_CHANGE) {
            throw InvalidRequestFieldException("type", "상태변경 메모는 단계를 바꾸면 만들어집니다.")
        }
        if (command.type == SalesTimelineNoteType.DEAL_CHANGE) {
            throw InvalidRequestFieldException("type", "고를 수 없는 값입니다.")
        }
        validateContent(command)
        val deal = command.salesDealId?.let { readDealOf(salesLeadId, it) }
        validateChannels(command)
        val note = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetId = salesLeadId,
                noteType = command.type,
                noteDate = dateOf(command),
                channelOptionIds = command.channelOptionIds,
                content = command.content,
                authorUserId = adminUserId,
                salesDealId = deal?.id,
                salesDealName = deal?.name,
            ),
        )
        return resultOf(note)
    }

    /**
     * 날짜·채널·내용을 통째로 바꾼다. 구분은 바꿀 수 없다. 상태변경 메모는 내용을 비울 수 있다.
     * 붙은 딜은 보내지 않거나 지금과 같은 값이면 그대로 두고(지운 딜이어도), `null`이면 떼고, 다른 값이면 그 리드의 딜이어야 한다.
     */
    @Transactional
    fun replaceNote(salesLeadId: Long, noteId: Long, command: AdminSalesTimelineNoteCommand): AdminSalesTimelineNoteResult {
        salesLeadReader.read(salesLeadId)
        val note = salesTimelineNoteReader.read(salesLeadId, noteId)
        if (note.noteType == SalesTimelineNoteType.DEAL_CHANGE) {
            throw InvalidRequestFieldException("type", "딜 변경 메모는 고칠 수 없습니다.")
        }
        if (command.type != note.noteType) {
            throw InvalidRequestFieldException("type", "메모 구분은 바꿀 수 없습니다.")
        }
        validateContent(command)
        val dealChanged = command.salesDealIdSent && command.salesDealId != note.salesDealId
        val deal = if (dealChanged) command.salesDealId?.let { readDealOf(salesLeadId, it) } else null
        validateChannels(command)
        salesTimelineNoteManager.replace(note, SalesTimelineNoteUpdateDto(dateOf(command), command.channelOptionIds, command.content))
        if (dealChanged) salesTimelineNoteManager.changeSalesDeal(note, deal?.id, deal?.name)
        return resultOf(note)
    }

    /** 반복해도 200이다. 상태변경 메모를 지워도 단계는 그대로다. 딜 변경 메모는 지울 수 없다. */
    @Transactional
    fun deleteNote(salesLeadId: Long, noteId: Long) {
        salesLeadReader.read(salesLeadId)
        val note = salesTimelineNoteReader.readForDelete(salesLeadId, noteId)
        if (note.noteType == SalesTimelineNoteType.DEAL_CHANGE) {
            throw InvalidRequestFieldException("type", "딜 변경 메모는 지울 수 없습니다.")
        }
        salesTimelineNoteManager.delete(note, LocalDateTime.now(clock))
    }

    /** 그 리드의 지우지 않은 딜. 없거나 지웠거나 다른 리드의 딜이면 요청 칸 오류다. */
    private fun readDealOf(salesLeadId: Long, salesDealId: Long): SalesDeal =
        salesDealReader.readOrNull(salesDealId)?.takeIf { it.salesLeadId == salesLeadId }
            ?: throw InvalidRequestFieldException("salesDealId", "이 리드의 딜이 아닙니다.")

    private fun validateContent(command: AdminSalesTimelineNoteCommand) {
        if (command.content == null && SalesTimelineNote.isContentRequired(command.type)) {
            throw InvalidRequestFieldException("content", "기록·예정 메모는 내용을 적어야 합니다.")
        }
    }

    private fun validateChannels(command: AdminSalesTimelineNoteCommand) {
        command.channelOptionIds.forEach { salesOptionReader.readForSelection(SalesOptionKind.NOTE_CHANNEL, it) }
    }

    private fun dateOf(command: AdminSalesTimelineNoteCommand): LocalDate =
        command.date ?: if (command.type == SalesTimelineNoteType.SCHEDULED) {
            throw InvalidRequestFieldException("date", "예정 메모는 날짜를 적어야 합니다.")
        } else {
            LocalDate.now(clock)
        }

    private fun resultOf(note: SalesTimelineNote): AdminSalesTimelineNoteResult =
        AdminSalesTimelineNoteResult.from(
            note,
            salesTimelineNoteResultReader.readAdminNames(listOfNotNull(note.authorUserId)),
            AdminSalesOptionNames(salesOptionReader.readAll()),
        )
}
