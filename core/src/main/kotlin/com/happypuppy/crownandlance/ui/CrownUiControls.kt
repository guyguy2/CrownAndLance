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
    /**
     * 64 world units on a 540u-tall ExtendViewport renders at 48.7dp on a 411dp-tall
     * landscape phone (Pixel_10), meeting the Material >= 48dp touch-target floor.
     */
    const val MIN_TOUCH_TARGET = 64f
    const val MIN_GAP = 8f
    const val MODAL_CLOSE_SIZE = 64f
    const val MODAL_CLOSE_INSET = 10f
    const val TOP_HUD_ICON_SIZE = 64f

    val ALL: List<UiControlSpec> = listOf(
        // Tier 1: Icon-only universal utility, navigation, modal dismiss, and directional controls
        UiControlSpec("hud_help", "How to play", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("hud_pause", "Pause game", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("title_hall_of_fame", "Hall of Fame", ButtonPresentation.ICON_ONLY, 118f, 64f),
        UiControlSpec("title_settings", "Settings", ButtonPresentation.ICON_ONLY, 118f, 64f),
        UiControlSpec("title_about", "About Crown & Lance", ButtonPresentation.ICON_ONLY, 118f, 64f),
        UiControlSpec("setup_back", "Back to title", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("pause_settings", "Settings", ButtonPresentation.ICON_ONLY, 126f, 64f),
        UiControlSpec("pause_about", "About Crown & Lance", ButtonPresentation.ICON_ONLY, 126f, 64f),
        UiControlSpec("pause_main_menu", "Save and return to main menu", ButtonPresentation.ICON_ONLY, 126f, 64f),
        UiControlSpec("modal_close", "Close dialog", ButtonPresentation.ICON_ONLY, MODAL_CLOSE_SIZE, MODAL_CLOSE_SIZE),
        UiControlSpec("raid_retreat", "Retreat left", ButtonPresentation.ICON_ONLY, 96f, 64f),
        UiControlSpec("raid_guard", "Hold shield guard", ButtonPresentation.ICON_ONLY, 96f, 64f),
        UiControlSpec("raid_advance", "Advance right", ButtonPresentation.ICON_ONLY, 96f, 64f),
        UiControlSpec("siege_angle_minus", "Decrease catapult angle", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("siege_angle_plus", "Increase catapult angle", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("siege_power_minus", "Decrease catapult power", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("siege_power_plus", "Increase catapult power", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("ballista_aim_down", "Lower ballista aim", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("ballista_aim_up", "Raise ballista aim", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("ballista_heavy_bolt", "Select heavy ballista bolt", ButtonPresentation.ICON_ONLY, 80f, 64f),
        UiControlSpec("ballista_pierce", "Select piercing iron bolt", ButtonPresentation.ICON_ONLY, 84f, 64f),
        UiControlSpec("ballista_fire", "Fire ballista bolt", ButtonPresentation.ICON_ONLY, 116f, 64f),
        UiControlSpec("battle_retreat", "Retreat from field battle", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("battle_order_charge", "Issue cavalry charge order", ButtonPresentation.ICON_ONLY, 90f, 64f),
        UiControlSpec("battle_order_shield", "Issue shield wall order", ButtonPresentation.ICON_ONLY, 90f, 64f),
        UiControlSpec("battle_order_volley", "Issue archer volley order", ButtonPresentation.ICON_ONLY, 90f, 64f),
        UiControlSpec("battle_order_flank", "Issue flanking attack order", ButtonPresentation.ICON_ONLY, 90f, 64f),
        UiControlSpec("battle_rally", "Sound battle rally horn", ButtonPresentation.ICON_ONLY, 116f, 64f),
        UiControlSpec("archery_draw_fire", "Hold to draw bow and release to loose arrow", ButtonPresentation.ICON_ONLY, 116f, 72f),
        UiControlSpec("joust_spur", "Spur horse for momentum", ButtonPresentation.ICON_ONLY, 96f, 96f),
        UiControlSpec("joust_strike", "Strike with lance", ButtonPresentation.ICON_ONLY, 112f, 72f),
        UiControlSpec("siege_ammo_boulder", "Select boulder ammunition", ButtonPresentation.ICON_ONLY, 84f, 64f),
        UiControlSpec("siege_loose", "Fire catapult", ButtonPresentation.ICON_ONLY, 108f, 64f),
        UiControlSpec("raid_escape_gate", "Escape through castle gate", ButtonPresentation.ICON_ONLY, 112f, 64f),
        UiControlSpec("raid_tap_high", "Parry high strike", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("raid_tap_mid", "Parry mid strike", ButtonPresentation.ICON_ONLY, 64f, 64f),
        UiControlSpec("raid_tap_low", "Parry low strike", ButtonPresentation.ICON_ONLY, 64f, 64f),

        // Tier 2: Medieval domain actions with icon + concise label/cost
        UiControlSpec("rail_muster", "Muster and fortify", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("rail_tourney", "Grand Joust tournament", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("rail_raid", "Night castle raid", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("rail_envoy", "Royal envoy and diplomacy", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("rail_briar", "Kestrel of Briarwood favor", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("rail_end_turn", "End turn", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("inspect_siege_keep", "Siege fortified keep", ButtonPresentation.ICON_AND_LABEL, 196f, 64f),
        UiControlSpec("inspect_march_here", "March army into shire", ButtonPresentation.ICON_AND_LABEL, 196f, 64f),
        UiControlSpec("siege_ammo_firepot", "Select fire pot ammunition", ButtonPresentation.ICON_AND_LABEL, 84f, 64f),
        UiControlSpec("siege_ammo_morale", "Select brimstone morale ammunition", ButtonPresentation.ICON_AND_LABEL, 84f, 64f),
        UiControlSpec("muster_foot_1", "Recruit one footman", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("muster_foot_5", "Recruit five footmen", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("muster_knight", "Recruit one knight", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("muster_catapult", "Build one siege catapult", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("muster_keep", "Build stone keep fortification", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("muster_scout", "Hire royal scout", ButtonPresentation.ICON_AND_LABEL, 218f, 64f),
        UiControlSpec("diplomacy_rival_tab", "Select rival house for diplomacy", ButtonPresentation.ICON_AND_LABEL, 136f, 64f),
        UiControlSpec("diplomacy_truce", "Propose diplomatic truce", ButtonPresentation.ICON_AND_LABEL, 228f, 64f),
        UiControlSpec("diplomacy_tribute", "Demand tribute from rival", ButtonPresentation.ICON_AND_LABEL, 228f, 64f),
        UiControlSpec("diplomacy_gift", "Send gold gift to rival", ButtonPresentation.ICON_AND_LABEL, 228f, 64f),
        UiControlSpec("briarwood_ambush", "Briarwood ambush favor", ButtonPresentation.ICON_AND_LABEL, 700f, 76f),
        UiControlSpec("briarwood_vault_guide", "Briarwood vault guide favor", ButtonPresentation.ICON_AND_LABEL, 700f, 76f),
        UiControlSpec("briarwood_forest_levies", "Briarwood forest levies favor", ButtonPresentation.ICON_AND_LABEL, 700f, 76f),
        UiControlSpec("joust_wager_fame", "Wager fame in Grand Joust", ButtonPresentation.ICON_AND_LABEL, 648f, 64f),
        UiControlSpec("joust_wager_gold", "Wager gold in Grand Joust", ButtonPresentation.ICON_AND_LABEL, 648f, 64f),
        UiControlSpec("joust_wager_shire", "Wager border shire in Grand Joust", ButtonPresentation.ICON_AND_LABEL, 648f, 64f),
        UiControlSpec("settings_music", "Toggle music", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_sfx", "Toggle sound effects", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_haptics", "Toggle haptics", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_confirm_battles", "Toggle confirm battles prompt", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_fast_forward_ai", "Toggle fast-forward AI turns", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_joust_quick_strike", "Toggle joust quick-strike", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_raid_tap_assist", "Toggle raid tap-assist buttons", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_reduced_motion", "Toggle reduced motion", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("settings_high_contrast", "Toggle high-contrast map borders", ButtonPresentation.ICON_AND_LABEL, 382f, 64f),
        UiControlSpec("coronation_main_menu", "Return to main menu", ButtonPresentation.ICON_AND_LABEL, 280f, 64f),
        UiControlSpec("rail_archery", "Royal archery contest", ButtonPresentation.ICON_AND_LABEL, 140f, 64f),
        UiControlSpec("title_minigames", "Open quick play minigames", ButtonPresentation.ICON_AND_LABEL, 240f, 64f),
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
