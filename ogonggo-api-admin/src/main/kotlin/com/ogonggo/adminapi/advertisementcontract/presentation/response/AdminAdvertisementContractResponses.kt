package com.ogonggo.adminapi.advertisementcontract.presentation.response

import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractDetailResult
import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractProductResult
import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractSummaryResult
import com.ogonggo.adminapi.advertisementcontract.business.AdminAdvertisementContractTargetResult
import com.ogonggo.adminapi.advertisementcontract.business.AdminBusinessAccountIssueResult
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractCreativeMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractFormAnswer
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractInvoiceMethod
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPurpose
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportUnavailableReason
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractSource
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractStatus
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.user.domain.CompanyBusinessNumberType
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

private const val CONTRACT_NAME_DESCRIPTION =
    "계약 이름. 화면이 공고명 대신 보입니다. 어드민 계약은 운영자가 정하고, 신청 폼·비즈니스 공고 계약은 공고명과 같습니다."
private const val RECRUITMENT_TITLE_DESCRIPTION = "공고명. 어드민 계약은 비울 수 있어 null일 수 있습니다."
private const val PAID_DESCRIPTION = "결제 완료. 처음에는 false입니다."
private const val PAID_DATE_DESCRIPTION = "결제일(yyyy-MM-dd). 결제 완료가 아니어도 둘 수 있고 없으면 null입니다."

data class AdminAdvertisementContractSummaryResponse(
    val id: Long,
    val source: AdvertisementContractSource,
    val status: AdvertisementContractStatus,
    val promotionTarget: AdvertisementContractPromotionTarget,
    val targetId: Long?,
    val companyName: String,
    @field:Schema(description = CONTRACT_NAME_DESCRIPTION)
    val contractName: String,
    @field:Schema(description = RECRUITMENT_TITLE_DESCRIPTION, nullable = true)
    val recruitmentTitle: String?,
    val recruitmentDeadline: LocalDate?,
    val budgetAmount: Int?,
    val categories: List<AdvertisementProductCategory>,
    val paymentAmount: Int?,
    @field:Schema(description = PAID_DESCRIPTION)
    val paid: Boolean,
    @field:Schema(description = PAID_DATE_DESCRIPTION, nullable = true)
    val paidDate: LocalDate?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun from(result: AdminAdvertisementContractSummaryResult) = AdminAdvertisementContractSummaryResponse(
            id = result.id,
            source = result.source,
            status = result.status,
            promotionTarget = result.promotionTarget,
            targetId = result.targetId,
            companyName = result.companyName,
            contractName = result.contractName,
            recruitmentTitle = result.recruitmentTitle,
            recruitmentDeadline = result.recruitmentDeadline,
            budgetAmount = result.budgetAmount,
            categories = result.categories,
            paymentAmount = result.paymentAmount,
            paid = result.paid,
            paidDate = result.paidDate,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
        )
    }
}

data class AdminAdvertisementContractDetailResponse(
    val id: Long,
    val source: AdvertisementContractSource,
    val status: AdvertisementContractStatus,
    val userId: Long?,
    val targetId: Long?,
    val promotionTarget: AdvertisementContractPromotionTarget,
    val companyName: String,
    @field:Schema(description = CONTRACT_NAME_DESCRIPTION)
    val contractName: String,
    @field:Schema(description = RECRUITMENT_TITLE_DESCRIPTION, nullable = true)
    val recruitmentTitle: String?,
    val recruitmentUrl: String?,
    val recruitmentDeadline: LocalDate?,
    val purpose: AdvertisementContractPurpose?,
    val budgetAmount: Int?,
    val categories: List<AdvertisementProductCategory>,
    val scheduleRequest: String?,
    val advertisementRequest: String?,
    val managerName: String?,
    val email: String?,
    val phoneNumber: String?,
    @field:Schema(description = "신청 폼에서 받은 사업자 번호 종류. 보내지 않은 신청과 비즈니스 공고 계약은 null입니다.", nullable = true)
    val businessNumberType: CompanyBusinessNumberType?,
    @field:Schema(description = "하이픈 없는 사업자 번호. 해외 기업이거나 보내지 않은 신청, 비즈니스 공고 계약은 null입니다.", nullable = true)
    val businessNumber: String?,
    val invoiceMethod: AdvertisementContractInvoiceMethod?,
    val creativeMethod: AdvertisementContractCreativeMethod?,
    @field:ArraySchema(
        arraySchema = Schema(
            description = "신청 폼에서 칸이 따로 없는 문항의 답. 받은 순서대로입니다. 답 없이 낸 신청, 이 값이 생기기 전 신청, 비즈니스 공고 계약은 null입니다.",
            nullable = true,
        ),
    )
    val formAnswers: List<AdminAdvertisementContractFormAnswerResponse>?,
    val paymentAmount: Int?,
    @field:Schema(description = PAID_DESCRIPTION)
    val paid: Boolean,
    @field:Schema(description = PAID_DATE_DESCRIPTION, nullable = true)
    val paidDate: LocalDate?,
    val registeredAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    val products: List<AdminAdvertisementContractProductResponse>,
    @field:Schema(description = "리포트가 전체 숫자를 셀 대상 공고·부트캠프. 비즈니스 공고 계약의 공고가 맨 앞이고 뺄 수 없다. 없으면 빈 배열")
    val targets: List<AdminAdvertisementContractTargetResponse>,
) {
    companion object {
        fun from(result: AdminAdvertisementContractDetailResult) = AdminAdvertisementContractDetailResponse(
            id = result.id,
            source = result.source,
            status = result.status,
            userId = result.userId,
            targetId = result.targetId,
            promotionTarget = result.promotionTarget,
            companyName = result.companyName,
            contractName = result.contractName,
            recruitmentTitle = result.recruitmentTitle,
            recruitmentUrl = result.recruitmentUrl,
            recruitmentDeadline = result.recruitmentDeadline,
            purpose = result.purpose,
            budgetAmount = result.budgetAmount,
            categories = result.categories,
            scheduleRequest = result.scheduleRequest,
            advertisementRequest = result.advertisementRequest,
            managerName = result.managerName,
            email = result.email,
            phoneNumber = result.phoneNumber,
            businessNumberType = result.businessNumberType,
            businessNumber = result.businessNumber,
            invoiceMethod = result.invoiceMethod,
            creativeMethod = result.creativeMethod,
            formAnswers = result.formAnswers?.map(AdminAdvertisementContractFormAnswerResponse::from),
            paymentAmount = result.paymentAmount,
            paid = result.paid,
            paidDate = result.paidDate,
            registeredAt = result.registeredAt,
            updatedAt = result.updatedAt,
            products = result.products.map(AdminAdvertisementContractProductResponse::from),
            targets = result.targets.map(AdminAdvertisementContractTargetResponse::from),
        )
    }
}

data class AdminAdvertisementContractFormAnswerResponse(
    @field:Schema(description = "문항 키")
    val key: String,
    @field:Schema(description = "신청 당시 화면에 보인 문항 이름")
    val label: String,
    val value: String,
) {
    companion object {
        fun from(answer: AdvertisementContractFormAnswer) = AdminAdvertisementContractFormAnswerResponse(
            key = answer.key,
            label = answer.label,
            value = answer.value,
        )
    }
}

data class AdminAdvertisementContractProductResponse(
    val contractProductId: Long,
    val productId: Long,
    val productName: String,
    val category: AdvertisementProductCategory,
    val productDeleted: Boolean,
    @field:Schema(description = "게시 시작일. 게시 기간은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다. 기간을 넣기 전에 붙인 상품은 null", nullable = true)
    val startDate: LocalDate?,
    @field:Schema(description = "게시 종료일(이 날까지 게시). 게시 기간은 데이터 집계 기간이며 리포트는 이 기간의 데이터만 보여 줍니다. 기간을 넣기 전에 붙인 상품은 null", nullable = true)
    val endDate: LocalDate?,
    val addedAt: LocalDateTime,
    @field:Schema(description = "성과 리포트를 열 수 있는 상품인지")
    val reportAvailable: Boolean,
    @field:Schema(description = "리포트를 열 수 없는 이유. 기간 없음(NO_PERIOD), 채널 상품(NOT_EXPOSABLE). 열 수 있으면 null", nullable = true)
    val reportUnavailableReason: AdvertisementContractReportUnavailableReason?,
) {
    companion object {
        fun from(result: AdminAdvertisementContractProductResult) = AdminAdvertisementContractProductResponse(
            contractProductId = result.contractProductId,
            productId = result.productId,
            productName = result.productName,
            category = result.category,
            productDeleted = result.productDeleted,
            startDate = result.startDate,
            endDate = result.endDate,
            addedAt = result.addedAt,
            reportAvailable = result.reportAvailable,
            reportUnavailableReason = result.reportUnavailableReason,
        )
    }
}

data class AdminAdvertisementContractTargetResponse(
    val targetType: AdvertisementContractPromotionTarget,
    val targetId: Long,
    @field:Schema(description = "조회 시점의 공고·부트캠프 제목")
    val title: String,
    @field:Schema(description = "조회 시점의 회사명")
    val companyName: String,
) {
    companion object {
        fun from(result: AdminAdvertisementContractTargetResult) = AdminAdvertisementContractTargetResponse(
            targetType = result.targetType,
            targetId = result.targetId,
            title = result.title,
            companyName = result.companyName,
        )
    }
}

data class CreateAdminAdvertisementContractProductResponse(
    val id: Long,
)

data class CreateAdminAdvertisementContractResponse(
    @field:Schema(description = "만든 광고 계약 식별자")
    val id: Long,
)

data class AdminBusinessAccountIssueResponse(
    @field:Schema(description = "신청을 연결한 비즈니스 회원 식별자")
    val userId: Long,
    @field:Schema(description = "이번에 새로 만들었으면 true. 이때만 임시 비밀번호 메일을 보낸다")
    val created: Boolean,
    @field:Schema(description = "로그인 이메일(아이디). 신청서 이메일과 같다")
    val loginEmail: String,
    @field:Schema(description = "새로 만든 계정의 임시 비밀번호. 기존 계정에 연결만 했으면 null이다. 다시 조회할 수 없다", nullable = true)
    val temporaryPassword: String?,
    @field:Schema(description = "이번에 회원에 연결한 비회원 신청 수. 이 계약을 포함한다")
    val linkedContractCount: Int,
) {
    companion object {
        fun from(result: AdminBusinessAccountIssueResult) = AdminBusinessAccountIssueResponse(
            userId = result.userId,
            created = result.created,
            loginEmail = result.loginEmail,
            temporaryPassword = result.temporaryPassword,
            linkedContractCount = result.linkedContractCount,
        )
    }
}
