package com.ogonggo.adminapi.customer.business

import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.adminapi.salestimelinenote.business.AdminSalesScheduledNoteResult
import com.ogonggo.adminapi.salestimelinenote.implement.SalesTimelineNoteResultReader
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.domain.CustomerStage
import com.ogonggo.core.customer.implement.CustomerAppender
import com.ogonggo.core.customer.implement.CustomerManager
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteTargetType
import com.ogonggo.core.salestimelinenote.domain.SalesTimelineNoteType
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteAppender
import com.ogonggo.core.salestimelinenote.implement.SalesTimelineNoteReader
import com.ogonggo.core.salestimelinenote.implement.dto.SalesTimelineNoteAppendDto
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserReader
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminCustomerService(
    private val customerReader: CustomerReader,
    private val customerAppender: CustomerAppender,
    private val customerManager: CustomerManager,
    private val salesTimelineNoteReader: SalesTimelineNoteReader,
    private val salesTimelineNoteAppender: SalesTimelineNoteAppender,
    private val salesTimelineNoteResultReader: SalesTimelineNoteResultReader,
    private val userReader: UserReader,
    private val clock: Clock,
) {

    fun getCustomers(condition: CustomerManagementSearchCondition, page: Int, size: Int): AdminCustomerPageResult {
        val result = customerReader.readManagementPage(condition, page, size)
        val managers = salesTimelineNoteResultReader.readAdminNames(result.items.mapNotNull { it.customer.managerUserId })
        val ids = result.items.map { it.customer.requiredId() }
        val lastDates = salesTimelineNoteReader.readLastNoteDates(SalesTimelineNoteTargetType.CUSTOMER, ids)
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(SalesTimelineNoteTargetType.CUSTOMER, ids, LocalDate.now(clock))
        return AdminCustomerPageResult(
            items = result.items.map {
                val customerId = it.customer.requiredId()
                AdminCustomerSummary.from(
                    overview = it,
                    managers = managers,
                    lastContactedDate = lastDates[customerId],
                    nextScheduledNote = nextScheduled[customerId]?.let(AdminSalesScheduledNoteResult::from),
                )
            },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    fun getFilterCounts(condition: CustomerManagementSearchCondition): AdminCustomerFilterCountResult {
        val counts = customerReader.countFilters(condition)
        return AdminCustomerFilterCountResult(
            total = counts.total,
            joined = counts.joined,
            notJoined = counts.notJoined,
            activeDeal = counts.activeDeal,
        )
    }

    /** 세일즈 상세 모달. 타임라인·광고 계약·회원 연결을 함께 싣는다. */
    fun getCustomer(customerId: Long): AdminCustomerResult {
        val detail = customerReader.readDetail(customerReader.read(customerId))
        val managers = salesTimelineNoteResultReader.readAdminNames(listOfNotNull(detail.overview.customer.managerUserId))
        val nextScheduled = salesTimelineNoteReader.readNextScheduled(
            SalesTimelineNoteTargetType.CUSTOMER,
            listOf(customerId),
            LocalDate.now(clock),
        )[customerId]
        return AdminCustomerResult.from(
            detail = detail,
            managers = managers,
            timelineNotes = salesTimelineNoteResultReader.readAll(SalesTimelineNoteTargetType.CUSTOMER, customerId),
            nextScheduledNote = nextScheduled?.let(AdminSalesScheduledNoteResult::from),
        )
    }

    /** 같은 회사 사람 추가도 회사명을 채워 이 API로 만든다. */
    @Transactional
    fun createCustomer(fields: CustomerFieldsDto): Long {
        validateManager(fields.managerUserId)
        return customerAppender.append(fields).requiredId()
    }

    @Transactional
    fun replaceCustomer(customerId: Long, fields: CustomerFieldsDto) {
        val customer = customerReader.readForUpdate(customerId)
        validateManager(fields.managerUserId)
        customerManager.replace(customer, fields)
    }

    /** 단계를 바꾸고 오늘 날짜의 상태변경 메모를 남긴다. 같은 단계면 아무것도 하지 않는다. */
    @Transactional
    fun changeStage(customerId: Long, adminUserId: Long, stage: CustomerStage, content: String?) {
        val customer = customerReader.readForUpdate(customerId)
        if (customer.stage == stage) return
        val previous = customerManager.changeStage(customer, stage)
        salesTimelineNoteAppender.append(
            SalesTimelineNoteAppendDto(
                targetType = SalesTimelineNoteTargetType.CUSTOMER,
                targetId = customerId,
                noteType = SalesTimelineNoteType.STAGE_CHANGE,
                noteDate = LocalDate.now(clock),
                channels = emptySet(),
                content = content,
                authorUserId = adminUserId,
                fromStage = previous.name,
                toStage = stage.name,
            ),
        )
    }

    @Transactional
    fun deleteCustomer(customerId: Long) {
        customerManager.delete(customerReader.readForDelete(customerId), LocalDateTime.now(clock))
    }

    /** 후보에서 고르거나 직접 검색한 기업 회원과 잇는다. 다른 회원과 이어져 있으면 바꾼다. */
    @Transactional
    fun linkMember(customerId: Long, userId: Long) {
        customerReader.readForUpdate(customerId)
        if (userReader.read(userId).role != UserRole.COMPANY) {
            throw EntityNotFoundException(UserErrorCode.USER_NOT_FOUND)
        }
        customerManager.linkMember(customerId, userId)
    }

    @Transactional
    fun unlinkMember(customerId: Long) {
        customerReader.readForUpdate(customerId)
        customerManager.unlinkMember(customerId)
    }

    /** 담당자는 관리자 회원이어야 한다. 아니면 요청 칸 오류로 알린다. */
    private fun validateManager(managerUserId: Long?) {
        if (managerUserId == null) return
        if (userReader.readRoles(listOf(managerUserId))[managerUserId] != UserRole.ADMIN) {
            throw InvalidRequestFieldException("managerUserId", "관리자 회원이 아닙니다.")
        }
    }
}
