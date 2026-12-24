package com.happypuppy.crownandlance.ui

/**
 * Pure-Kotlin typography scale and auto-fit helpers (zero libGDX / Android imports)
 * calibrated for the 960x540 landscape virtual canvas (~412 dp tall on phones,
 * so 1 world unit ~= 0.76 dp).
 */
object UiTypography {
    /** World-unit cap height when scale = 1.0 * fontScaleFactor (~18.5 sp em-size on phone). */
    const val BASE_CAP_HEIGHT_WORLD = 18.0f

    const val HERO = 1.60f      // ~28.8 wu cap (~30 sp) - Title & Splash hero
    const val TITLE = 1.24f     // ~22.3 wu cap (~23 sp) - Screen & modal headings
    const val CTA = 1.00f       // ~18.0 wu cap (~18.5 sp) - Primary action buttons
    const val BUTTON = 0.88f    // ~15.8 wu cap (~16.5 sp) - Standard buttons, HUD headers, toggles
    const val BODY = 0.78f      // ~14.0 wu cap (~14.5 sp) - Body copy, HUD stats, inspector, hints
    const val COMPACT = 0.70f   // ~12.6 wu cap (~13.0 sp) - Map shire names (Quick Crown), meter labels
    const val MAP_DENSE = 0.62f // ~11.2 wu cap (~11.7 sp) - Grand Realm 18-shire map labels

    /** Never shrink auto-fitted text below this fraction of its requested tier. */
    const val MIN_FIT_RATIO = 0.72f

    fun computeFontScaleFactor(nativeCapHeight: Float): Float =
        if (nativeCapHeight > 1f) BASE_CAP_HEIGHT_WORLD / nativeCapHeight else 1f

    fun capHeightWorld(tier: Float): Float = BASE_CAP_HEIGHT_WORLD * tier

    fun fitScale(desiredScale: Float, measuredWidth: Float, maxWidth: Float): Float {
        if (maxWidth <= 0f || measuredWidth <= maxWidth) return desiredScale
        val ratio = (maxWidth / measuredWidth).coerceIn(MIN_FIT_RATIO, 1f)
        return desiredScale * ratio
    }
}
