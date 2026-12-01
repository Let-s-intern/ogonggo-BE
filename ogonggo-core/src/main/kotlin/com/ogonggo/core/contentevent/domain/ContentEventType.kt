package com.ogonggo.core.contentevent.domain

import com.ogonggo.core.enumeration.EnumField

/**
 * 브라우저가 보내는 콘텐츠 이벤트의 종류다.
 *
 * - 상세 화면 이벤트(조회·CTA 클릭·스크롤·공유)는 채용공고·부트캠프·취준고민·모집글 하나를 가리켜야 한다.
 * - 광고 소재 이벤트(노출·클릭)는 광고 노출을 가리켜야 한다. 배너는 대상 공고가 없을 수 있다.
 * - 공고 카드 노출([CARD_IMPRESSION])은 광고가 아닌 자리에서 공고·부트캠프 카드가 보인 것이다. 대상이 있어야 하고 광고 노출은 없어야 한다.
 */
enum class ContentEventType(
    override val code: Int,
    override val desc: String,
    val requiresTarget: Boolean,
    val requiresExposure: Boolean,
) : EnumField {
    VIEW(1, "상세 조회", requiresTarget = true, requiresExposure = false),
    CTA_CLICK(2, "CTA 클릭", requiresTarget = true, requiresExposure = false),
    SCROLL(3, "스크롤", requiresTarget = true, requiresExposure = false),
    IMPRESSION(4, "광고 노출", requiresTarget = false, requiresExposure = true),
    AD_CLICK(5, "광고 클릭", requiresTarget = false, requiresExposure = true),
    SHARE(6, "공유", requiresTarget = true, requiresExposure = false),
    CARD_IMPRESSION(7, "공고 카드 노출", requiresTarget = true, requiresExposure = false),
    ;

    /**
     * 종류가 대상 종류·광고 노출에 거는 제약을 지키는지다. 필수 여부는 [requiresTarget], [requiresExposure]가 따로 본다.
     * 공고 카드 노출은 채용공고나 부트캠프만 가리키고 광고 노출이 붙지 않는다.
     */
    fun accepts(targetType: ContentEventTargetType?, exposureId: Long?): Boolean =
        this != CARD_IMPRESSION ||
            (exposureId == null && (targetType == ContentEventTargetType.JOB || targetType == ContentEventTargetType.BOOTCAMP))
}
