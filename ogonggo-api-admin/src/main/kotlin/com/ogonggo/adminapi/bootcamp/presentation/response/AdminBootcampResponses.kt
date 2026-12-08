package com.ogonggo.adminapi.bootcamp.presentation.response

import com.ogonggo.adminapi.bootcamp.business.AdminBootcampResult
import com.ogonggo.adminapi.bootcamp.business.AdminBootcampSummary
import com.ogonggo.adminapi.content.business.AdminContentVisibility
import com.ogonggo.core.bootcamp.domain.BootcampApplicationMethod
import com.ogonggo.core.bootcamp.domain.BootcampRecruitmentType
import com.ogonggo.core.bootcamp.domain.BootcampRecruitmentStatus
import com.ogonggo.core.bootcamp.domain.BootcampOperationType
import com.ogonggo.core.bootcamp.domain.BootcampTuitionType
import com.ogonggo.core.bootcamp.implement.dto.BootcampCurriculumDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampImageDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampPartnerDto
import com.ogonggo.core.contentreview.domain.ContentSource
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminBootcampSummaryResponse(
    val id: Long,
    val companyName: String,
    val title: String,
    val programType: String,
    val operationType: BootcampOperationType,
    val recruitmentType: BootcampRecruitmentType,
    val recruitmentStartAt: LocalDateTime?,
    val recruitmentEndAt: LocalDateTime?,
    val programStartDate: LocalDate,
    val programEndDate: LocalDate,
    val capacity: Int?,
    val tuitionType: BootcampTuitionType,
    val tuitionAmount: Long?,
    @Schema(description = "고용24에서 수집한 과정은 이미지가 없어 null입니다. 클라이언트가 기본 이미지를 보여 줍니다.")
    val representativeImageUrl: String?,
    val shortDescription: String,
    @Schema(description = "모집 상태입니다. 콘솔에서는 RECRUITING·CLOSED만 다룹니다.")
    val status: BootcampRecruitmentStatus,
    val closedAt: LocalDateTime?,
    val viewCount: Long,
    val bookmarkCount: Long,
    val commentCount: Long,
    val visibility: AdminContentVisibility,
    val source: ContentSource,
    @Schema(description = "크롤링·고용24 수집분은 null입니다.")
    val reviewStatus: ContentReviewStatus?,
    val registeredAt: LocalDateTime,
    @Schema(description = PRIORITY_EXPOSED_DESCRIPTION)
    val priorityExposed: Boolean,
    @Schema(description = ADMIN_REGISTERED_DESCRIPTION)
    val adminRegistered: Boolean,
    @Schema(description = OWNER_ORGANIZATION_NAME_DESCRIPTION)
    val ownerOrganizationName: String?,
    @Schema(description = OWNER_MANAGER_NAME_DESCRIPTION)
    val ownerManagerName: String?,
) {
    companion object {
        internal fun from(result: AdminBootcampSummary): AdminBootcampSummaryResponse = AdminBootcampSummaryResponse(
            id = result.id,
            companyName = result.companyName,
            title = result.title,
            programType = result.programType,
            operationType = result.operationType,
            recruitmentType = result.recruitmentType,
            recruitmentStartAt = result.recruitmentStartAt,
            recruitmentEndAt = result.recruitmentEndAt,
            programStartDate = result.programStartDate,
            programEndDate = result.programEndDate,
            capacity = result.capacity,
            tuitionType = result.tuitionType,
            tuitionAmount = result.tuitionAmount,
            representativeImageUrl = result.representativeImageUrl,
            shortDescription = result.shortDescription,
            status = result.status,
            closedAt = result.closedAt,
            viewCount = result.viewCount,
            bookmarkCount = result.bookmarkCount,
            commentCount = result.commentCount,
            visibility = result.visibility,
            source = result.source,
            reviewStatus = result.reviewStatus,
            registeredAt = result.registeredAt,
            priorityExposed = result.priorityExposed,
            adminRegistered = result.adminRegistered,
            ownerOrganizationName = result.ownerOrganizationName,
            ownerManagerName = result.ownerManagerName,
        )
    }
}

data class AdminBootcampDetailResponse(
    val id: Long,
    val companyName: String,
    val title: String,
    val programType: String,
    val operationType: BootcampOperationType,
    val recruitmentType: BootcampRecruitmentType,
    val recruitmentStartAt: LocalDateTime?,
    val recruitmentEndAt: LocalDateTime?,
    val programStartDate: LocalDate,
    val programEndDate: LocalDate,
    val capacity: Int?,
    val tuitionType: BootcampTuitionType,
    val tuitionAmount: Long?,
    @Schema(description = "고용24에서 수집한 과정은 이미지가 없어 null입니다. 클라이언트가 기본 이미지를 보여 줍니다.")
    val representativeImageUrl: String?,
    val shortDescription: String,
    @Schema(description = "모집 상태입니다. 콘솔에서는 RECRUITING·CLOSED만 다룹니다.")
    val status: BootcampRecruitmentStatus,
    val closedAt: LocalDateTime?,
    val viewCount: Long,
    val bookmarkCount: Long,
    val commentCount: Long,
    val visibility: AdminContentVisibility,
    val source: ContentSource,
    @Schema(description = "크롤링·고용24 수집분은 null입니다.")
    val reviewStatus: ContentReviewStatus?,
    val registeredAt: LocalDateTime,
    @Schema(description = PRIORITY_EXPOSED_DESCRIPTION)
    val priorityExposed: Boolean,
    @Schema(description = ADMIN_REGISTERED_DESCRIPTION)
    val adminRegistered: Boolean,
    @Schema(description = OWNER_ORGANIZATION_NAME_DESCRIPTION)
    val ownerOrganizationName: String?,
    @Schema(description = OWNER_MANAGER_NAME_DESCRIPTION)
    val ownerManagerName: String?,
    val content: String,
    val eligibilityAndSelectionProcess: String?,
    val logoUrl: String?,
    val instructorInfo: String?,
    val programFeatures: String?,
    val completionRequirements: String?,
    val applicationMethod: BootcampApplicationMethod,
    val applicationUrl: String?,
    val managerEmail: String?,
    val inquiryUrl: String?,
    val publicationStartAt: LocalDateTime?,
    val publicationEndAt: LocalDateTime?,
    val sourceUrl: String?,
    val partners: List<AdminBootcampPartnerResponse>,
    val curriculums: List<AdminBootcampCurriculumResponse>,
    @Schema(description = "상세에서만 보여 주는 사진입니다. 고용24에서 수집한 과정은 훈련기관 시설 사진이 들어 있고, 그 밖에는 빈 배열입니다.")
    val images: List<AdminBootcampImageResponse>,
) {
    companion object {
        internal fun from(result: AdminBootcampResult): AdminBootcampDetailResponse {
            val summary = result.summary
            return AdminBootcampDetailResponse(
                id = summary.id,
                companyName = summary.companyName,
                title = summary.title,
                programType = summary.programType,
                operationType = summary.operationType,
                recruitmentType = summary.recruitmentType,
                recruitmentStartAt = summary.recruitmentStartAt,
                recruitmentEndAt = summary.recruitmentEndAt,
                programStartDate = summary.programStartDate,
                programEndDate = summary.programEndDate,
                capacity = summary.capacity,
                tuitionType = summary.tuitionType,
                tuitionAmount = summary.tuitionAmount,
                representativeImageUrl = summary.representativeImageUrl,
                shortDescription = summary.shortDescription,
                status = summary.status,
                closedAt = summary.closedAt,
                viewCount = summary.viewCount,
                bookmarkCount = summary.bookmarkCount,
                commentCount = summary.commentCount,
                visibility = summary.visibility,
                source = summary.source,
                reviewStatus = summary.reviewStatus,
                registeredAt = summary.registeredAt,
                priorityExposed = summary.priorityExposed,
                adminRegistered = summary.adminRegistered,
                ownerOrganizationName = summary.ownerOrganizationName,
                ownerManagerName = summary.ownerManagerName,
                content = result.content,
                eligibilityAndSelectionProcess = result.eligibilityAndSelectionProcess,
                logoUrl = result.logoUrl,
                instructorInfo = result.instructorInfo,
                programFeatures = result.programFeatures,
                completionRequirements = result.completionRequirements,
                applicationMethod = result.applicationMethod,
                applicationUrl = result.applicationUrl,
                managerEmail = result.managerEmail,
                inquiryUrl = result.inquiryUrl,
                publicationStartAt = result.publicationStartAt,
                publicationEndAt = result.publicationEndAt,
                sourceUrl = result.sourceUrl,
                partners = result.partners.map(AdminBootcampPartnerResponse::from),
                curriculums = result.curriculums.map(AdminBootcampCurriculumResponse::from),
                images = result.images.map(AdminBootcampImageResponse::from),
            )
        }
    }
}

data class AdminBootcampImageResponse(
    val url: String,
    @Schema(description = "사진 설명입니다. 예: 강의실, 안내데스크", nullable = true)
    val caption: String?,
    val displayOrder: Int,
) {
    companion object {
        internal fun from(image: BootcampImageDto.Response): AdminBootcampImageResponse =
            AdminBootcampImageResponse(url = image.url, caption = image.caption, displayOrder = image.displayOrder)
    }
}

data class AdminBootcampPartnerResponse(
    val name: String,
    val displayOrder: Int,
) {
    companion object {
        internal fun from(partner: BootcampPartnerDto.Response): AdminBootcampPartnerResponse =
            AdminBootcampPartnerResponse(name = partner.name, displayOrder = partner.displayOrder)
    }
}

data class AdminBootcampCurriculumResponse(
    val startWeek: Int,
    val endWeek: Int,
    val subtitle: String,
    val displayOrder: Int,
) {
    companion object {
        internal fun from(curriculum: BootcampCurriculumDto.Response): AdminBootcampCurriculumResponse =
            AdminBootcampCurriculumResponse(
                startWeek = curriculum.startWeek,
                endWeek = curriculum.endWeek,
                subtitle = curriculum.subtitle,
                displayOrder = curriculum.displayOrder,
            )
    }
}

private const val PRIORITY_EXPOSED_DESCRIPTION =
    "기업회원 공고 우선 노출을 이 과정에 줄지입니다. 기업회원 과정(source = COMPANY)에만 영향이 있고, " +
        "다른 경로 과정은 저장한 값(기본 true)을 그대로 보여 줍니다. 전체 설정(company-content-priority)이 켜져 있고 " +
        "이 값이 true인 마감 전 과정만 공개 목록 맨 앞에 둡니다."

private const val ADMIN_REGISTERED_DESCRIPTION =
    "운영자가 비즈니스 회원 대신 등록한 과정(대리 등록)인지입니다. 회원이 직접 등록했거나 수집한 과정은 false입니다. " +
        "회원이 나중에 고쳐도 바뀌지 않습니다."

private const val OWNER_ORGANIZATION_NAME_DESCRIPTION =
    "과정을 등록한 비즈니스 회원의 기관명입니다. 과정의 운영사(companyName)와 다를 수 있습니다. " +
        "소유자가 없는 수집 과정이거나 회원의 기업 정보가 없으면 null입니다."

private const val OWNER_MANAGER_NAME_DESCRIPTION =
    "과정을 등록한 비즈니스 회원의 담당자 이름입니다. 소유자가 없는 수집 과정이거나 회원의 기업 정보가 없으면 null입니다."
