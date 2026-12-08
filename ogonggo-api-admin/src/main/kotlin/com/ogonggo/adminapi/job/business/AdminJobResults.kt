package com.ogonggo.adminapi.job.business

import com.ogonggo.adminapi.content.business.AdminContentVisibility
import com.ogonggo.core.job.domain.JobApplicationMethod
import com.ogonggo.core.job.domain.JobEducationLevel
import com.ogonggo.core.job.domain.JobEmploymentType
import com.ogonggo.core.job.domain.JobExperienceType
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.domain.JobField
import com.ogonggo.core.job.domain.JobPublicationStatus
import com.ogonggo.core.job.domain.JobRecruitmentStatus
import com.ogonggo.core.job.domain.JobRecruitmentType
import com.ogonggo.core.job.domain.JobRole
import com.ogonggo.core.job.domain.JobAnalysisContent
import com.ogonggo.core.job.implement.dto.JobAnalysisViewDto
import com.ogonggo.core.job.implement.dto.JobMetricDto
import com.ogonggo.core.job.implement.dto.JobPageDto
import com.ogonggo.core.region.domain.Region
import com.ogonggo.core.region.domain.SubRegion
import com.ogonggo.core.contentreview.domain.ContentSource
import com.ogonggo.core.contentreview.domain.ContentReviewStatus
import com.ogonggo.core.user.implement.dto.CompanyProfileDto
import java.time.LocalDateTime

data class AdminJobPageResult(
    val items: List<AdminJobSummary>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    companion object {
        internal fun from(
            result: JobPageDto,
            metrics: Map<Long, JobMetricDto>,
            ownerProfiles: Map<Long, CompanyProfileDto>,
        ): AdminJobPageResult = AdminJobPageResult(
            items = result.jobs.map { job ->
                AdminJobSummary.from(
                    job = job,
                    metric = metrics[job.requiredId()] ?: JobMetricDto.EMPTY,
                    ownerProfile = job.ownerUserId?.let(ownerProfiles::get),
                )
            },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }
}

/** 오늘의 공고 한 건이다. 목록과 같은 항목에 운영자가 적은 추천 문구를 더한다. */
data class AdminTodayJobSummary(
    val job: AdminJobSummary,
    val recommendationTitle: String,
    val recommendationDescription: String,
)

/** 목록에는 본문 칸을 싣지 않는다. 한 페이지가 수백 KB가 되므로 본문은 상세에서만 준다. */
data class AdminJobSummary(
    val id: Long,
    val title: String,
    val companyName: String,
    val employmentType: JobEmploymentType,
    val experienceType: JobExperienceType,
    val jobField: JobField?,
    val jobRole: JobRole?,
    val educationLevel: JobEducationLevel,
    val recruitmentType: JobRecruitmentType,
    val recruitmentStartAt: LocalDateTime?,
    val recruitmentEndAt: LocalDateTime?,
    val region: Region?,
    val subRegion: SubRegion?,
    val closedAt: LocalDateTime?,
    val viewCount: Long,
    val bookmarkCount: Long,
    val commentCount: Long,
    val visibility: AdminContentVisibility,
    val source: ContentSource,
    val reviewStatus: ContentReviewStatus?,
    val recruitmentStatus: JobRecruitmentStatus,
    val registeredAt: LocalDateTime,
    /** 운영자가 검수 완료한 일시다. 미검수면 null이다. */
    val inspectedAt: LocalDateTime?,
    /** 공고 원문 주소다. 운영자가 목록에서 원문을 열어 볼 수 있게 싣는다. */
    val sourceUrl: String?,
    /** 기업회원 공고 우선 노출을 이 공고에 줄지다. 기업회원 공고에만 영향이 있다. */
    val priorityExposed: Boolean,
    /** 운영자가 기업회원 대신 등록한 공고인지다. */
    val adminRegistered: Boolean,
    /** 공고를 등록한 비즈니스 회원의 기관명이다. 소유자가 없거나 기업 정보가 없으면 null이다. */
    val ownerOrganizationName: String?,
    /** 공고를 등록한 비즈니스 회원의 담당자 이름이다. 소유자가 없거나 기업 정보가 없으면 null이다. */
    val ownerManagerName: String?,
) {
    companion object {
        internal fun from(job: Job, metric: JobMetricDto, ownerProfile: CompanyProfileDto?): AdminJobSummary = AdminJobSummary(
            id = job.requiredId(),
            title = job.title,
            companyName = job.companyName,
            employmentType = job.employmentType,
            experienceType = job.experienceType,
            jobField = job.jobField,
            jobRole = job.jobRole,
            educationLevel = job.educationLevel,
            recruitmentType = job.recruitmentType,
            recruitmentStartAt = job.recruitmentStartAt,
            recruitmentEndAt = job.recruitmentEndAt,
            region = job.region,
            subRegion = job.subRegion,
            closedAt = job.closedAt,
            viewCount = metric.viewCount,
            bookmarkCount = metric.bookmarkCount,
            commentCount = metric.commentCount,
            visibility = AdminContentVisibility.of(job.publicationStatus == JobPublicationStatus.PUBLISHED),
            source = job.source,
            reviewStatus = job.reviewStatus,
            recruitmentStatus = job.recruitmentStatus,
            registeredAt = job.createdAt,
            inspectedAt = job.inspectedAt,
            sourceUrl = job.sourceUrl,
            priorityExposed = job.priorityExposed,
            adminRegistered = job.adminRegistered,
            ownerOrganizationName = ownerProfile?.organizationName,
            ownerManagerName = ownerProfile?.managerName,
        )
    }
}

/** 목록 항목에 수정할 수 있는 공고 정보, 본문 칸과 원문을 더한 값이다. AI 서버가 못 읽어 온 본문 칸은 비어 있을 수 있다. */
data class AdminJobResult(
    val summary: AdminJobSummary,
    val parentCompanyName: String?,
    val industry: String?,
    val coverImageUrl: String?,
    val logoUrl: String?,
    val experienceMinYears: Int?,
    val recruitmentHeadcount: Int?,
    val closesWhenFilled: Boolean?,
    val autoCloseEnabled: Boolean?,
    val applicationMethod: JobApplicationMethod?,
    val applyEmail: String?,
    val inquiryEmail: String?,
    val companyAndTeamIntroduction: String?,
    val responsibilities: String?,
    val qualifications: String?,
    val preferredQualifications: String?,
    val compensation: String?,
    val benefits: String?,
    val hiringProcess: String?,
    val recruitmentNotice: String?,
    /** AI 서버가 보낸 원문 HTML이다. 원문이 없는 공고는 null이다. */
    val sourceHtml: String?,
    /** 저장된 공고 분석이다. 본문이 바뀌어도 싣는다. 분석이 없으면 null이다. */
    val analysis: JobAnalysisContent?,
    /** 분석이 지금 본문으로 만든 것인지. 분석이 없거나 다시 분석을 기다리면 false다. */
    val analysisCurrent: Boolean,
    /** 운영자가 고친 분석이면 고친 일시다. AI 서버 분석이거나 분석이 없으면 null이다. */
    val analysisEditedAt: LocalDateTime? = null,
    /** 운영자가 공고 내용을 마지막으로 고친 일시다. 값이 있으면 AI 서버의 다시 수집이 내용과 원문을 바꾸지 않는다. */
    val contentEditedAt: LocalDateTime? = null,
) {
    companion object {
        internal fun from(
            job: Job,
            metric: JobMetricDto,
            sourceHtml: String?,
            analysis: JobAnalysisViewDto?,
            ownerProfile: CompanyProfileDto?,
        ): AdminJobResult = AdminJobResult(
            summary = AdminJobSummary.from(job, metric, ownerProfile),
            parentCompanyName = job.parentCompanyName,
            industry = job.industry,
            coverImageUrl = job.coverImageUrl,
            logoUrl = job.logoUrl,
            experienceMinYears = job.experienceMinYears,
            recruitmentHeadcount = job.recruitmentHeadcount,
            closesWhenFilled = job.closesWhenFilled,
            autoCloseEnabled = job.autoCloseEnabled,
            applicationMethod = job.applicationMethod,
            applyEmail = job.applyEmail,
            inquiryEmail = job.inquiryEmail,
            companyAndTeamIntroduction = job.companyAndTeamIntroduction,
            responsibilities = job.responsibilities,
            qualifications = job.qualifications,
            preferredQualifications = job.preferredQualifications,
            compensation = job.compensation,
            benefits = job.benefits,
            hiringProcess = job.hiringProcess,
            recruitmentNotice = job.recruitmentNotice,
            sourceHtml = sourceHtml,
            analysis = analysis?.content,
            analysisCurrent = analysis?.current ?: false,
            analysisEditedAt = analysis?.editedAt,
            contentEditedAt = job.contentEditedAt,
        )
    }
}

internal fun Job.requiredId(): Long = checkNotNull(id) { "채용공고 식별자가 없습니다." }
