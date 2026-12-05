package com.ogonggo.adminapi.salestimelinenote.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.saleslead.implement.SalesLeadReader
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNote
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteChannel
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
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

/** 메모 추가·수정 폼 값이다. 날짜가 없으면 기록은 오늘이고 예정은 400이다. */
data class AdminSalesTimelineNoteCommand(
    val type: SalesTimelineNoteType,
    val date: LocalDate?,
    val channels: Set<SalesTimelineNoteChannel>,
    val content: String?,
)

/**
 * 리드·고객사의 타임라인 메모를 쓰고 고치고 지운다. 상태변경 메모는 단계 변경 API만 만든다.
 * 고객사로 보낸 리드나 지운 리드·고객사의 메모는 없는 대상과 같이 404다.
 */
@Service
class AdminSalesTimelineNoteService(
    private val salesLeadReader: SalesLeadReader,
    private val customerReader: CustomerReader,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteManager: SalesTimelineNoteManager,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val clock: Clock,
) {

    @Transactional
    fun createNote(
        targetType: SalesTimelineNoteTargetType,
        targetId: Long,
        adminUserId: Long,
        command: AdminSalesTimelineNoteCommand,
    ): AdminSalesTimelineNoteResult {
        validateTarget(targetType, targetId)
        if (command.type == SalesTimelineNoteType.STAGE_CHANGE) {
            throw InvalidRequestFieldException("type", "상태변경 메모는 단계를 바꾸면 만들어집니다.")
        }
        validateContent(command)
        val note = salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetType = targetType,
                targetId = targetId,
                noteType = command.type,
                noteDate = dateOf(command),
                channels = command.channels,
                content = command.content,
                authorUserId = adminUserId,
            ),
        )
        return resultOf(note)
    }

    /** 날짜·채널·내용을 통째로 바꾼다. 구분은 바꿀 수 없다. 상태변경 메모는 내용을 비울 수 있다. */
    @Transactional
    fun replaceNote(
        targetType: SalesTimelineNoteTargetType,
        targetId: Long,
        noteId: Long,
        command: AdminSalesTimelineNoteCommand,
    ): AdminSalesTimelineNoteResult {
        validateTarget(targetType, targetId)
        val note = salesTimelineNoteReader.read(targetType, targetId, noteId)
        if (command.type != note.noteType) {
            throw InvalidRequestFieldException("type", "메모 구분은 바꿀 수 없습니다.")
        }
        validateContent(command)
        salesTimelineNoteManager.replace(note, SalesTimelineNoteUpdateDto(dateOf(command), command.channels, command.content))
        return resultOf(note)
    }

    /** 반복해도 200이다. 상태변경 메모를 지워도 단계는 그대로다. */
    @Transactional
    fun deleteNote(targetType: SalesTimelineNoteTargetType, targetId: Long, noteId: Long) {
        validateTarget(targetType, targetId)
        salesTimelineNoteManager.delete(
            salesTimelineNoteReader.readForDelete(targetType, targetId, noteId),
            LocalDateTime.now(clock),
        )
    }

    private fun validateTarget(targetType: SalesTimelineNoteTargetType, targetId: Long) {
        when (targetType) {
            SalesTimelineNoteTargetType.SALES_LEAD -> salesLeadReader.read(targetId)
            SalesTimelineNoteTargetType.CUSTOMER -> customerReader.read(targetId)
        }
    }

    private fun validateContent(command: AdminSalesTimelineNoteCommand) {
        if (command.content == null && SalesTimelineNote.isContentRequired(command.type)) {
            throw InvalidRequestFieldException("content", "기록·예정 메모는 내용을 적어야 합니다.")
        }
    }

    private fun dateOf(command: AdminSalesTimelineNoteCommand): LocalDate =
        command.date ?: if (command.type == SalesTimelineNoteType.SCHEDULED) {
            throw InvalidRequestFieldException("date", "예정 메모는 날짜를 적어야 합니다.")
        } else {
            LocalDate.now(clock)
        }

    private fun resultOf(note: SalesTimelineNote): AdminSalesTimelineNoteResult =
        AdminSalesTimelineNoteResult.from(note, salesTimelineNoteResultReader.readAdminNames(listOfNotNull(note.authorUserId)))
}
