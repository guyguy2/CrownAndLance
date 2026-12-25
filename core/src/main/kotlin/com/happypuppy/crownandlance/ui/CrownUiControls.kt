package com.happypuppy.crownandlance.ui

/**
 * Pure-Kotlin UI control registry and layout geometry helpers (zero libGDX / Android imports)
 * so touch-target minimums (>= 48 world units), accessibility content descriptions, and
 * non-overlapping icon button layouts can be verified deterministically on the JVM.
 */
enum class ButtonPresentation {
    ICON_ONLY,
    ICON_AND_LABEL,
}

data class ControlBounds(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun overlaps(other: ControlBounds): Boolean =
        x < other.right && right > other.x && y < other.top && top > other.y
}

data class UiControlSpec(
    val id: String,
    val contentDescription: String,
    val presentation: ButtonPresentation,
    val minWidth: Float,
    val minHeight: Float,
)

object CrownUiControls {
    const val MIN_TOUCH_TARGET = 48f
    const val MIN_GAP = 8f
    const val MODAL_CLOSE_SIZE = 50f
    const val MODAL_CLOSE_INSET = 12f
    const val TOP_HUD_ICON_SIZE = 50f

    val ALL: List<UiControlSpec> = listOf(
        // Tier 1: Icon-only universal utility, navigation, modal dismiss, and directional controls
        UiControlSpec("hud_help", "How to play", ButtonPresentation.ICON_ONLY, 50f, 50f),
        UiControlSpec("hud_pause", "Pause game", ButtonPresentation.ICON_ONLY, 50f, 50f),
        UiControlSpec("title_hall_of_fame", "Hall of Fame", ButtonPresentation.ICON_ONLY, 118f, 54f),
        UiControlSpec("title_settings", "Settings", ButtonPresentation.ICON_ONLY, 118f, 54f),
        UiControlSpec("title_about", "About Crown & Lance", ButtonPresentation.ICON_ONLY, 118f, 54f),
        UiControlSpec("setup_back", "Back to title", ButtonPresentation.ICON_ONLY, 64f, 54f),
        UiControlSpec("pause_settings", "Settings", ButtonPresentation.ICON_ONLY, 126f, 58f),
        UiControlSpec("pause_about", "About Crown & Lance", ButtonPresentation.ICON_ONLY, 126f, 58f),
        UiControlSpec("pause_main_menu", "Save and return to main menu", ButtonPresentation.ICON_ONLY, 126f, 58f),
        UiControlSpec("modal_close", "Close dialog", ButtonPresentation.ICON_ONLY, MODAL_CLOSE_SIZE, MODAL_CLOSE_SIZE),
        UiControlSpec("raid_retreat", "Retreat left", ButtonPresentation.ICON_ONLY, 104f, 60f),
        UiControlSpec("raid_guard", "Hold shield guard", ButtonPresentation.ICON_ONLY, 104f, 60f),
        UiControlSpec("raid_advance", "Advance right", ButtonPresentation.ICON_ONLY, 104f, 60f),

        // Tier 2: Medieval domain actions with icon + concise label/cost
        UiControlSpec("rail_muster", "Muster and fortify", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("rail_tourney", "Grand Joust tournament", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("rail_raid", "Night castle raid", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("rail_envoy", "Royal envoy and diplomacy", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("rail_briar", "Kestrel of Briarwood favor", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("rail_end_turn", "End turn", ButtonPresentation.ICON_AND_LABEL, 140f, 52f),
        UiControlSpec("joust_spur", "Spur horse for momentum", ButtonPresentation.ICON_AND_LABEL, 102f, 96f),
        UiControlSpec("joust_strike", "Strike with lance", ButtonPresentation.ICON_AND_LABEL, 164f, 70f),
        UiControlSpec("siege_ammo_boulder", "Select boulder ammunition", ButtonPresentation.ICON_AND_LABEL, 134f, 54f),
        UiControlSpec("siege_ammo_firepot", "Select fire pot ammunition", ButtonPresentation.ICON_AND_LABEL, 156f, 54f),
        UiControlSpec("siege_ammo_morale", "Select morale volley ammunition", ButtonPresentation.ICON_AND_LABEL, 148f, 54f),
        UiControlSpec("diplomacy_rival_tab", "Select rival house for diplomacy", ButtonPresentation.ICON_AND_LABEL, 136f, 54f),
        UiControlSpec("raid_tap_high", "Parry high strike", ButtonPresentation.ICON_AND_LABEL, 78f, 50f),
        UiControlSpec("raid_tap_mid", "Parry mid strike", ButtonPresentation.ICON_AND_LABEL, 78f, 50f),
        UiControlSpec("raid_tap_low", "Parry low strike", ButtonPresentation.ICON_AND_LABEL, 78f, 50f),
        UiControlSpec("settings_music", "Toggle music", ButtonPresentation.ICON_AND_LABEL, 382f, 50f),
        UiControlSpec("settings_sfx", "Toggle sound effects", ButtonPresentation.ICON_AND_LABEL, 382f, 50f),
        UiControlSpec("settings_haptics", "Toggle haptics", ButtonPresentation.ICON_AND_LABEL, 382f, 50f),
        UiControlSpec("settings_reduced_motion", "Toggle reduced motion", ButtonPresentation.ICON_AND_LABEL, 382f, 50f),
        UiControlSpec("coronation_main_menu", "Return to main menu", ButtonPresentation.ICON_AND_LABEL, 280f, 58f),
    )

    private val byIdMap: Map<String, UiControlSpec> = ALL.associateBy { it.id }

    fun byId(id: String): UiControlSpec? = byIdMap[id]

    /**
     * Computes the top-right close ('X') button bounds inside a modal card.
     */
    fun modalCloseBounds(cardX: Float, cardY: Float, cardW: Float, cardH: Float): ControlBounds =
        ControlBounds(
            x = cardX + cardW - MODAL_CLOSE_INSET - MODAL_CLOSE_SIZE,
            y = cardY + cardH - MODAL_CLOSE_INSET - MODAL_CLOSE_SIZE,
            w = MODAL_CLOSE_SIZE,
            h = MODAL_CLOSE_SIZE,
        )

    /**
     * Computes evenly distributed horizontal row bounds inside [leftX..leftX+totalWidth].
     */
    fun horizontalRowBounds(
        leftX: Float,
        y: Float,
        totalWidth: Float,
        height: Float,
        count: Int,
        gap: Float,
    ): List<ControlBounds> {
        if (count <= 0) return emptyList()
        val itemW = (totalWidth - gap * (count - 1)) / count
        return List(count) { idx ->
            ControlBounds(leftX + idx * (itemW + gap), y, itemW, height)
        }
    }
}
