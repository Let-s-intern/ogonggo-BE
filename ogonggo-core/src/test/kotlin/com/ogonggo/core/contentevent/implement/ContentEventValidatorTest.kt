package com.ogonggo.core.contentevent.implement

import com.ogonggo.core.advertisementexposure.domain.AdvertisementExposure
import com.ogonggo.core.advertisementexposure.domain.AdvertisementExposureTargetType
import com.ogonggo.core.advertisementexposure.persistence.AdvertisementExposureJpaRepository
import com.ogonggo.core.bootcamp.error.BootcampErrorCode
import com.ogonggo.core.bootcamp.implement.BootcampReader
import com.ogonggo.core.concern.error.ConcernErrorCode
import com.ogonggo.core.concern.implement.ConcernReader
import com.ogonggo.core.contentevent.domain.ContentEventSource
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.contentevent.domain.ContentEventType
import com.ogonggo.core.contentevent.implement.dto.ContentEventAppendDto
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.job.error.JobErrorCode
import com.ogonggo.core.job.implement.JobReader
import com.ogonggo.core.recruitmentpost.error.RecruitmentPostErrorCode
import com.ogonggo.core.recruitmentpost.implement.RecruitmentPostReader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import java.time.LocalDateTime

class ContentEventValidatorTest {

    private val jobReader = Mockito.mock(JobReader::class.java)
    private val bootcampReader = Mockito.mock(BootcampReader::class.java)
    private val concernReader = Mockito.mock(ConcernReader::class.java)
    private val recruitmentPostReader = Mockito.mock(RecruitmentPostReader::class.java)
    private val exposureRepository = Mockito.mock(AdvertisementExposureJpaRepository::class.java)
    private val validator = ContentEventValidator(jobReader, bootcampReader, concernReader, recruitmentPostReader, exposureRepository)

    @Test
    fun `게시 중이 아니거나 없는 대상의 이벤트는 그 건만 버린다`() {
        // given
        Mockito.`when`(jobReader.readPublished(HIDDEN_JOB_ID)).thenThrow(EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND))
        Mockito.`when`(bootcampReader.readPublic(MISSING_BOOTCAMP_ID, NOW))
            .thenThrow(EntityNotFoundException(BootcampErrorCode.BOOTCAMP_NOT_FOUND))
        val shown = view(ContentEventTargetType.JOB, JOB_ID)
        val hidden = view(ContentEventTargetType.JOB, HIDDEN_JOB_ID)
        val missingBootcamp = view(ContentEventTargetType.BOOTCAMP, MISSING_BOOTCAMP_ID)

        // when
        val storable = validator.filterStorable(listOf(shown, hidden, missingBootcamp, shown), NOW)

        // then
        assertEquals(listOf(shown, shown), storable)
    }

    @Test
    fun `공개된 취준고민과 모집글의 이벤트는 저장하고 지웠거나 숨긴 것은 버린다`() {
        // given
        Mockito.`when`(concernReader.read(HIDDEN_CONCERN_ID)).thenThrow(EntityNotFoundException(ConcernErrorCode.CONCERN_NOT_FOUND))
        Mockito.`when`(recruitmentPostReader.readPublished(HIDDEN_POST_ID))
            .thenThrow(EntityNotFoundException(RecruitmentPostErrorCode.RECRUITMENT_POST_NOT_FOUND))
        val concern = view(ContentEventTargetType.CONCERN, CONCERN_ID)
        val hiddenConcern = view(ContentEventTargetType.CONCERN, HIDDEN_CONCERN_ID)
        val post = view(ContentEventTargetType.RECRUITMENT_POST, POST_ID)
        val hiddenPost = view(ContentEventTargetType.RECRUITMENT_POST, HIDDEN_POST_ID)

        // when
        val storable = validator.filterStorable(listOf(concern, hiddenConcern, post, hiddenPost), NOW)

        // then
        assertEquals(listOf(concern, post), storable)
    }

    @Test
    fun `종류에 필요한 값이 없거나 스크롤이 아닌데 스크롤 값이 있으면 버린다`() {
        val noTarget = view(ContentEventTargetType.JOB, JOB_ID).copy(targetType = null, targetId = null)
        val impressionWithoutExposure = view(ContentEventTargetType.JOB, JOB_ID).copy(eventType = ContentEventType.IMPRESSION)
        val viewWithScroll = view(ContentEventTargetType.JOB, JOB_ID).copy(scrollPercent = 40)
        val scroll = view(ContentEventTargetType.JOB, JOB_ID).copy(eventType = ContentEventType.SCROLL, scrollPercent = 40, durationMs = 1000L)

        assertEquals(listOf(scroll), validator.filterStorable(listOf(noTarget, impressionWithoutExposure, viewWithScroll, scroll), NOW))
    }

    @Test
    fun `노출은 지우지 않았고 광고 공고면 대상과 같아야 한다`() {
        // given
        val jobPostingExposure = exposure(AdvertisementExposureTargetType.JOB, JOB_ID)
        val bannerExposure = exposure(targetType = null, targetId = null)
        Mockito.`when`(exposureRepository.findByIdAndDeletedAtIsNull(AD_CARD_EXPOSURE_ID)).thenReturn(jobPostingExposure)
        Mockito.`when`(exposureRepository.findByIdAndDeletedAtIsNull(BANNER_EXPOSURE_ID)).thenReturn(bannerExposure)
        val matched = view(ContentEventTargetType.JOB, JOB_ID).copy(exposureId = AD_CARD_EXPOSURE_ID)
        val otherTarget = view(ContentEventTargetType.JOB, OTHER_JOB_ID).copy(exposureId = AD_CARD_EXPOSURE_ID)
        val otherType = view(ContentEventTargetType.BOOTCAMP, JOB_ID).copy(exposureId = AD_CARD_EXPOSURE_ID)
        val deletedExposure = view(ContentEventTargetType.JOB, JOB_ID).copy(exposureId = DELETED_EXPOSURE_ID)
        val bannerClick = ContentEventAppendDto(
            eventType = ContentEventType.AD_CLICK,
            targetType = null,
            targetId = null,
            exposureId = BANNER_EXPOSURE_ID,
            userId = null,
            visitorId = VISITOR_ID,
            source = ContentEventSource.BANNER,
        )
        val viewFromBanner = view(ContentEventTargetType.JOB, OTHER_JOB_ID).copy(exposureId = BANNER_EXPOSURE_ID)

        // when
        val storable = validator.filterStorable(
            listOf(matched, otherTarget, otherType, deletedExposure, bannerClick, viewFromBanner),
            NOW,
        )

        // then
        assertEquals(listOf(matched, bannerClick, viewFromBanner), storable)
    }

    @Test
    fun `공고 카드 노출은 공개 중인 채용공고와 부트캠프만 저장한다`() {
        // given
        Mockito.`when`(jobReader.readPublished(HIDDEN_JOB_ID)).thenThrow(EntityNotFoundException(JobErrorCode.JOB_NOT_FOUND))
        Mockito.`when`(bootcampReader.readPublic(MISSING_BOOTCAMP_ID, NOW))
            .thenThrow(EntityNotFoundException(BootcampErrorCode.BOOTCAMP_NOT_FOUND))
        val job = cardImpression(ContentEventTargetType.JOB, JOB_ID)
        val hiddenJob = cardImpression(ContentEventTargetType.JOB, HIDDEN_JOB_ID)
        val bootcamp = cardImpression(ContentEventTargetType.BOOTCAMP, BOOTCAMP_ID)
        val missingBootcamp = cardImpression(ContentEventTargetType.BOOTCAMP, MISSING_BOOTCAMP_ID)

        // when
        val storable = validator.filterStorable(listOf(job, hiddenJob, bootcamp, missingBootcamp), NOW)

        // then
        assertEquals(listOf(job, bootcamp), storable)
    }

    @Test
    fun `공고 카드 노출은 취준고민과 모집글이면 공개 중이어도 저장하지 않는다`() {
        val concern = cardImpression(ContentEventTargetType.CONCERN, CONCERN_ID)
        val post = cardImpression(ContentEventTargetType.RECRUITMENT_POST, POST_ID)
        val job = cardImpression(ContentEventTargetType.JOB, JOB_ID)

        assertEquals(listOf(job), validator.filterStorable(listOf(concern, post, job), NOW))
        Mockito.verifyNoInteractions(concernReader, recruitmentPostReader)
    }

    @Test
    fun `공고 카드 노출은 대상이 없거나 광고 노출 id가 붙었으면 저장하지 않는다`() {
        // given
        val jobPostingExposure = exposure(AdvertisementExposureTargetType.JOB, JOB_ID)
        Mockito.`when`(exposureRepository.findByIdAndDeletedAtIsNull(AD_CARD_EXPOSURE_ID)).thenReturn(jobPostingExposure)
        val noTarget = cardImpression(ContentEventTargetType.JOB, JOB_ID).copy(targetType = null, targetId = null)
        val withExposure = cardImpression(ContentEventTargetType.JOB, JOB_ID).copy(exposureId = AD_CARD_EXPOSURE_ID)
        val plain = cardImpression(ContentEventTargetType.JOB, JOB_ID)

        // when
        val storable = validator.filterStorable(listOf(noTarget, withExposure, plain), NOW)

        // then
        assertEquals(listOf(plain), storable)
    }

    private fun cardImpression(targetType: ContentEventTargetType, targetId: Long) =
        view(targetType, targetId).copy(eventType = ContentEventType.CARD_IMPRESSION)

    private fun exposure(targetType: AdvertisementExposureTargetType?, targetId: Long?): AdvertisementExposure =
        Mockito.mock(AdvertisementExposure::class.java).also {
            Mockito.`when`(it.targetType).thenReturn(targetType)
            Mockito.`when`(it.targetId).thenReturn(targetId)
        }

    private fun view(targetType: ContentEventTargetType, targetId: Long) = ContentEventAppendDto(
        eventType = ContentEventType.VIEW,
        targetType = targetType,
        targetId = targetId,
        exposureId = null,
        userId = null,
        visitorId = VISITOR_ID,
        source = ContentEventSource.LIST,
    )

    private companion object {
        const val VISITOR_ID = "5f0c2e9e-1b7a-4c1e-9a43-0d2f3b6c7a11"
        const val JOB_ID = 15818L
        const val OTHER_JOB_ID = 15819L
        const val HIDDEN_JOB_ID = 20L
        const val BOOTCAMP_ID = 29L
        const val CONCERN_ID = 40L
        const val HIDDEN_CONCERN_ID = 41L
        const val POST_ID = 50L
        const val HIDDEN_POST_ID = 51L
        const val MISSING_BOOTCAMP_ID = 30L
        const val AD_CARD_EXPOSURE_ID = 31L
        const val BANNER_EXPOSURE_ID = 12L
        const val DELETED_EXPOSURE_ID = 99L
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 19, 10, 0)
    }
}
