package com.ogonggo.core.advertisementcontract.implement

import com.ogonggo.core.advertisementcontract.domain.AdvertisementContract
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractProduct
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractPromotionTarget
import com.ogonggo.core.advertisementcontract.domain.AdvertisementContractReportUnavailableReason
import com.ogonggo.core.advertisementcontract.error.AdvertisementContractErrorCode
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractActiveDailyDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractActiveReportDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportCsvRowDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportAudienceDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportDailyDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportGradeDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportExposureDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportJobFieldDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportPostingDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportProductDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportProductSumDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportScrollStepDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportSourceDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportSummaryDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetMatchDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTargetTotalDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTotalDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractReportTotalSumDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementContractTargetDto
import com.ogonggo.core.advertisementcontract.implement.dto.AdvertisementReportInsightDto
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractExposureQueryRepository
import com.ogonggo.core.advertisementcontract.persistence.AdvertisementContractProductJpaRepository
import com.ogonggo.core.advertisementexposure.domain.AdvertisementExposure
import com.ogonggo.core.advertisementexposure.domain.AdvertisementExposureTargetType
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProduct
import com.ogonggo.core.advertisementproduct.domain.AdvertisementProductCategory
import com.ogonggo.core.advertisementproduct.implement.AdvertisementProductReader
import com.ogonggo.core.bootcamp.implement.BootcampBookmarkReader
import com.ogonggo.core.bootcamp.implement.BootcampReader
import com.ogonggo.core.contentdailystat.implement.ContentMetricReader
import com.ogonggo.core.contentdailystat.implement.dto.ContentMemberActivityDto
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricCellDto
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricDto
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricScope
import com.ogonggo.core.contentdailystat.implement.dto.ContentMetricSheetDto
import com.ogonggo.core.contentevent.domain.ContentEventSource
import com.ogonggo.core.contentevent.domain.ContentEventTargetType
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.EntityNotFoundException
import com.ogonggo.core.error.InvalidValueException
import com.ogonggo.core.job.domain.Job
import com.ogonggo.core.job.domain.JobField
import com.ogonggo.core.job.implement.JobBookmarkReader
import com.ogonggo.core.job.implement.JobReader
import com.ogonggo.core.user.domain.LetsCareerWishJobCatalog
import com.ogonggo.core.user.domain.UserGrade
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Component
class AdvertisementContractReportReader internal constructor(
    private val advertisementContractProductRepository: AdvertisementContractProductJpaRepository,
    private val advertisementContractExposureQueryRepository: AdvertisementContractExposureQueryRepository,
    private val advertisementProductReader: AdvertisementProductReader,
    private val advertisementContractTargetReader: AdvertisementContractTargetReader,
    private val contentMetricReader: ContentMetricReader,
    private val jobReader: JobReader,
    private val bootcampReader: BootcampReader,
    private val jobBookmarkReader: JobBookmarkReader,
    private val bootcampBookmarkReader: BootcampBookmarkReader,
    private val advertisementReportInsightReader: AdvertisementReportInsightReader,
) {

    /**
     * 계약 상품 하나의 리포트다. 계약을 볼 권한은 부르는 쪽이 확인한다.
     *
     * - 계약에서 뺐거나 다른 계약의 상품이면 404, 기간이 없거나 채널 상품이면 409 `REPORT_NOT_AVAILABLE`이다.
     * - [from]·[to]는 집계 기간([AdvertisementContractProduct.reportPeriod]) 안으로 자른다. 집계 기간은 운영자가 정하지 않으면 상품 기간이다.
     *   비우면 집계 기간 전체이고 [today]가 그 안이면 [today]까지다. 자른 기간이 비면 400이다.
     * - [includeDraftInsights]가 참이면 기업 회원에게 보내지 않은 임시 저장 인사이트도 준다(운영자용). 거짓이면 보낸 것만 준다.
     * - 운영자가 비즈니스 리포트를 끈 상품은 [includeHidden]이 거짓이면 409 `REPORT_HIDDEN_BY_ADMIN`이다. 운영자는 참으로 부른다.
     *   CSV, PDF 설정은 막지 않고 응답의 [AdvertisementContractReportDto.settings]로만 알린다.
     * - 상품의 노출은 계약·상품이 같고 기간이 상품 기간과 겹치는 것이다. 같은 노출을 기간이 다른 두 계약 상품이 나눠 쓰면 날짜로 갈린다.
     * - 광고 구좌 숫자(요약, 날짜별 추이, 광고물별, 오디언스, CSV)는 리포트 기간 중 상품 기간 안의 날만 센다. 공고 전체 숫자([AdvertisementContractReportDto.targets])는 리포트 기간 전체를 센다.
     *   리포트 기간이 상품 기간과 겹치지 않으면 광고 구좌 숫자는 0이고 날짜별 추이는 비어 있다.
     */
    fun read(
        contract: AdvertisementContract,
        contractProductId: Long,
        from: LocalDate?,
        to: LocalDate?,
        today: LocalDate,
        includeDraftInsights: Boolean = false,
        includeHidden: Boolean = false,
    ): AdvertisementContractReportDto {
        val (contractProduct, product) = readReportable(contract, contractProductId, includeHidden)
        val measure = measure(contract, contractProduct, product, from, to, today)
        val byDateExposure = measure.sheet.cells.groupBy { it.date to it.exposureId }.mapValues { (_, cells) -> cells.sum() }
        val byExposure = measure.sheet.cells.groupBy { it.exposureId }.mapValues { (_, cells) -> cells.sum() }
        val hidesScroll = measure.hidesScroll
        val scope = ContentMetricScope.Exposures(measure.exposureNames.keys)
        val adRange = measure.adRange
        val activities = adRange?.let { (adFrom, adTo) -> contentMetricReader.readMemberActivities(scope, adFrom, adTo, today) }.orEmpty()
        val dailyReach = adRange?.let { (adFrom, adTo) -> contentMetricReader.readAdReachByDate(scope, adFrom, adTo, today) }.orEmpty()

        return AdvertisementContractReportDto(
            product = AdvertisementContractReportProductDto(
                contractId = checkNotNull(contract.id),
                contractProductId = contractProductId,
                productId = checkNotNull(product.id),
                category = product.category,
                position = product.position,
                name = product.name,
                startDate = measure.startDate,
                endDate = measure.endDate,
                price = product.price,
            ),
            from = measure.from,
            to = measure.to,
            collectedSince = contentMetricReader.readCollectedSince(today),
            uniqueCountsApproximate = measure.sheet.uniqueCountsApproximate,
            rawCountsApproximate = contentMetricReader.isBeyondRawRetention(measure.from, today),
            summary = summaryOf(measure.sheet.period, hidesScroll),
            daily = measure.dailies(dailyReach),
            exposures = measure.exposures.map {
                val metric = byExposure[it.id] ?: ContentMetricDto.ZERO
                AdvertisementContractReportExposureDto(
                    exposureId = checkNotNull(it.id),
                    name = measure.exposureNames.getValue(checkNotNull(it.id)),
                    impressions = metric.impressions,
                    adClicks = metric.adClicks,
                    adClickRate = ContentMetricDto.rate(metric.adClicks, metric.impressions),
                )
            },
            targets = advertisementContractTargetReader.readTargets(contract).map { targetReportOf(it, measure.from, measure.to, today) },
            byJobField = jobFieldsOf(activities),
            audience = audienceOf(measure, scope, activities, today),
            insights = advertisementReportInsightReader.readByContractProduct(contractProductId, includeDraftInsights),
            csvRows = measure.dates.flatMap { date ->
                measure.exposures.map { exposure ->
                    val exposureId = checkNotNull(exposure.id)
                    val cellSum = byDateExposure[date to exposureId] ?: ContentMetricDto.ZERO
                    val exact = measure.sheet.exposureDailyUniques[date to exposureId]
                    val daily = dailyOf(date, if (exact == null) cellSum else cellSum.withUniquesOf(exact), null, hidesScroll)
                    AdvertisementContractReportCsvRowDto(
                        date = date,
                        exposureId = exposureId,
                        exposureName = measure.exposureNames.getValue(exposureId),
                        impressions = daily.impressions,
                        adClicks = daily.adClicks,
                        views = daily.views,
                        uniqueVisitors = daily.uniqueVisitors,
                        memberViews = daily.memberViews,
                        ctaClicks = daily.ctaClicks,
                        ctaUniqueVisitors = daily.ctaUniqueVisitors,
                        avgScrollPercent = daily.avgScrollPercent,
                        avgDurationSeconds = daily.avgDurationSeconds,
                    )
                }
            },
            settings = contractProduct.reportSettings,
        )
    }

    /**
     * 대시보드의 진행 중 광고다. 오늘이 상품 기간 안이고 기업 회원에게 리포트를 열 수 있는(운영자가 숨기지 않은) 상품을 모두, 끝나는 날이 가까운 순으로 준다.
     * 숫자는 집계 기간 시작일과 상품 시작일 중 늦은 날부터 오늘까지의 상품 몫이다. 남은 일수는 상품 종료일로 센다.
     */
    fun readActive(contracts: List<AdvertisementContract>, today: LocalDate): List<AdvertisementContractActiveReportDto> =
        reportableProductsOf(contracts, includeHidden = false)
            .filter { (_, contractProduct, _) -> !contractProduct.startDate!!.isAfter(today) && !contractProduct.endDate!!.isBefore(today) }
            .map { (contract, contractProduct, product) ->
                val measure = measure(contract, contractProduct, product, null, null, today)
                val metric = measure.sheet.period
                val summary = summaryOf(metric, measure.hidesScroll)
                val firstExposure = measure.exposures.firstOrNull()
                AdvertisementContractActiveReportDto(
                    contractId = checkNotNull(contract.id),
                    contractProductId = checkNotNull(contractProduct.id),
                    category = product.category,
                    position = product.position,
                    name = product.name,
                    startDate = measure.startDate,
                    endDate = measure.endDate,
                    daysLeft = ChronoUnit.DAYS.between(today, measure.endDate),
                    impressions = metric.impressions,
                    adClicks = metric.adClicks,
                    adClickRate = summary.adClickRate,
                    views = metric.views,
                    ctaClicks = metric.ctaClicks,
                    scroll50Rate = summary.scrollFunnel?.single { it.threshold == 50 }?.rate,
                    target = if (product.category == AdvertisementProductCategory.JOB_POSTING) firstExposure?.let(::postingOf) else null,
                    daily = measure.dailies().map { AdvertisementContractActiveDailyDto(it.date, it.impressions, it.adClicks, it.views) },
                )
            }
            .sortedWith(compareBy({ it.endDate }, { it.contractProductId }))

    /**
     * 계약 전체 합계다. 리포트를 열 수 있는 상품만 각 집계 기간 전체(오늘이 그 안이면 오늘까지) 중 상품 기간 안의 날로 센 상품 몫을 더한다.
     * 집계 기간이 아직 시작하지 않은 상품은 0이다. 운영자가 숨긴 상품은 [includeHidden]이 거짓이면 뺀다(기업 회원용). 운영자는 참으로 부른다.
     */
    fun readTotal(contract: AdvertisementContract, today: LocalDate, includeHidden: Boolean = false): AdvertisementContractReportTotalDto {
        val products = reportableProductsOf(listOf(contract), includeHidden).map { (_, contractProduct, product) ->
            val metric = if (checkNotNull(contractProduct.reportPeriod).startDate.isAfter(today)) {
                ContentMetricDto.ZERO
            } else {
                measure(contract, contractProduct, product, null, null, today).sheet.period
            }
            AdvertisementContractReportProductSumDto(
                contractProductId = checkNotNull(contractProduct.id),
                category = product.category,
                position = product.position,
                name = product.name,
                startDate = contractProduct.startDate!!,
                endDate = contractProduct.endDate!!,
                impressions = metric.impressions,
                uniqueImpressions = metric.uniqueImpressions,
                adClicks = metric.adClicks,
                views = metric.views,
                ctaClicks = metric.ctaClicks,
            )
        }
        val impressions = products.sumOf { it.impressions }
        val adClicks = products.sumOf { it.adClicks }
        return AdvertisementContractReportTotalDto(
            total = AdvertisementContractReportTotalSumDto(
                impressions = impressions,
                uniqueImpressions = products.sumOf { it.uniqueImpressions },
                adClicks = adClicks,
                adClickRate = ContentMetricDto.rate(adClicks, impressions),
                views = products.sumOf { it.views },
                ctaClicks = products.sumOf { it.ctaClicks },
            ),
            products = products,
        )
    }

    private fun readReportable(
        contract: AdvertisementContract,
        contractProductId: Long,
        includeHidden: Boolean,
    ): Pair<AdvertisementContractProduct, AdvertisementProduct> {
        val contractProduct = advertisementContractProductRepository.findByIdAndContractIdAndDeletedAtIsNull(
            contractProductId,
            checkNotNull(contract.id),
        ) ?: throw EntityNotFoundException(AdvertisementContractErrorCode.ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND)
        val product = checkNotNull(advertisementProductReader.readAllByIds(listOf(contractProduct.productId))[contractProduct.productId]) {
            "계약에 붙인 광고 상품이 없습니다."
        }
        if (AdvertisementContractReportUnavailableReason.of(product.category, contractProduct.startDate, contractProduct.endDate) != null) {
            throw ConflictException(AdvertisementContractErrorCode.REPORT_NOT_AVAILABLE)
        }
        if (!includeHidden && !contractProduct.businessReportVisible) {
            throw ConflictException(AdvertisementContractErrorCode.REPORT_HIDDEN_BY_ADMIN)
        }
        return contractProduct to product
    }

    /** 계약들에 붙은 상품 중 리포트를 열 수 있는 것을 계약·붙인 순서로 준다. 운영자가 숨긴 상품은 [includeHidden]이 참일 때만 준다. */
    private fun reportableProductsOf(contracts: List<AdvertisementContract>, includeHidden: Boolean): List<Triple<AdvertisementContract, AdvertisementContractProduct, AdvertisementProduct>> {
        val contractProducts = contracts.flatMap { contract ->
            advertisementContractProductRepository.findAllByContractIdAndDeletedAtIsNullOrderByIdAsc(checkNotNull(contract.id)).map { contract to it }
        }
        val products = advertisementProductReader.readAllByIds(contractProducts.map { it.second.productId })
        return contractProducts.mapNotNull { (contract, contractProduct) ->
            val product = products[contractProduct.productId] ?: return@mapNotNull null
            if (AdvertisementContractReportUnavailableReason.of(product.category, contractProduct.startDate, contractProduct.endDate) != null ||
                (!includeHidden && !contractProduct.businessReportVisible)
            ) {
                null
            } else {
                Triple(contract, contractProduct, product)
            }
        }
    }

    private fun measure(
        contract: AdvertisementContract,
        contractProduct: AdvertisementContractProduct,
        product: AdvertisementProduct,
        from: LocalDate?,
        to: LocalDate?,
        today: LocalDate,
    ): ProductMeasure {
        val startDate = checkNotNull(contractProduct.startDate)
        val endDate = checkNotNull(contractProduct.endDate)
        val reportPeriod = checkNotNull(contractProduct.reportPeriod)
        val (clippedFrom, clippedTo) = clip(reportPeriod.startDate, reportPeriod.endDate, from, to, today)
        val exposures = advertisementContractExposureQueryRepository.findOverlapping(
            checkNotNull(contract.id),
            checkNotNull(product.id),
            startDate,
            endDate,
        )
        val exposureNames = exposures.associate { checkNotNull(it.id) to nameOf(it) }
        // 광고 구좌는 광고가 걸린 날만 센다. 집계 기간을 상품 기간 밖으로 넓혀도 광고 구좌 추이가 빈 날로 늘어나지 않게 한다(LC-3719).
        val adFrom = maxOf(clippedFrom, startDate)
        val adTo = minOf(clippedTo, endDate)
        val adRange = if (adFrom.isAfter(adTo)) null else adFrom to adTo
        val sheet = adRange?.let { (rangeFrom, rangeTo) ->
            contentMetricReader.read(ContentMetricScope.Exposures(exposureNames.keys), rangeFrom, rangeTo, today)
        } ?: ContentMetricSheetDto(emptyList(), ContentMetricDto.ZERO, uniqueCountsApproximate = false)
        return ProductMeasure(
            startDate = startDate,
            endDate = endDate,
            from = clippedFrom,
            to = clippedTo,
            adRange = adRange,
            exposures = exposures,
            exposureNames = exposureNames,
            sheet = sheet,
            hidesScroll = product.category == AdvertisementProductCategory.BANNER,
        )
    }

    private fun clip(startDate: LocalDate, endDate: LocalDate, from: LocalDate?, to: LocalDate?, today: LocalDate): Pair<LocalDate, LocalDate> {
        if (from != null && to != null && from.isAfter(to)) {
            throw InvalidValueException(AdvertisementContractErrorCode.REPORT_PERIOD_INVALID)
        }
        val last = minOf(endDate, today)
        val clippedFrom = maxOf(from ?: startDate, startDate)
        val clippedTo = minOf(to ?: last, last)
        if (clippedFrom.isAfter(clippedTo)) {
            throw InvalidValueException(AdvertisementContractErrorCode.REPORT_PERIOD_INVALID)
        }
        return clippedFrom to clippedTo
    }

    private fun targetReportOf(target: AdvertisementContractTargetDto, from: LocalDate, to: LocalDate, today: LocalDate): AdvertisementContractReportTargetDto {
        val scope = ContentMetricScope.Target(ContentEventTargetType.valueOf(target.targetType.name), target.targetId)
        val sheet = contentMetricReader.read(scope, from, to, today, detailed = false)
        val bySource = sheet.cells.groupBy { it.source }.mapValues { (_, cells) -> cells.sum() }
        val total = sheet.period
        val exposure = contentMetricReader.readTargetExposure(scope, total, from, to, today)
        val (publicationStartAt, publicationEndAt) = publicationPeriodOf(target)
        return AdvertisementContractReportTargetDto(
            targetType = target.targetType,
            targetId = target.targetId,
            title = target.title,
            publicationStartAt = publicationStartAt,
            publicationEndAt = publicationEndAt,
            total = AdvertisementContractReportTargetTotalDto(
                impressions = exposure.impressions,
                reach = exposure.reach,
                avgFrequency = exposure.impressions?.let { impressions -> exposure.reach?.let { ContentMetricDto.ratio(impressions, it) } },
                saves = savesOf(target, from, to),
                shares = contentMetricReader.readShares(scope, from, to, today),
                views = total.views,
                uniqueVisitors = total.uniqueVisitors,
                memberViews = total.memberViews,
                ctaClicks = total.ctaClicks,
                ctaUniqueVisitors = total.ctaUniqueVisitors,
                avgScrollPercent = total.avgScrollPercent,
                avgDurationSeconds = total.avgDurationSeconds,
            ),
            bySource = ContentEventSource.entries.map {
                val metric = bySource[it] ?: ContentMetricDto.ZERO
                AdvertisementContractReportSourceDto(source = it, views = metric.views, ctaClicks = metric.ctaClicks)
            },
        )
    }

    /** 대상 공고가 게시된 기간이다. 공고 행이 아예 없으면 둘 다 null이다. 지운 공고도 읽는다. */
    private fun publicationPeriodOf(target: AdvertisementContractTargetDto): Pair<LocalDate?, LocalDate?> =
        try {
            when (target.targetType) {
                AdvertisementContractPromotionTarget.JOB -> publicationPeriodOf(jobReader.readIncludingDeleted(target.targetId))
                AdvertisementContractPromotionTarget.BOOTCAMP -> bootcampReader.readIncludingDeleted(target.targetId).let {
                    it.publicationStartAt?.toLocalDate() to it.publicationEndAt?.toLocalDate()
                }
            }
        } catch (exception: EntityNotFoundException) {
            null to null
        }

    private fun audienceOf(measure: ProductMeasure, scope: ContentMetricScope, activities: List<ContentMemberActivityDto>, today: LocalDate): AdvertisementContractReportAudienceDto {
        val reach = measure.adRange?.let { (adFrom, adTo) -> contentMetricReader.readAdReach(scope, adFrom, adTo, today) }
        val targetFields = targetJobFieldsOf(measure.exposures)
        return AdvertisementContractReportAudienceDto(
            reach = reach?.impressionVisitors,
            avgFrequency = reach?.let { ContentMetricDto.ratio(measure.sheet.period.impressions, it.impressionVisitors) },
            adClickVisitors = reach?.adClickVisitors,
            targetJobFields = targetFields.sorted(),
            targetMatch = targetMatchOf(activities, targetFields),
            byGrade = gradesOf(activities),
        )
    }

    /** 광고가 띄우는 공고의 직군과 노출을 띄우는 직군 탭이다. 부트캠프와 지운 공고는 직군이 없으면 빠진다. */
    private fun targetJobFieldsOf(exposures: List<AdvertisementExposure>): Set<JobField> =
        exposures.flatMapTo(mutableSetOf()) { exposure ->
            val posting = if (exposure.targetType == AdvertisementExposureTargetType.JOB) {
                exposure.targetId?.let { runCatching { jobReader.readIncludingDeleted(it).jobField }.getOrNull() }
            } else {
                null
            }
            listOfNotNull(exposure.jobField, posting)
        }

    /** 기간 안에 저장했고 지금도 저장 중인 사람 수다. 저장을 풀면 빠진다. */
    private fun savesOf(target: AdvertisementContractTargetDto, from: LocalDate, to: LocalDate): Long =
        when (target.targetType) {
            AdvertisementContractPromotionTarget.JOB -> jobBookmarkReader.countSaved(target.targetId, from, to)
            AdvertisementContractPromotionTarget.BOOTCAMP -> bootcampBookmarkReader.countSaved(target.targetId, from, to)
        }

    /** 배너는 소재 이름, 광고 공고는 `<대상 제목> · <회사명>`이다. */
    private fun nameOf(exposure: AdvertisementExposure): String =
        exposure.name ?: postingOf(exposure)?.let { "${it.title} · ${it.companyName}" } ?: "노출 ${exposure.id}"

    /** 광고 공고 노출이 띄우는 공고다. 대상이 없거나 행이 아예 없으면 null이다. 지운 공고도 보인다. */
    private fun postingOf(exposure: AdvertisementExposure): AdvertisementContractReportPostingDto? {
        val targetType = exposure.targetType ?: return null
        val targetId = exposure.targetId ?: return null
        return try {
            when (targetType) {
                AdvertisementExposureTargetType.JOB -> jobReader.readIncludingDeleted(targetId).let {
                    AdvertisementContractReportPostingDto(targetType, targetId, it.title, it.companyName, it.coverImageUrl, it.logoUrl)
                }
                AdvertisementExposureTargetType.BOOTCAMP -> bootcampReader.readIncludingDeleted(targetId).let {
                    AdvertisementContractReportPostingDto(targetType, targetId, it.title, it.companyName, it.representativeImageUrl, it.logoUrl)
                }
            }
        } catch (exception: EntityNotFoundException) {
            null
        }
    }

    private class ProductMeasure(
        val startDate: LocalDate,
        val endDate: LocalDate,
        val from: LocalDate,
        val to: LocalDate,
        /** 리포트 기간 중 상품 기간 안인 날(광고 구좌를 세는 날)이다. 겹치지 않으면 null이다. */
        val adRange: Pair<LocalDate, LocalDate>?,
        val exposures: List<AdvertisementExposure>,
        val exposureNames: Map<Long, String>,
        val sheet: ContentMetricSheetDto,
        val hidesScroll: Boolean,
    ) {
        val dates: List<LocalDate> = adRange?.let { (adFrom, adTo) -> adFrom.datesUntil(adTo.plusDays(1)).toList() }.orEmpty()

        /** [dailyReach]에 없는 날의 도달은 null이다. 도달을 쓰지 않는 곳은 빈 맵을 넘긴다. */
        fun dailies(dailyReach: Map<LocalDate, Long> = emptyMap()): List<AdvertisementContractReportDailyDto> {
            val byDate = sheet.cells.groupBy { it.date }.mapValues { (_, cells) -> cells.sum() }
            return dates.map { date ->
                val cellSum = byDate[date] ?: ContentMetricDto.ZERO
                val exact = sheet.dailyUniques[date]
                dailyOf(date, if (exact == null) cellSum else cellSum.withUniquesOf(exact), dailyReach[date], hidesScroll)
            }
        }
    }

    companion object {
        private const val NO_JOB_FIELD_LABEL = "직무 미설정"
        private const val NO_GRADE_LABEL = "학년 미설정"

        /**
         * 채용공고가 오공고에 게시된 기간이다. 시작은 사용자에게 보인 날, 끝은 직접 마감한 날과 모집 종료일 중 이른 날이고 없으면 null이다.
         * 모집 기간(`recruitmentStartAt`)은 공고가 보이기 전의 값일 수 있어 쓰지 않는다.
         */
        internal fun publicationPeriodOf(job: Job): Pair<LocalDate, LocalDate?> {
            val start = job.publicRegisteredAt().toLocalDate()
            val end = listOfNotNull(job.closedAt, job.recruitmentEndAt).minOrNull()?.toLocalDate()
            return start to end?.let { maxOf(it, start) }
        }

        internal fun summaryOf(metric: ContentMetricDto, hidesScroll: Boolean) = AdvertisementContractReportSummaryDto(
            impressions = metric.impressions,
            uniqueImpressions = metric.uniqueImpressions,
            adClicks = metric.adClicks,
            adClickRate = ContentMetricDto.rate(metric.adClicks, metric.impressions),
            views = metric.views,
            uniqueVisitors = metric.uniqueVisitors,
            memberViews = metric.memberViews,
            memberUniqueVisitors = metric.memberUniqueVisitors,
            ctaClicks = metric.ctaClicks,
            ctaUniqueVisitors = metric.ctaUniqueVisitors,
            ctaUniqueMembers = metric.ctaUniqueMembers,
            ctaClickRate = ContentMetricDto.rate(metric.ctaUniqueVisitors, metric.uniqueVisitors),
            avgScrollPercent = if (hidesScroll) null else metric.avgScrollPercent,
            scrollFunnel = if (hidesScroll) {
                null
            } else {
                ContentMetricDto.SCROLL_THRESHOLDS.map {
                    val visitors = metric.scrollReachAt(it)
                    AdvertisementContractReportScrollStepDto(it, visitors, ContentMetricDto.rate(visitors, metric.uniqueVisitors))
                }
            },
            avgDurationSeconds = if (hidesScroll) null else metric.avgDurationSeconds,
        )

        /**
         * 회원을 희망 직군으로 나눈다. 렛츠커리어 희망 직무를 오공고 직무로 옮긴 뒤 그 직무의 직군으로 묶는다.
         * 여러 직군에 걸친 회원은 각 직군에 한 번씩 센다. 옮길 직무가 없으면 null 칸이다. 순 회원 수가 큰 순이다.
         */
        internal fun jobFieldsOf(activities: List<ContentMemberActivityDto>): List<AdvertisementContractReportJobFieldDto> =
            activities
                .flatMap { activity ->
                    val fields: Set<JobField?> = LetsCareerWishJobCatalog.jobRolesOf(activity.wishJob).map { it.jobField }.toSet()
                    fields.ifEmpty { setOf(null) }.map { it to activity }
                }
                .groupBy({ it.first }, { it.second })
                .map { (jobField, members) ->
                    AdvertisementContractReportJobFieldDto(
                        jobField = jobField,
                        label = jobField?.desc ?: NO_JOB_FIELD_LABEL,
                        memberUniqueVisitors = members.count { it.viewed }.toLong(),
                        memberViews = members.sumOf { it.views },
                        ctaUniqueMembers = members.count { it.ctaClicked }.toLong(),
                        adClickMembers = members.count { it.adClicked }.toLong(),
                    )
                }
                .sortedWith(compareByDescending<AdvertisementContractReportJobFieldDto> { it.memberUniqueVisitors }.thenBy { it.jobField == null }.thenBy { it.jobField })

        /**
         * 공고를 연 회원 중 희망 직무의 직군이 [targetFields]와 하나라도 겹치는 회원이다. 타깃 직군이 없으면 비율은 null이다.
         * 희망 직무는 [jobFieldsOf]와 같이 오공고 직무로 옮겨 직군으로 본다.
         */
        internal fun targetMatchOf(activities: List<ContentMemberActivityDto>, targetFields: Set<JobField>): AdvertisementContractReportTargetMatchDto {
            val viewers = activities.filter { it.viewed }
            val matched = viewers.count { activity ->
                LetsCareerWishJobCatalog.jobRolesOf(activity.wishJob).any { it.jobField in targetFields }
            }.toLong()
            return AdvertisementContractReportTargetMatchDto(
                matchedMembers = matched,
                members = viewers.size.toLong(),
                rate = if (targetFields.isEmpty()) null else ContentMetricDto.rate(matched, viewers.size.toLong()),
            )
        }

        /** 공고를 연 회원을 학년으로 나눈다. 학년 순이고 학년을 입력하지 않은 회원이 맨 뒤다. 회원이 없는 학년은 뺀다. */
        internal fun gradesOf(activities: List<ContentMemberActivityDto>): List<AdvertisementContractReportGradeDto> =
            activities.filter { it.viewed }
                .groupingBy { it.grade }
                .eachCount()
                .map { (grade, count) -> AdvertisementContractReportGradeDto(grade, grade?.desc ?: NO_GRADE_LABEL, count.toLong()) }
                .sortedWith(compareBy<AdvertisementContractReportGradeDto> { it.grade == null }.thenBy { it.grade })

        private fun dailyOf(date: LocalDate, metric: ContentMetricDto, reach: Long?, hidesScroll: Boolean) = AdvertisementContractReportDailyDto(
            date = date,
            impressions = metric.impressions,
            uniqueImpressions = metric.uniqueImpressions,
            reach = reach,
            adClicks = metric.adClicks,
            views = metric.views,
            uniqueVisitors = metric.uniqueVisitors,
            memberViews = metric.memberViews,
            ctaClicks = metric.ctaClicks,
            ctaUniqueVisitors = metric.ctaUniqueVisitors,
            avgScrollPercent = if (hidesScroll) null else metric.avgScrollPercent,
            avgDurationSeconds = if (hidesScroll) null else metric.avgDurationSeconds,
        )

        private fun List<ContentMetricCellDto>.sum(): ContentMetricDto = fold(ContentMetricDto.ZERO) { total, cell -> total + cell.metric }
    }
}
