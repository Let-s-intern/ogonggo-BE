package com.ogonggo.adminapi.customer.business

import com.ogonggo.adminapi.customer.implement.CustomerCsvParser
import com.ogonggo.adminapi.error.InvalidRequestFieldException
import com.ogonggo.core.companyname.domain.CompanyIdentity
import com.ogonggo.core.customer.domain.CustomerCompanySortType
import com.ogonggo.core.customer.domain.CustomerManagementSearchCondition
import com.ogonggo.core.customer.implement.CustomerAppender
import com.ogonggo.core.customer.implement.CustomerManager
import com.ogonggo.core.customer.implement.CustomerReader
import com.ogonggo.core.customer.implement.dto.CustomerFieldsDto
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.user.domain.UserRole
import com.ogonggo.core.user.error.UserErrorCode
import com.ogonggo.core.user.implement.UserProfileReader
import com.ogonggo.core.user.implement.UserReader
import java.time.Clock
import java.time.LocalDateTime
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminCustomerService(
    private val customerReader: CustomerReader,
    private val customerAppender: CustomerAppender,
    private val customerManager: CustomerManager,
    private val userReader: UserReader,
    private val userProfileReader: UserProfileReader,
    private val customerCsvParser: CustomerCsvParser,
    private val clock: Clock,
) {

    fun getCustomers(condition: CustomerManagementSearchCondition, page: Int, size: Int): AdminCustomerPageResult {
        val result = customerReader.readManagementPage(condition, page, size)
        val managers = readManagers(result.items.mapNotNull { it.customer.managerUserId })
        return AdminCustomerPageResult(
            items = result.items.map { AdminCustomerSummary.from(it, managers) },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    fun getCompanies(
        condition: CustomerManagementSearchCondition,
        sort: CustomerCompanySortType,
        page: Int,
        size: Int,
    ): AdminCustomerCompanyPageResult {
        val result = customerReader.readCompanyPage(condition, sort, page, size)
        return AdminCustomerCompanyPageResult(
            items = result.items.map(AdminCustomerCompanySummary::from),
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    fun getCompanyFilterCounts(condition: CustomerManagementSearchCondition): AdminCustomerFilterCountResult {
        val counts = customerReader.countCompanyFilters(condition)
        return AdminCustomerFilterCountResult(
            total = counts.total,
            joined = counts.joined,
            notJoined = counts.notJoined,
            activeDeal = counts.activeDeal,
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

    fun getCustomer(customerId: Long): AdminCustomerResult {
        val detail = customerReader.readDetail(customerReader.read(customerId))
        val managers = readManagers(listOfNotNull(detail.overview.customer.managerUserId))
        return AdminCustomerResult.from(detail, managers)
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

    /**
     * CSV를 읽어 고객사를 한꺼번에 넣는다. 한 행이라도 잘못되면 아무것도 넣지 않고 모든 문제를 `[file]` 400으로 알린다.
     * 법인 표기·공백을 뺀 회사명과 이메일(대소문자 무시)이 모두 같은 고객사가 이미 있거나 파일 앞 행에 있으면 그 행은 건너뛴다.
     * 이메일이 없는 행은 같은 회사의 다른 담당자일 수 있어 중복으로 보지 않는다.
     */
    @Transactional
    fun importCsv(bytes: ByteArray): AdminCustomerCsvImportResult {
        val parsed = customerCsvParser.parse(bytes)
        if (parsed.errors.isNotEmpty()) {
            throw InvalidRequestFieldException("file", parsed.errors.summarize())
        }

        val seen = customerReader.readAll().mapNotNull { duplicateKey(it.companyName, it.email) }.toMutableSet()
        val toAppend = parsed.rows.filter { row ->
            val key = duplicateKey(row.companyName, row.email)
            key == null || seen.add(key)
        }
        customerAppender.appendAll(toAppend)
        return AdminCustomerCsvImportResult(createdCount = toAppend.size, skippedCount = parsed.rows.size - toAppend.size)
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

    private fun List<String>.summarize(): String {
        val shown = take(MAX_ERRORS_IN_MESSAGE).joinToString(", ")
        return if (size > MAX_ERRORS_IN_MESSAGE) "$shown 외 ${size - MAX_ERRORS_IN_MESSAGE}건" else shown
    }

    private fun duplicateKey(companyName: String, email: String?): String? {
        val normalizedEmail = email?.let(CompanyIdentity::normalizeEmail) ?: return null
        return CompanyIdentity.normalizeCompanyName(companyName) + "|" + normalizedEmail
    }

    /** 담당 관리자 이름. 프로필 이름이 없으면 닉네임이다. 프로필이 없으면 맵에 없다. */
    private fun readManagers(userIds: Collection<Long>): Map<Long, String?> =
        userProfileReader.readAll(userIds.toSet()).mapValues { (_, profile) -> profile.name ?: profile.nickname }

    private companion object {
        /** 오류 응답 메시지가 끝없이 길어지지 않게 앞쪽만 담는다. */
        const val MAX_ERRORS_IN_MESSAGE = 50
    }
}
