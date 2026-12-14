package com.ogonggo.core.bootcamp.implement

import com.ogonggo.core.advertisementcontract.implement.AdvertisementContractManager
import com.ogonggo.core.bootcamp.domain.Bootcamp
import com.ogonggo.core.bootcamp.domain.BootcampApplicationMethod
import com.ogonggo.core.bootcamp.domain.BootcampApplicationStatus
import com.ogonggo.core.bootcamp.domain.BootcampBookmarkSearchCondition
import com.ogonggo.core.bootcamp.domain.BootcampCategory
import com.ogonggo.core.bootcamp.domain.BootcampPublicationStatus
import com.ogonggo.core.bootcamp.domain.BootcampRecruitmentType
import com.ogonggo.core.bootcamp.domain.BootcampSearchCondition
import com.ogonggo.core.bootcamp.domain.BootcampSortType
import com.ogonggo.core.bootcamp.domain.BootcampRecruitmentStatus
import com.ogonggo.core.bootcamp.domain.BootcampOperationType
import com.ogonggo.core.bootcamp.domain.BootcampTuitionType
import com.ogonggo.core.bootcamp.error.BootcampErrorCode
import com.ogonggo.core.bootcamp.implement.dto.BootcampAppendDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampCurriculumDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampImageDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampMetricDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampPageDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampPartnerDto
import com.ogonggo.core.bootcamp.implement.dto.BootcampUpdateDto
import com.ogonggo.core.bootcamp.persistence.BootcampBookmarkJpaRepository
import com.ogonggo.core.bootcamp.persistence.BootcampCurriculumJpaRepository
import com.ogonggo.core.bootcamp.persistence.BootcampMetricJpaRepository
import com.ogonggo.core.bootcamp.persistence.BootcampPartnerJpaRepository
import com.ogonggo.core.bootcamp.persistence.BootcampQueryRepository
import com.ogonggo.core.jpa.CoreJpaConfiguration
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.contentreview.domain.ContentSource
import com.ogonggo.core.contentreview.implement.ContentRejectionManager
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ContextConfiguration

@DataJpaTest
@ContextConfiguration(classes = [CoreJpaConfiguration::class])
@Import(
    BootcampReader::class,
    BootcampQueryRepository::class,
    BootcampContentReader::class,
    BootcampAppender::class,
    BootcampManager::class,
    AdvertisementContractManager::class,
    BootcampMetricReader::class,
    BootcampMetricManager::class,
    BootcampMetricAppender::class,
    BootcampBookmarkManager::class,
    BootcampBookmarkReader::class,
    ContentRejectionManager::class,
)
internal class BootcampImplementPersistenceTest @Autowired constructor(
    private val bootcampReader: BootcampReader,
    private val bootcampAppender: BootcampAppender,
    private val bootcampManager: BootcampManager,
    private val bootcampContentReader: BootcampContentReader,
    private val bootcampMetricReader: BootcampMetricReader,
    private val bootcampMetricManager: BootcampMetricManager,
    private val bootcampBookmarkManager: BootcampBookmarkManager,
    private val bootcampBookmarkReader: BootcampBookmarkReader,
    private val bootcampBookmarkRepository: BootcampBookmarkJpaRepository,
    private val bootcampMetricRepository: BootcampMetricJpaRepository,
    private val bootcampPartnerRepository: BootcampPartnerJpaRepository,
    private val bootcampCurriculumRepository: BootcampCurriculumJpaRepository,
) {

    @Test
    fun `Appender로 저장하고 Reader로 조회한다`() {
        val savedBootcamp = bootcampAppender.append(createCommand())

        assertNotNull(savedBootcamp.id)
        assertEquals(savedBootcamp.id, bootcampReader.read(checkNotNull(savedBootcamp.id)).id)
    }

    @Test
    fun `Appender는 파트너사와 커리큘럼을 함께 저장한다`() {
        val savedBootcamp = bootcampAppender.append(
            createCommand(
                partners = listOf(BootcampPartnerDto.Request("오공고 파트너", 0)),
                curriculums = listOf(BootcampCurriculumDto.Request(1, 4, "Spring 기초", 0)),
            ),
        )
        val bootcampId = checkNotNull(savedBootcamp.id)

        assertEquals(
            listOf("오공고 파트너"),
            bootcampPartnerRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId).map { it.partnerName },
        )
        assertEquals(
            listOf("Spring 기초"),
            bootcampCurriculumRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId).map { it.subtitle },
        )
    }

    @Test
    fun `Manager는 파트너사와 커리큘럼을 전체 교체한다`() {
        val savedBootcamp = bootcampAppender.append(
            createCommand(
                partners = listOf(BootcampPartnerDto.Request("기존 파트너", 0)),
                curriculums = listOf(BootcampCurriculumDto.Request(1, 2, "기존 과정", 0)),
            ),
        )
        val bootcampId = checkNotNull(savedBootcamp.id)

        bootcampManager.update(
            savedBootcamp,
            updateCommand(
                partners = listOf(BootcampPartnerDto.Request("신규 파트너", 0)),
                curriculums = listOf(BootcampCurriculumDto.Request(3, 6, "심화 과정", 0)),
            ),
        )

        assertEquals(
            listOf("신규 파트너"),
            bootcampPartnerRepository.findAllByBootcampIdAndDeletedAtIsNullOrderByDisplayOrderAsc(bootcampId)
                .map { it.partnerName },
        )
        assertEquals(
            listOf("심화 과정"),
            bootcampCurriculumRepository.findAllByBootcampIdAndDeletedAtIsNullOrderByDisplayOrderAsc(bootcampId)
                .map { it.subtitle },
        )
        assertEquals(2, bootcampPartnerRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId).size)
        assertEquals(2, bootcampCurriculumRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId).size)
        assertEquals(
            true,
            bootcampPartnerRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId)
                .first { it.partnerName == "기존 파트너" }.deletedAt != null,
        )
        assertEquals(
            true,
            bootcampCurriculumRepository.findAllByBootcampIdOrderByDisplayOrderAsc(bootcampId)
                .first { it.subtitle == "기존 과정" }.deletedAt != null,
        )
    }

    @Test
    fun `동일 파트너사를 재등록하면 삭제된 연결을 복구한다`() {
        val savedBootcamp = bootcampAppender.append(
            createCommand(partners = listOf(BootcampPartnerDto.Request("동일 파트너", 0))),
        )
        val bootcampId = checkNotNull(savedBootcamp.id)
        val partnerId = bootcampPartnerRepository.findAllByBootcampId(bootcampId).single().id

        bootcampManager.update(savedBootcamp, updateCommand(partners = emptyList(), curriculums = emptyList()))
        bootcampManager.update(
            savedBootcamp,
            updateCommand(
                partners = listOf(BootcampPartnerDto.Request("동일 파트너", 3)),
                curriculums = emptyList(),
            ),
        )

        val partners = bootcampPartnerRepository.findAllByBootcampId(bootcampId)
        assertEquals(1, partners.size)
        assertEquals(partnerId, partners.single().id)
        assertEquals(null, partners.single().deletedAt)
        assertEquals(3, partners.single().displayOrder)
    }

    @Test
    fun `ContentReader는 활성 파트너사와 커리큘럼만 순서대로 조회한다`() {
        val savedBootcamp = bootcampAppender.append(
            createCommand(
                partners = listOf(
                    BootcampPartnerDto.Request("두 번째", 2),
                    BootcampPartnerDto.Request("첫 번째", 1),
                ),
                curriculums = listOf(
                    BootcampCurriculumDto.Request(5, 8, "심화", 2),
                    BootcampCurriculumDto.Request(1, 4, "기초", 1),
                ),
            ),
        )
        val bootcampId = checkNotNull(savedBootcamp.id)

        bootcampManager.update(
            savedBootcamp,
            updateCommand(
                partners = listOf(BootcampPartnerDto.Request("첫 번째", 0)),
                curriculums = listOf(BootcampCurriculumDto.Request(9, 12, "프로젝트", 0)),
            ),
        )

        assertEquals(listOf("첫 번째"), bootcampContentReader.readPartners(bootcampId).map { it.name })
        assertEquals(listOf("프로젝트"), bootcampContentReader.readCurriculums(bootcampId).map { it.subtitle })
    }

    @Test
    fun `ContentReader는 등록한 사진을 노출 순서대로 조회한다`() {
        val savedBootcamp = bootcampAppender.append(
            createCommand().copy(
                images = listOf(
                    BootcampImageDto.Request("https://cdn.ogonggo.test/room.jpg", "강의실", 1),
                    BootcampImageDto.Request("https://cdn.ogonggo.test/desk.jpg", null, 0),
                ),
            ),
        )

        assertEquals(
            listOf(
                BootcampImageDto.Response("https://cdn.ogonggo.test/desk.jpg", null, 0),
                BootcampImageDto.Response("https://cdn.ogonggo.test/room.jpg", "강의실", 1),
            ),
            bootcampContentReader.readImages(checkNotNull(savedBootcamp.id)),
        )
    }

    @Test
    fun `사용자 조회는 게시된 부트캠프만 반환한다`() {
        val savedBootcamp = bootcampAppender.append(createCommand())
        val bootcampId = checkNotNull(savedBootcamp.id)

        val exception = assertThrows(EntityNotFoundException::class.java) {
            bootcampReader.readPublic(bootcampId)
        }
        assertEquals(BootcampErrorCode.BOOTCAMP_NOT_FOUND, exception.errorCode)

        val lockedBootcamp = bootcampReader.readForUpdate(bootcampId)
        bootcampManager.startRecruitment(lockedBootcamp)

        assertEquals(
            BootcampRecruitmentStatus.RECRUITING,
            bootcampReader.readPublic(bootcampId).status,
        )
    }

    @Test
    fun `사용자 조회는 공고 공개 기간 안의 부트캠프만 반환한다`() {
        val publicationStartAt = LocalDateTime.of(2026, 9, 1, 0, 0)
        val publicationEndAt = LocalDateTime.of(2026, 9, 30, 23, 59)
        val savedBootcamp = bootcampAppender.append(
            createCommand(
                publicationStartAt = publicationStartAt,
                publicationEndAt = publicationEndAt,
            ),
        )
        val bootcampId = checkNotNull(savedBootcamp.id)
        bootcampManager.startRecruitment(bootcampReader.readForUpdate(bootcampId))

        assertThrows(EntityNotFoundException::class.java) {
            bootcampReader.readPublic(bootcampId, publicationStartAt.minusNanos(1))
        }
        assertEquals(bootcampId, bootcampReader.readPublic(bootcampId, publicationStartAt).id)
        assertEquals(bootcampId, bootcampReader.readPublic(bootcampId, publicationEndAt).id)
        assertThrows(EntityNotFoundException::class.java) {
            bootcampReader.readPublic(bootcampId, publicationEndAt.plusNanos(1))
        }
    }

    @Test
    fun `사용자 부트캠프 목록은 게시 및 공개 기간 조건을 적용해 최신순으로 페이징한다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val first = bootcampAppender.append(createCommand())
        val latestVisible = bootcampAppender.append(createCommand(publicationEndAt = now.plusDays(1)))
        val future = bootcampAppender.append(createCommand(publicationStartAt = now.plusDays(1)))
        listOf(first, latestVisible, future).forEach(bootcampManager::startRecruitment)

        val firstPage = publicPage(page = 0, size = 1, now = now)
        val secondPage = publicPage(page = 1, size = 1, now = now)

        assertEquals(listOf(latestVisible.id), firstPage.bootcamps.map { it.id })
        assertEquals(listOf(first.id), secondPage.bootcamps.map { it.id })
        assertEquals(2L, firstPage.totalElements)
        assertEquals(true, firstPage.hasNext)
        assertEquals(false, secondPage.hasNext)
    }

    @Test
    fun `분류로 목록을 좁힌다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val kdt = bootcampAppender.append(work24Command("A-1", programType = BootcampCategory.KDT_PROGRAM_TYPE))
        // 고용24가 같은 조건으로 함께 주는 다른 훈련유형은 KDT가 아니다.
        val otherWork24 = bootcampAppender.append(work24Command("B-1", programType = "국가기간전략산업직종"))
        // 크롤러가 등록한 부트캠프는 새싹이다.
        val sesac = bootcampAppender.append(createCommand())
        listOf(kdt, otherWork24, sesac).forEach(bootcampManager::startRecruitment)

        assertEquals(
            listOf(kdt.id),
            publicPage(condition = BootcampSearchCondition(category = BootcampCategory.KDT), now = now).bootcamps.map { it.id },
        )
        assertEquals(
            listOf(sesac.id),
            publicPage(condition = BootcampSearchCondition(category = BootcampCategory.SESAC), now = now).bootcamps.map { it.id },
        )
        assertEquals(3L, publicPage(now = now).totalElements)
    }

    @Test
    fun `모집 상태로 목록을 좁힌다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val recruiting = bootcampAppender.append(createCommand())
        val closed = bootcampAppender.append(createCommand())
        listOf(recruiting, closed).forEach(bootcampManager::startRecruitment)
        bootcampManager.close(closed, now)
        // 임시저장은 공개 목록에 보이지 않는다.
        bootcampAppender.append(createCommand())

        assertEquals(
            listOf(recruiting.id),
            publicPage(condition = BootcampSearchCondition(recruitmentStatus = BootcampRecruitmentStatus.RECRUITING), now = now).bootcamps.map { it.id },
        )
        assertEquals(
            listOf(closed.id),
            publicPage(condition = BootcampSearchCondition(recruitmentStatus = BootcampRecruitmentStatus.CLOSED), now = now).bootcamps.map { it.id },
        )
        assertEquals(2L, publicPage(now = now).totalElements)
    }

    @Test
    fun `공개 목록은 기업 연계 과정을 먼저 두고 그 안에서 고른 정렬을 따른다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val linkedOld = bootcampAppender.append(work24Command("A-1", enterpriseLinked = true))
        val plainPopular = bootcampAppender.append(createCommand())
        val linkedPopular = bootcampAppender.append(work24Command("B-1", enterpriseLinked = true))
        val plainLatest = bootcampAppender.append(createCommand())
        listOf(linkedOld, plainPopular, linkedPopular, plainLatest).forEach(bootcampManager::startRecruitment)
        repeat(3) { bootcampMetricManager.increaseViewCount(checkNotNull(plainPopular.id), NOW) }
        bootcampMetricManager.increaseViewCount(checkNotNull(linkedOld.id), NOW)

        assertEquals(
            listOf(linkedPopular.id, linkedOld.id, plainLatest.id, plainPopular.id),
            publicPage(now = now).bootcamps.map { it.id },
        )
        // 조회 수가 가장 많아도 기업 연계 과정 뒤에 온다.
        assertEquals(
            listOf(linkedOld.id, linkedPopular.id, plainPopular.id, plainLatest.id),
            publicPage(sortType = BootcampSortType.VIEW_COUNT, now = now).bootcamps.map { it.id },
        )
    }

    @Test
    fun `공개 목록은 마감되지 않은 비즈니스 등록 과정을 기업 연계 과정보다도 앞에 둔다`() {
        val companyOpen = approvedCompanyBootcamp()
        val linked = bootcampAppender.append(work24Command("A-1", enterpriseLinked = true))
        val plain = bootcampAppender.append(createCommand())
        listOf(linked, plain).forEach(bootcampManager::startRecruitment)
        val companyClosed = approvedCompanyBootcamp()
        bootcampManager.close(companyClosed, NOW)

        // 모집 종료 일시(8월 31일) 전
        val beforeDeadline = LocalDateTime.of(2026, 8, 15, 12, 0)
        assertEquals(
            listOf(companyOpen.id, linked.id, companyClosed.id, plain.id),
            publicPage(now = beforeDeadline).bootcamps.map { it.id },
        )
        assertEquals(
            listOf(companyOpen.id, linked.id),
            publicPage(sortType = BootcampSortType.VIEW_COUNT, now = beforeDeadline).bootcamps.take(2).map { it.id },
        )
        // 종료 일시가 지나면 자동 마감 전이라도 다른 부트캠프와 같이 정렬한다.
        assertEquals(
            listOf(linked.id, companyClosed.id, plain.id, companyOpen.id),
            publicPage(now = LocalDateTime.of(2026, 9, 15, 12, 0)).bootcamps.map { it.id },
        )
    }

    @Test
    fun `우선 노출을 끄면 마감되지 않은 비즈니스 등록 과정도 앞에 두지 않고 기업 연계 과정만 먼저 둔다`() {
        val companyOpen = approvedCompanyBootcamp()
        val linked = bootcampAppender.append(work24Command("A-1", enterpriseLinked = true))
        val plain = bootcampAppender.append(createCommand())
        listOf(linked, plain).forEach(bootcampManager::startRecruitment)

        val beforeDeadline = LocalDateTime.of(2026, 8, 15, 12, 0)
        assertEquals(
            listOf(linked.id, plain.id, companyOpen.id),
            publicPage(now = beforeDeadline, companyFirst = false).bootcamps.map { it.id },
        )
        assertEquals(
            linked.id,
            publicPage(sortType = BootcampSortType.VIEW_COUNT, now = beforeDeadline, companyFirst = false).bootcamps.first().id,
        )
    }

    @Test
    fun `과정별 우선 노출을 끈 비즈니스 등록 과정은 전체 설정이 켜져 있어도 앞에 두지 않고 다시 켜면 다음 조회부터 앞에 둔다`() {
        // given
        val companyExposed = approvedCompanyBootcamp()
        val companyOptedOut = approvedCompanyBootcamp()
        val linked = bootcampAppender.append(work24Command("A-1", enterpriseLinked = true))
        bootcampManager.startRecruitment(linked)
        val beforeDeadline = LocalDateTime.of(2026, 8, 15, 12, 0)

        // when
        bootcampManager.changePriorityExposed(bootcampReader.read(checkNotNull(companyOptedOut.id)), false)
        val optedOut = publicPage(now = beforeDeadline).bootcamps.map { it.id }
        bootcampManager.changePriorityExposed(bootcampReader.read(checkNotNull(companyOptedOut.id)), true)
        val restored = publicPage(now = beforeDeadline).bootcamps.map { it.id }

        // then
        // 끈 과정은 기업 연계 과정 뒤, 다른 과정과 같은 자리로 간다.
        assertEquals(listOf(companyExposed.id, linked.id, companyOptedOut.id), optedOut)
        assertEquals(listOf(companyOptedOut.id, companyExposed.id, linked.id), restored)
    }

    /** 비즈니스 등록 부트캠프는 검수를 승인해야 게시된다. */
    private fun approvedCompanyBootcamp(): Bootcamp {
        val bootcamp = bootcampAppender.append(
            createCommand(ownerUserId = USER_ID, publicationStatus = BootcampPublicationStatus.DRAFT),
        )
        bootcampManager.startRecruitment(bootcamp)
        bootcampManager.approveReview(bootcamp, NOW)
        return bootcamp
    }

    @Test
    fun `검색어는 회사명과 프로그램명을 대소문자 없이 찾고 다른 필터와 함께 걸린다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val byTitle = bootcampAppender.append(
            createCommand(companyName = "다른 교육사", title = "Spring 백엔드 부트캠프", tuitionType = BootcampTuitionType.FREE),
        )
        val byCompany = bootcampAppender.append(
            work24Command("A-1").copy(companyName = "SPRING 교육사", title = "데이터 부트캠프"),
        )
        val unrelated = bootcampAppender.append(
            createCommand(companyName = "다른 교육사", title = "디자인 부트캠프", tuitionType = BootcampTuitionType.FREE),
        )
        listOf(byTitle, byCompany, unrelated).forEach(bootcampManager::startRecruitment)

        assertEquals(
            listOf(byCompany.id, byTitle.id),
            publicPage(condition = BootcampSearchCondition(keyword = "spring"), now = now).bootcamps.map { it.id },
        )
        // 검색어는 필터와 AND로 결합한다.
        assertEquals(
            listOf(byTitle.id),
            publicPage(
                condition = BootcampSearchCondition(category = BootcampCategory.SESAC, keyword = "spring"),
                now = now,
            ).bootcamps.map { it.id },
        )
        // 공백만 있는 검색어는 검색하지 않은 것과 같다.
        assertEquals(3L, publicPage(condition = BootcampSearchCondition(keyword = " "), now = now).totalElements)
    }

    /** 고용24에서 수집한 부트캠프다. 외부 식별값이 있어야 한다. */
    private fun work24Command(
        externalId: String,
        programType: String = BootcampCategory.KDT_PROGRAM_TYPE,
        enterpriseLinked: Boolean = false,
    ): BootcampAppendDto = createCommand().copy(
        programType = programType,
        source = ContentSource.WORK24,
        externalId = externalId,
        enterpriseLinked = enterpriseLinked,
    )

    private fun publicPage(
        condition: BootcampSearchCondition = BootcampSearchCondition.NONE,
        sortType: BootcampSortType = BootcampSortType.LATEST,
        page: Int = 0,
        size: Int = 10,
        now: LocalDateTime,
        companyFirst: Boolean = true,
    ): BootcampPageDto = bootcampReader.readPublicPage(
        condition = condition,
        sortType = sortType,
        page = page,
        size = size,
        companyFirst = companyFirst,
        now = now,
    )

    @Test
    fun `사용자 부트캠프 목록의 페이지 범위를 검증한다`() {
        val none = BootcampSearchCondition.NONE
        val latest = BootcampSortType.LATEST
        assertThrows(IllegalArgumentException::class.java) { bootcampReader.readPublicPage(none, latest, -1, 20, true) }
        assertThrows(IllegalArgumentException::class.java) { bootcampReader.readPublicPage(none, latest, 0, 0, true) }
        assertThrows(IllegalArgumentException::class.java) { bootcampReader.readPublicPage(none, latest, 0, 101, true) }
    }

    @Test
    fun `공개 시작과 종료가 각각 없으면 공개 기간을 개방한다`() {
        val boundary = LocalDateTime.of(2026, 9, 1, 0, 0)
        val noStart = bootcampAppender.append(createCommand(publicationEndAt = boundary))
        val noStartId = checkNotNull(noStart.id)
        bootcampManager.startRecruitment(bootcampReader.readForUpdate(noStartId))

        assertEquals(noStartId, bootcampReader.readPublic(noStartId, boundary.minusDays(1)).id)
        assertThrows(EntityNotFoundException::class.java) {
            bootcampReader.readPublic(noStartId, boundary.plusNanos(1))
        }

        val noEnd = bootcampAppender.append(createCommand(publicationStartAt = boundary))
        val noEndId = checkNotNull(noEnd.id)
        bootcampManager.startRecruitment(bootcampReader.readForUpdate(noEndId))

        assertThrows(EntityNotFoundException::class.java) {
            bootcampReader.readPublic(noEndId, boundary.minusNanos(1))
        }
        assertEquals(noEndId, bootcampReader.readPublic(noEndId, boundary.plusDays(1)).id)
    }

    @Test
    fun `삭제된 부트캠프는 Reader에서 조회하지 않는다`() {
        val savedBootcamp = bootcampAppender.append(createCommand())
        val bootcampId = checkNotNull(savedBootcamp.id)
        val lockedBootcamp = bootcampReader.readForUpdate(bootcampId)

        bootcampManager.delete(lockedBootcamp, java.time.LocalDateTime.of(2026, 8, 26, 12, 0))

        assertThrows(EntityNotFoundException::class.java) { bootcampReader.read(bootcampId) }
        assertThrows(EntityNotFoundException::class.java) { bootcampReader.readForUpdate(bootcampId) }
    }

    @Test
    fun `크롤러는 원문 URL이 있는 수집 부트캠프만 찾고 기업회원이나 원문 없는 부트캠프는 찾지 못한다`() {
        val crawled = checkNotNull(bootcampAppender.append(createCommand(sourceUrl = CRAWLED_URL)).id)
        val company = checkNotNull(
            bootcampAppender.append(
                createCommand(
                    ownerUserId = USER_ID,
                    sourceUrl = COMPANY_URL,
                    publicationStatus = BootcampPublicationStatus.DRAFT,
                ),
            ).id,
        )
        val withoutSource = checkNotNull(bootcampAppender.append(createCommand()).id)

        assertEquals(true, bootcampReader.existsBySourceUrl(CRAWLED_URL))
        assertEquals(crawled, bootcampReader.readCrawledForUpdate(crawled).id)
        assertEquals(crawled, bootcampReader.readCrawledBySourceUrl(CRAWLED_URL).id)
        listOf(company, withoutSource).forEach { bootcampId ->
            assertThrows(EntityNotFoundException::class.java) { bootcampReader.readCrawledForUpdate(bootcampId) }
            assertThrows(EntityNotFoundException::class.java) { bootcampReader.readCrawledForDelete(bootcampId) }
        }
        assertThrows(EntityNotFoundException::class.java) { bootcampReader.readCrawledBySourceUrl(COMPANY_URL) }

        bootcampManager.delete(bootcampReader.readCrawledForDelete(crawled), NOW)
        bootcampManager.delete(bootcampReader.readCrawledForDelete(crawled), NOW.plusDays(1))

        assertEquals(false, bootcampReader.existsBySourceUrl(CRAWLED_URL))
        assertThrows(EntityNotFoundException::class.java) { bootcampReader.readCrawledForUpdate(crawled) }
        assertThrows(EntityNotFoundException::class.java) { bootcampReader.readCrawledBySourceUrl(CRAWLED_URL) }
        assertEquals(NOW, bootcampReader.readIncludingDeleted(crawled).deletedAt)
    }

    private fun createCommand(
        publicationStartAt: LocalDateTime? = null,
        publicationEndAt: LocalDateTime? = null,
        partners: List<BootcampPartnerDto.Request> = emptyList(),
        curriculums: List<BootcampCurriculumDto.Request> = emptyList(),
        companyName: String = "오공고 교육사",
        title: String = "백엔드 부트캠프",
        tuitionType: BootcampTuitionType = BootcampTuitionType.FREE,
        publicationStatus: BootcampPublicationStatus =
            BootcampPublicationStatus.PUBLISHED,
        ownerUserId: Long? = null,
        sourceUrl: String? = null,
    ): BootcampAppendDto = BootcampAppendDto(
        ownerUserId = ownerUserId,
        sourceUrl = sourceUrl,
        companyName = companyName,
        title = title,
        programType = "개발",
        operationType = BootcampOperationType.ONLINE,
        recruitmentType = BootcampRecruitmentType.PERIOD,
        recruitmentStartAt = LocalDateTime.of(2026, 8, 1, 0, 0),
        recruitmentEndAt = LocalDateTime.of(2026, 8, 31, 23, 59),
        programStartDate = LocalDate.of(2026, 9, 1),
        programEndDate = LocalDate.of(2026, 12, 1),
        capacity = 30,
        tuitionType = tuitionType,
        tuitionAmount = 0,
        representativeImageUrl = "https://example.com/images/bootcamp.png",
        shortDescription = "백엔드 개발자로 성장하는 12주",
        content = "부트캠프 상세 내용",
        applicationMethod = BootcampApplicationMethod.EXTERNAL_PAGE,
        applicationUrl = "https://example.com/apply",
        publicationStartAt = publicationStartAt,
        publicationEndAt = publicationEndAt,
        // 소유자가 없는 부트캠프라 검수 없이 게시할 수 있다. 공개 여부는 모집 상태와 공개 기간으로 가른다.
        publicationStatus = publicationStatus,
        partners = partners,
        curriculums = curriculums,
    )

    @Test
    fun `마감 임박순은 종료 일시가 남은 부트캠프를 가까운 순서로 두고 상시 모집과 마감 부트캠프를 차례로 뒤에 둔다`() {
        val later = bootcampAppender.append(createCommand().copy(recruitmentEndAt = LocalDateTime.of(2026, 10, 20, 23, 59)))
        val alwaysOpen = bootcampAppender.append(
            createCommand().copy(recruitmentType = BootcampRecruitmentType.ALWAYS_OPEN, recruitmentEndAt = null),
        )
        val closed = bootcampAppender.append(createCommand().copy(recruitmentEndAt = LocalDateTime.of(2026, 10, 10, 23, 59)))
        val sooner = bootcampAppender.append(createCommand().copy(recruitmentEndAt = LocalDateTime.of(2026, 9, 20, 23, 59)))
        // 기본 모집 종료 일시(8월 31일)가 지났지만 자동 마감 전이라 모집 중으로 남은 부트캠프다.
        val expired = bootcampAppender.append(createCommand())
        listOf(later, alwaysOpen, closed, sooner, expired).forEach(bootcampManager::startRecruitment)
        bootcampManager.close(closed, NOW)

        assertEquals(
            listOf(sooner.id, later.id, alwaysOpen.id, expired.id, closed.id),
            publicPage(sortType = BootcampSortType.DEADLINE, now = LocalDateTime.of(2026, 9, 15, 12, 0)).bootcamps.map { it.id },
        )
    }

    @Test
    fun `조회수순은 조회 수 내림차순이며 같으면 최신순으로 정렬한다`() {
        val now = LocalDateTime.of(2026, 9, 15, 12, 0)
        val quiet = bootcampAppender.append(createCommand())
        val tied = bootcampAppender.append(createCommand())
        val popular = bootcampAppender.append(createCommand())
        listOf(quiet, tied, popular).forEach(bootcampManager::startRecruitment)
        repeat(2) { bootcampMetricManager.increaseViewCount(checkNotNull(popular.id), NOW) }
        bootcampMetricManager.increaseViewCount(checkNotNull(tied.id), NOW)

        val page = bootcampReader.readPublicPage(
            condition = BootcampSearchCondition.NONE,
            sortType = BootcampSortType.VIEW_COUNT,
            page = 0,
            size = 10,
            companyFirst = true,
            now = now,
        )

        assertEquals(listOf(popular.id, tied.id, quiet.id), page.bootcamps.map { it.id })
        assertEquals(3L, page.totalElements)
    }

    @Test
    fun `조회 수는 지표 행이 없으면 만들고 있으면 증가시킨다`() {
        val bootcampId = checkNotNull(bootcampAppender.append(createCommand()).id)

        bootcampMetricManager.increaseViewCount(bootcampId, NOW)

        assertEquals(1L, bootcampMetricReader.read(bootcampId).viewCount)

        bootcampMetricManager.increaseViewCount(bootcampId, NOW.plusMinutes(1))

        assertEquals(2L, bootcampMetricReader.read(bootcampId).viewCount)
        assertEquals(1, bootcampMetricRepository.findAllByBootcampIdIn(listOf(bootcampId)).size)
    }

    @Test
    fun `지표를 한 번에 조회하며 지표 행이 없는 부트캠프는 0으로 채운다`() {
        val viewedId = checkNotNull(bootcampAppender.append(createCommand()).id)
        val untouchedId = checkNotNull(bootcampAppender.append(createCommand()).id)
        bootcampMetricManager.increaseViewCount(viewedId, NOW)

        val metrics = bootcampMetricReader.readAll(listOf(viewedId, untouchedId))

        assertEquals(1L, metrics[viewedId]?.viewCount)
        assertEquals(0L, metrics[untouchedId]?.viewCount)
        assertEquals(emptyMap<Long, BootcampMetricDto>(), bootcampMetricReader.readAll(emptyList()))
    }

    @Test
    fun `북마크 등록과 해제와 재등록은 행을 보존하고 지표는 다시 세어 맞춘다`() {
        val bootcampId = checkNotNull(bootcampAppender.append(createCommand()).id)

        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW)
        bootcampMetricManager.syncBookmarkCount(bootcampId, NOW)

        assertEquals(1L, bootcampMetricReader.read(bootcampId).bookmarkCount)
        assertEquals(setOf(bootcampId), bootcampBookmarkReader.readBookmarkedBootcampIds(USER_ID, listOf(bootcampId)))

        bootcampBookmarkManager.delete(USER_ID, bootcampId, NOW.plusMinutes(1))
        bootcampBookmarkManager.delete(USER_ID, bootcampId, NOW.plusMinutes(2))
        bootcampMetricManager.syncBookmarkCount(bootcampId, NOW)

        assertEquals(0L, bootcampMetricReader.read(bootcampId).bookmarkCount)
        assertEquals(emptySet<Long>(), bootcampBookmarkReader.readBookmarkedBootcampIds(USER_ID, listOf(bootcampId)))
        // 이미 해제된 북마크를 다시 해제해도 최초 해제 일시가 덮어써지지 않는다.
        assertEquals(
            NOW.plusMinutes(1),
            bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)?.deletedAt,
        )

        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW.plusMinutes(3))
        bootcampMetricManager.syncBookmarkCount(bootcampId, NOW)

        val restored = bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)
        assertEquals(1L, bootcampMetricReader.read(bootcampId).bookmarkCount)
        assertEquals(null, restored?.deletedAt)
        // 북마크 목록이 수정 일시로 정렬하므로 복구는 벌크 갱신에서도 수정 일시를 남겨야 한다.
        assertEquals(NOW.plusMinutes(3), restored?.updatedAt)
        assertEquals(1L, bootcampBookmarkRepository.count())
    }

    @Test
    fun `신청 단계는 선후 관계 없이 어느 단계로든 옮기고 같은 단계로 다시 옮겨도 결과가 같다`() {
        // given
        val bootcampId = startedRecruitmentBootcampId()
        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW)

        // when
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.COMPLETED, NOW.plusMinutes(1))
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.COMPLETED, NOW.plusMinutes(2))

        // then
        val completed = bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)
        assertEquals(BootcampApplicationStatus.COMPLETED, completed?.applicationStatus)
        // 이미 옮긴 단계로 다시 옮기면 갱신하지 않으므로 목록 순서가 바뀌지 않는다.
        assertEquals(NOW.plusMinutes(1), completed?.updatedAt)

        bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.APPLIED, NOW.plusMinutes(3))
        assertEquals(BootcampApplicationStatus.APPLIED, bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)?.applicationStatus)
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.SCRAPPED, NOW.plusMinutes(4))
        assertEquals(BootcampApplicationStatus.SCRAPPED, bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)?.applicationStatus)
    }

    @Test
    fun `북마크가 없거나 해제되었으면 신청 단계를 옮기지 못한다`() {
        // given
        val bootcampId = startedRecruitmentBootcampId()
        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW)
        bootcampBookmarkManager.delete(USER_ID, bootcampId, NOW.plusMinutes(1))

        // when
        val deleted = assertThrows(EntityNotFoundException::class.java) {
            bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.PREPARING, NOW.plusMinutes(2))
        }
        val otherUser = assertThrows(EntityNotFoundException::class.java) {
            bootcampBookmarkManager.changeApplicationStatus(OTHER_USER_ID, bootcampId, BootcampApplicationStatus.PREPARING, NOW.plusMinutes(2))
        }

        // then
        assertEquals(BootcampErrorCode.BOOTCAMP_BOOKMARK_NOT_FOUND, deleted.errorCode)
        assertEquals(BootcampErrorCode.BOOTCAMP_BOOKMARK_NOT_FOUND, otherUser.errorCode)
    }

    @Test
    fun `해제 후 다시 등록한 북마크는 스크랩 단계에서 시작한다`() {
        // given
        val bootcampId = startedRecruitmentBootcampId()
        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW)
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, bootcampId, BootcampApplicationStatus.PREPARING, NOW.plusMinutes(1))
        bootcampBookmarkManager.delete(USER_ID, bootcampId, NOW.plusMinutes(2))

        // when
        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW.plusMinutes(3))

        // then
        assertEquals(BootcampApplicationStatus.SCRAPPED, bootcampBookmarkRepository.findByBootcampIdAndUserId(bootcampId, USER_ID)?.applicationStatus)
    }

    @Test
    fun `북마크 목록은 신청 단계로 좁히고 옮긴 북마크를 그 단계의 맨 앞에 둔다`() {
        // given
        val first = startedRecruitmentBootcampId()
        val second = startedRecruitmentBootcampId()
        val scrapped = startedRecruitmentBootcampId()
        bootcampBookmarkManager.append(USER_ID, first, NOW)
        bootcampBookmarkManager.append(USER_ID, second, NOW.plusMinutes(1))
        bootcampBookmarkManager.append(USER_ID, scrapped, NOW.plusMinutes(2))

        // when
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, second, BootcampApplicationStatus.PREPARING, NOW.plusMinutes(3))
        bootcampBookmarkManager.changeApplicationStatus(USER_ID, first, BootcampApplicationStatus.PREPARING, NOW.plusMinutes(4))

        // then
        val preparing = readBookmarks(BootcampBookmarkSearchCondition(applicationStatus = BootcampApplicationStatus.PREPARING))
        assertEquals(listOf(first, second), preparing.bootcamps.map { it.id })
        assertEquals(2L, preparing.totalElements)
        val scrappedPage = readBookmarks(BootcampBookmarkSearchCondition(applicationStatus = BootcampApplicationStatus.SCRAPPED))
        assertEquals(listOf(scrapped), scrappedPage.bootcamps.map { it.id })
        assertEquals(1L, scrappedPage.totalElements)
        assertEquals(3L, readBookmarks(BootcampBookmarkSearchCondition.NONE).totalElements)
    }

    @Test
    fun `이미 등록한 북마크를 다시 등록하면 유니크 제약이 막는다`() {
        val bootcampId = checkNotNull(bootcampAppender.append(createCommand()).id)
        bootcampBookmarkManager.append(USER_ID, bootcampId, NOW)

        val duplicate = assertThrows(ConflictException::class.java) {
            bootcampBookmarkManager.append(USER_ID, bootcampId, NOW.plusMinutes(1))
        }

        assertEquals(BootcampErrorCode.BOOTCAMP_BOOKMARK_ALREADY_EXISTS, duplicate.errorCode)
    }

    @Test
    fun `북마크 목록은 공개된 부트캠프만 최근 북마크 순으로 반환한다`() {
        val olderId = startedRecruitmentBootcampId()
        val newerId = startedRecruitmentBootcampId()
        val draftId = checkNotNull(bootcampAppender.append(createCommand()).id)
        bootcampBookmarkManager.append(USER_ID, olderId, NOW)
        bootcampBookmarkManager.append(USER_ID, newerId, NOW.plusMinutes(1))
        bootcampBookmarkManager.append(USER_ID, draftId, NOW.plusMinutes(2))

        val page = bootcampBookmarkReader.readBookmarkedPublicPage(USER_ID, BootcampSearchCondition.NONE, 0, 10, NOW)

        // 게시되지 않은 부트캠프는 북마크가 있어도 목록에서 빠진다.
        assertEquals(listOf(newerId, olderId), page.bootcamps.map { it.id })
        assertEquals(2L, page.totalElements)

        bootcampBookmarkManager.delete(USER_ID, newerId, NOW.plusMinutes(3))

        assertEquals(
            listOf(olderId),
            bootcampBookmarkReader.readBookmarkedPublicPage(USER_ID, BootcampSearchCondition.NONE, 0, 10, NOW).bootcamps.map { it.id },
        )
    }

    @Test
    fun `북마크 목록은 공개 목록과 같은 필터와 검색어로 좁히고 전체 건수에도 반영한다`() {
        // given
        val target = startedRecruitmentBootcampId(
            createCommand(title = "Spring 백엔드 부트캠프", tuitionType = BootcampTuitionType.FREE),
        )
        val otherCategory = startedRecruitmentBootcampId(
            work24Command("A-1").copy(title = "Spring 백엔드 부트캠프"),
        )
        val otherTitle = startedRecruitmentBootcampId(
            createCommand(title = "디자인 부트캠프", tuitionType = BootcampTuitionType.FREE),
        )
        listOf(target, otherCategory, otherTitle).forEach { bootcampBookmarkManager.append(USER_ID, it, NOW) }
        // 북마크하지 않은 부트캠프는 조건에 맞아도 나오지 않는다.
        startedRecruitmentBootcampId(createCommand(title = "Spring 백엔드 부트캠프", tuitionType = BootcampTuitionType.FREE))

        // when
        val page = bootcampBookmarkReader.readBookmarkedPublicPage(
            userId = USER_ID,
            condition = BootcampSearchCondition(category = BootcampCategory.SESAC, keyword = "spring"),
            page = 0,
            size = 10,
            now = NOW,
        )

        // then
        assertEquals(listOf(target), page.bootcamps.map { it.id })
        assertEquals(1L, page.totalElements)
    }

    @Test
    fun `북마크 목록의 페이지 요청 범위를 검증한다`() {
        assertThrows(IllegalArgumentException::class.java) {
            bootcampBookmarkReader.readBookmarkedPublicPage(USER_ID, BootcampSearchCondition.NONE, -1, 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            bootcampBookmarkReader.readBookmarkedPublicPage(USER_ID, BootcampSearchCondition.NONE, 0, 0)
        }
        assertEquals(emptySet<Long>(), bootcampBookmarkReader.readBookmarkedBootcampIds(USER_ID, emptyList()))
    }

    private fun readBookmarks(bookmarkCondition: BootcampBookmarkSearchCondition): BootcampPageDto =
        bootcampBookmarkReader.readBookmarkedPublicPage(
            userId = USER_ID,
            condition = BootcampSearchCondition.NONE,
            page = 0,
            size = 10,
            now = NOW,
            bookmarkCondition = bookmarkCondition,
        )

    private fun startedRecruitmentBootcampId(command: BootcampAppendDto = createCommand()): Long {
        val bootcampId = checkNotNull(bootcampAppender.append(command).id)
        bootcampManager.startRecruitment(bootcampReader.readForUpdate(bootcampId))
        return bootcampId
    }

    private fun updateCommand(
        partners: List<BootcampPartnerDto.Request>,
        curriculums: List<BootcampCurriculumDto.Request>,
    ): BootcampUpdateDto = BootcampUpdateDto(
        companyName = "변경 교육사",
        title = "변경 부트캠프",
        programType = "데이터",
        operationType = BootcampOperationType.OFFLINE,
        recruitmentType = BootcampRecruitmentType.PERIOD,
        recruitmentStartAt = LocalDateTime.of(2026, 9, 1, 0, 0),
        recruitmentEndAt = LocalDateTime.of(2026, 9, 30, 23, 59),
        programStartDate = LocalDate.of(2026, 10, 1),
        programEndDate = LocalDate.of(2027, 1, 1),
        tuitionType = BootcampTuitionType.PAID,
        tuitionAmount = 1_000_000,
        representativeImageUrl = "https://example.com/images/updated.png",
        shortDescription = "데이터 분석가로 성장하는 12주",
        content = "변경된 부트캠프 상세 내용",
        applicationMethod = BootcampApplicationMethod.EMAIL,
        partners = partners,
        curriculums = curriculums,
    )

    companion object {
        private const val USER_ID = 17L
        private const val OTHER_USER_ID = 23L
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 8, 28, 10, 0)
        private const val CRAWLED_URL = "https://example.com/bootcamps/crawled"
        private const val COMPANY_URL = "https://example.com/bootcamps/company"
    }
}
