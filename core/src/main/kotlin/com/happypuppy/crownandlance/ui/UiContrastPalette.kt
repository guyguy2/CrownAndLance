package com.happypuppy.crownandlance.ui

import com.happypuppy.crownandlance.sim.CrownSaveCodec

/**
 * Pure-Kotlin WCAG contrast palette constants and ink selection helper matching [GameUiPalette].
 * Must remain free of libGDX imports so `:core:test` runs purely on the JVM.
 */
object UiContrastPalette {
    const val BG_CANVAS = "0B1020"
    const val SURFACE_HUD = "11182C"
    const val SURFACE_CARD = "11182C"
    const val SURFACE_ELEVATED = "18223D"
    const val BORDER_SUBTLE = "2B3A5C"

    const val TEXT_PRIMARY = "F8FAFC"
    const val TEXT_SECONDARY = "CBD5E1"

    const val ACCENT_PRIMARY = "22D3EE"
    const val ACCENT_WARN = "F59E0B"
    const val ACCENT_DANGER = "FB7185"
    const val ACCENT_SUCCESS = "34D399"
    const val ROYAL_GOLD = "F59E0B"

    /**
     * Picks the higher-contrast foreground ink (`0B1020` dark ink vs `F8FAFC` light ink)
     * for a button or badge filled with [fillHex].
     */
    fun buttonInkHexForFill(fillHex: String): String {
        val darkContrast = CrownSaveCodec.contrastRatio(BG_CANVAS, fillHex)
        val lightContrast = CrownSaveCodec.contrastRatio(TEXT_PRIMARY, fillHex)
        return if (darkContrast >= lightContrast) BG_CANVAS else TEXT_PRIMARY
    }
}
