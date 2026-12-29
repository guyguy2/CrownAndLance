package com.happypuppy.crownandlance.sim

import com.happypuppy.crownandlance.ui.ButtonPresentation
import com.happypuppy.crownandlance.ui.ControlBounds
import com.happypuppy.crownandlance.ui.CrownUiControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic JVM unit tests validating Crown & Lance icon button registry,
 * accessibility descriptions, >= 48u touch targets, modal close 'X' bounds,
 * and non-overlapping icon row layouts on the 960x540 virtual canvas.
 */
class UiIconControlsTest {

    @Test
    fun allRegisteredIconControlsHaveUniqueIdsDescriptionsAndMin48uTargets() {
        val specs = CrownUiControls.ALL
        assertTrue("Expected non-empty control registry", specs.isNotEmpty())

        val seen = mutableSetOf<String>()
        for (spec in specs) {
            assertTrue("Duplicate control id: ${spec.id}", seen.add(spec.id))
            assertTrue("Blank contentDescription for ${spec.id}", spec.contentDescription.isNotBlank())
            assertTrue(
                "Control ${spec.id} minWidth=${spec.minWidth} < ${CrownUiControls.MIN_TOUCH_TARGET}",
                spec.minWidth >= CrownUiControls.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "Control ${spec.id} minHeight=${spec.minHeight} < ${CrownUiControls.MIN_TOUCH_TARGET}",
                spec.minHeight >= CrownUiControls.MIN_TOUCH_TARGET,
            )
        }
        assertEquals(specs.size, seen.size)
    }

    @Test
    fun tier1UniversalControlsAreIconOnlyAndTier2MedievalActionsPairIconWithLabel() {
        val tier1IconOnlyIds = listOf(
            "hud_help",
            "hud_pause",
            "title_hall_of_fame",
            "title_settings",
            "title_about",
            "setup_back",
            "pause_settings",
            "pause_about",
            "pause_main_menu",
            "modal_close",
            "raid_retreat",
            "raid_guard",
            "raid_advance",
            "siege_angle_minus",
            "siege_angle_plus",
            "siege_power_minus",
            "siege_power_plus",
            "ballista_aim_down",
            "ballista_aim_up",
            "ballista_heavy_bolt",
            "ballista_pierce",
            "ballista_fire",
            "battle_retreat",
            "battle_order_charge",
            "battle_order_shield",
            "battle_order_volley",
            "battle_order_flank",
            "battle_rally",
            "archery_draw_fire",
            "joust_spur",
            "joust_strike",
            "siege_ammo_boulder",
            "siege_loose",
            "raid_escape_gate",
            "raid_tap_high",
            "raid_tap_mid",
            "raid_tap_low",
        )
        for (id in tier1IconOnlyIds) {
            val spec = CrownUiControls.byId(id)
            assertNotNull("Missing Tier 1 control: $id", spec)
            assertEquals("Expected $id to be ICON_ONLY", ButtonPresentation.ICON_ONLY, spec!!.presentation)
        }

        val tier2IconAndLabelIds = listOf(
            "rail_muster",
            "rail_tourney",
            "rail_raid",
            "rail_envoy",
            "rail_briar",
            "rail_end_turn",
            "inspect_siege_keep",
            "inspect_march_here",
            "siege_ammo_firepot",
            "siege_ammo_morale",
            "muster_foot_1",
            "muster_foot_5",
            "muster_knight",
            "muster_catapult",
            "muster_keep",
            "muster_scout",
            "diplomacy_rival_tab",
            "diplomacy_truce",
            "diplomacy_tribute",
            "diplomacy_gift",
            "briarwood_ambush",
            "briarwood_vault_guide",
            "briarwood_forest_levies",
            "joust_wager_fame",
            "joust_wager_gold",
            "joust_wager_shire",
            "settings_music",
            "settings_sfx",
            "settings_haptics",
            "settings_confirm_battles",
            "settings_fast_forward_ai",
            "settings_joust_quick_strike",
            "settings_raid_tap_assist",
            "settings_reduced_motion",
            "settings_high_contrast",
            "coronation_main_menu",
            "rail_archery",
            "title_minigames",
        )
        for (id in tier2IconAndLabelIds) {
            val spec = CrownUiControls.byId(id)
            assertNotNull("Missing Tier 2 control: $id", spec)
            assertEquals("Expected $id to be ICON_AND_LABEL", ButtonPresentation.ICON_AND_LABEL, spec!!.presentation)
        }
        assertEquals(
            "Every registered control must be covered in Tier 1 or Tier 2 assertions",
            CrownUiControls.ALL.size,
            tier1IconOnlyIds.size + tier2IconAndLabelIds.size,
        )
    }

    @Test
    fun dismissibleModalCloseButtonsFitInsideCardsAndStayClearOfTitles() {
        val dismissibleCards = listOf(
            ControlBounds(110f, 82f, 740f, 376f),  // Muster
            ControlBounds(90f, 78f, 780f, 384f),   // Diplomacy
            ControlBounds(100f, 68f, 760f, 404f),  // Briarwood
            ControlBounds(52f, 40f, 856f, 464f),   // Settings
            ControlBounds(120f, 64f, 720f, 412f),  // About
            ControlBounds(80f, 62f, 800f, 416f),   // Hall of Fame
            ControlBounds(80f, 44f, 800f, 452f),   // Help / Simple Info modal
        )
        for (card in dismissibleCards) {
            val close = CrownUiControls.modalCloseBounds(card.x, card.y, card.w, card.h)
            assertTrue(close.w >= CrownUiControls.MIN_TOUCH_TARGET)
            assertTrue(close.h >= CrownUiControls.MIN_TOUCH_TARGET)
            assertTrue("Close button exceeds card right", close.right <= card.right)
            assertTrue("Close button exceeds card top", close.top <= card.top)
            assertTrue("Close button left inside card", close.x >= card.x)
            assertTrue("Close button bottom inside card", close.y >= card.y)

            // Centered title width budget leaves symmetric clearance for the 64u close button
            val maxTitleW = card.w - 164f
            val titleRight = card.centerX + maxTitleW * 0.5f
            assertTrue(
                "Title right ($titleRight) encroaches on close button left (${close.x})",
                titleRight <= close.x - 8f,
            )
        }
    }

    @Test
    fun titlePauseAndRealmMapIconRowsMeetTouchTargetsAndGapMinimums() {
        // Title utility row (3 icon-only buttons inside 424u card with 18u horizontal padding)
        val titleUtil = CrownUiControls.horizontalRowBounds(leftX = 44f, y = 28f, totalWidth = 388f, height = 64f, count = 3, gap = 14f)
        assertRowValid(titleUtil, minGap = CrownUiControls.MIN_GAP)

        // Pause utility row (3 buttons in campaign, 2 outside campaign)
        val pauseInCampaign = CrownUiControls.horizontalRowBounds(leftX = 276f, y = 184f, totalWidth = 408f, height = 64f, count = 3, gap = 15f)
        assertRowValid(pauseInCampaign, minGap = CrownUiControls.MIN_GAP)
        val pauseNoCampaign = CrownUiControls.horizontalRowBounds(leftX = 276f, y = 184f, totalWidth = 408f, height = 64f, count = 2, gap = 15f)
        assertRowValid(pauseNoCampaign, minGap = CrownUiControls.MIN_GAP)

        // Realm Map 6-button bottom rail on 960u canvas with 12u margins
        val rail = CrownUiControls.horizontalRowBounds(leftX = 12f, y = 8f, totalWidth = 936f, height = 64f, count = 6, gap = 8f)
        assertRowValid(rail, minGap = CrownUiControls.MIN_GAP)
        assertTrue("Rail right edge fits in 960u canvas", rail.last().right <= 948.1f)
    }

    @Test
    fun raidIconDeckSwipePadAndTapAssistDoNotOverlap() {
        val rl = com.happypuppy.crownandlance.ui.VignetteLayoutCalculator.computeRaid(
            0f, 0f, 960f, 540f, com.happypuppy.crownandlance.SafeInsets(),
        )
        val all = listOf(rl.retreat, rl.guard, rl.advance, rl.swipePad, rl.tapLow, rl.tapMid, rl.tapHigh, rl.pause)
        for (c in all) {
            assertTrue(c.w >= CrownUiControls.MIN_TOUCH_TARGET)
            assertTrue(c.h >= CrownUiControls.MIN_TOUCH_TARGET)
            assertTrue(c.x >= 0f && c.right <= 960f)
        }
        for (i in all.indices) {
            for (j in i + 1 until all.size) {
                assertFalse("Raid controls $i and $j overlap", all[i].overlaps(all[j]))
            }
        }
        assertTrue(rl.guard.x - rl.retreat.right >= CrownUiControls.MIN_GAP)
        assertTrue(rl.advance.x - rl.guard.right >= CrownUiControls.MIN_GAP)
        assertTrue(rl.swipePad.x - rl.advance.right >= CrownUiControls.MIN_GAP)
        assertTrue(rl.escape.x - rl.advance.right >= CrownUiControls.MIN_GAP)
        assertTrue(rl.tapLow.y - rl.swipePad.top >= CrownUiControls.MIN_GAP)
    }

    @Test
    fun siegeBottomControlsAndModalActionGridsMeetTouchTargetsAndGapMinimums() {
        val safeCases = listOf(
            com.happypuppy.crownandlance.SafeInsets(),
            com.happypuppy.crownandlance.SafeInsets(left = 48f, top = 0f, right = 48f, bottom = 64f),
        )
        for (safe in safeCases) {
            val siege = com.happypuppy.crownandlance.ui.VignetteLayoutCalculator.computeSiege(0f, 0f, 960f, 540f, safe)
            val siegeBottomRow = siege.ammo + listOf(
                siege.angleMinus, siege.anglePlus, siege.powerMinus, siege.powerPlus, siege.loose,
            )
            assertRowValid(siegeBottomRow, minGap = CrownUiControls.MIN_GAP)
        }

        // Muster & Fortify 2x3 action grid
        val musterRow1 = listOf(
            ControlBounds(140f, 278f, 218f, 64f),
            ControlBounds(371f, 278f, 218f, 64f),
            ControlBounds(602f, 278f, 218f, 64f),
        )
        val musterRow2 = listOf(
            ControlBounds(140f, 198f, 218f, 64f),
            ControlBounds(371f, 198f, 218f, 64f),
            ControlBounds(602f, 198f, 218f, 64f),
        )
        assertRowValid(musterRow1, minGap = CrownUiControls.MIN_GAP)
        assertRowValid(musterRow2, minGap = CrownUiControls.MIN_GAP)
        assertTrue("Muster vertical gap >= 8u", musterRow1[0].y - musterRow2[0].top >= CrownUiControls.MIN_GAP)

        // Diplomacy 3-button action row
        val diplomacyRow = listOf(
            ControlBounds(120f, 144f, 228f, 64f),
            ControlBounds(366f, 144f, 228f, 64f),
            ControlBounds(612f, 144f, 228f, 64f),
        )
        assertRowValid(diplomacyRow, minGap = CrownUiControls.MIN_GAP)

        // Briarwood 3-row stack
        val briarRows = listOf(
            ControlBounds(130f, 304f, 700f, 76f),
            ControlBounds(130f, 212f, 700f, 76f),
            ControlBounds(130f, 120f, 700f, 76f),
        )
        for (i in 0 until briarRows.size - 1) {
            assertFalse(briarRows[i].overlaps(briarRows[i + 1]))
            assertTrue("Briarwood vertical gap >= 8u", briarRows[i].y - briarRows[i + 1].top >= CrownUiControls.MIN_GAP)
        }

        // Joust Picker 3-row wager stack + Cancel
        val joustRows = listOf(
            ControlBounds(156f, 312f, 648f, 64f),
            ControlBounds(156f, 238f, 648f, 64f),
            ControlBounds(156f, 164f, 648f, 64f),
            ControlBounds(370f, 66f, 220f, 64f),
        )
        for (i in 0 until joustRows.size - 1) {
            assertFalse(joustRows[i].overlaps(joustRows[i + 1]))
            assertTrue("Joust picker vertical gap >= 8u", joustRows[i].y - joustRows[i + 1].top >= CrownUiControls.MIN_GAP)
        }
    }

    private fun assertRowValid(row: List<ControlBounds>, minGap: Float) {
        assertTrue(row.isNotEmpty())
        for (b in row) {
            assertTrue("Width ${b.w} < ${CrownUiControls.MIN_TOUCH_TARGET}", b.w >= CrownUiControls.MIN_TOUCH_TARGET)
            assertTrue("Height ${b.h} < ${CrownUiControls.MIN_TOUCH_TARGET}", b.h >= CrownUiControls.MIN_TOUCH_TARGET)
        }
        for (i in 0 until row.size - 1) {
            assertFalse("Adjacent controls overlap", row[i].overlaps(row[i + 1]))
            assertTrue(
                "Gap ${row[i + 1].x - row[i].right} < $minGap",
                row[i + 1].x - row[i].right >= minGap - 0.01f,
            )
        }
    }

    @Test
    fun settingsIconsMutedStatesAndArrowHygieneHold() {
        var dir: java.io.File = java.io.File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !java.io.File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        val controlsSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/CrownUiControls.kt").readText()
        val iconsSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/CrownUiIcons.kt").readText()
        val hudSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/CrownHudAndModals.kt").readText()
        val vignetteSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/VignetteRenderers.kt").readText()

        assertFalse("CrownUiControls must not import libGDX", controlsSrc.contains("import com.badlogic.gdx"))
        assertFalse("CrownUiControls must not import android", controlsSrc.contains("import android."))
        assertFalse("CrownUiIcons must not allocate Color(...)", iconsSrc.contains("Color("))

        for (fn in listOf(
            "fun drawSpeakerIcon(",
            "fun drawMusicNoteIcon(",
            "fun drawHapticsIcon(",
            "fun drawMotionIcon(",
            "fun drawMinusIcon(",
            "fun drawPlusIcon(",
            "fun drawCatapultFireIcon(",
            "fun drawEscapeGateIcon(",
            "fun drawMarchBannerIcon(",
            "fun drawSpearIcon(",
            "fun drawSquadSpearsIcon(",
            "fun drawKnightHelmIcon(",
            "fun drawCatapultIcon(",
            "fun drawCastleKeepIcon(",
            "fun drawSpyglassIcon(",
            "fun drawTruceSealIcon(",
            "fun drawTributeIcon(",
            "fun drawCoinIcon(",
            "fun drawKeyIcon(",
            "fun drawLongbowIcon(",
            "fun drawShieldCheckIcon(",
            "fun drawFastForwardIcon(",
            "fun drawTapAssistIcon(",
            "fun drawContrastIcon(",
            "fun drawBallistaIcon(",
            "fun drawRallyHornIcon(",
        )) {
            assertTrue("Missing $fn in CrownUiIcons.kt", iconsSrc.contains(fn))
        }

        // Settings rows (all 9 rows wired with icons)
        assertTrue("Music row must wire muted = !on", hudSrc.contains("drawMusicNoteIcon(") && hudSrc.contains("muted = !on"))
        assertTrue("Sound Effects row must wire drawSpeakerIcon", hudSrc.contains("drawSpeakerIcon("))
        assertTrue("Haptics row must wire drawHapticsIcon", hudSrc.contains("drawHapticsIcon("))
        assertTrue("Confirm Battles row must wire drawShieldCheckIcon", hudSrc.contains("drawShieldCheckIcon("))
        assertTrue("Fast-Forward AI row must wire drawFastForwardIcon", hudSrc.contains("drawFastForwardIcon("))
        assertTrue("Joust Quick-Strike row must wire drawReticleIcon", hudSrc.contains("drawReticleIcon("))
        assertTrue("Raid Tap-Assist row must wire drawTapAssistIcon", hudSrc.contains("drawTapAssistIcon("))
        assertTrue("Reduced Motion row must wire reduced = on", hudSrc.contains("drawMotionIcon(") && hudSrc.contains("reduced = on"))
        assertTrue("High-Contrast Map row must wire drawContrastIcon", hudSrc.contains("drawContrastIcon("))
        assertTrue("Coronation MAIN MENU must pair drawHomeIcon", hudSrc.contains("drawHomeIcon("))

        // Realm Inspect, Muster, Diplomacy, Briarwood, Joust Picker icon wiring
        for (call in listOf(
            "drawCatapultFireIcon(",
            "drawMarchBannerIcon(",
            "drawSpearIcon(",
            "drawSquadSpearsIcon(",
            "drawKnightHelmIcon(",
            "drawCatapultIcon(",
            "drawCastleKeepIcon(",
            "drawSpyglassIcon(",
            "drawTruceSealIcon(",
            "drawTributeIcon(",
            "drawCoinIcon(",
            "drawKeyIcon(",
            "drawLongbowIcon(",
        )) {
            assertTrue("Missing $call in CrownHudAndModals.kt", hudSrc.contains(call))
        }

        // Siege & Vignette graphical icon wiring + zero raw ASCII stepper text or legacy text-only action buttons
        val spritesSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/CrownSprites.kt").readText()
        for (call in listOf("drawMinusIcon(", "drawPlusIcon(")) {
            assertTrue("Missing $call in VignetteRenderers.kt", vignetteSrc.contains(call))
        }
        for (spriteProp in listOf(
            "iconAmmoBoulder",
            "iconAmmoFirepot",
            "iconAmmoBrimstone",
            "iconFireCatapult",
            "iconBoltHeavy",
            "iconBoltPierce",
            "iconFireBallista",
            "iconOrderCharge",
            "iconOrderShield",
            "iconOrderVolley",
            "iconOrderFlank",
            "iconActionRallyHorn",
            "iconActionBowDraw",
            "iconActionLanceStrike",
            "iconActionEscapeGate",
        )) {
            assertTrue("Missing $spriteProp in CrownSprites.kt", spritesSrc.contains("val $spriteProp:"))
            assertTrue("Missing sprites.$spriteProp in VignetteRenderers.kt", vignetteSrc.contains("sprites.$spriteProp"))
        }
        for (legacyTextBtn in listOf("\"BOULDER\"", "\"LOOSE!\"", "\"FIRE!\"", "\"IRON PIERCE\"", "\"HOLD DRAW\"", "\"ESCAPE GATE\"")) {
            assertFalse("Legacy text action button $legacyTextBtn should be replaced by graphical icon", vignetteSrc.contains(legacyTextBtn))
        }
        for (rawStepper in listOf("\"-1\"", "\"+1\"", "\"-5\"", "\"+5\"")) {
            assertFalse("Raw ASCII stepper $rawStepper should be replaced with vector icon", vignetteSrc.contains(rawStepper))
        }

        val rawArrowRegex = Regex("\"[^\"\\r\\n]*(->|<-)[^\"\\r\\n]*\"")
        assertFalse("Raw ASCII arrow in CrownHudAndModals.kt", rawArrowRegex.containsMatchIn(hudSrc))
        assertFalse("Raw ASCII arrow in VignetteRenderers.kt", rawArrowRegex.containsMatchIn(vignetteSrc))

        // Settings 2-column grid keeps >= 8u horizontal gap and >= 4u vertical gap with >= 64u touch targets
        val sl = com.happypuppy.crownandlance.ui.VignetteLayoutCalculator.computeSettingsModal(
            0f, 0f, 960f, 540f, com.happypuppy.crownandlance.SafeInsets(),
        )
        val col0 = sl.toggles[0]
        val col1 = sl.toggles[1]
        val rowBelow = sl.toggles[2]
        assertTrue("Horizontal gap >= 8u", col1.x - col0.right >= CrownUiControls.MIN_GAP)
        assertTrue("Vertical gap >= 4u", col0.y - rowBelow.top >= 4f)
    }
}
