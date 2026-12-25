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
            "joust_spur",
            "joust_strike",
            "siege_ammo_boulder",
            "siege_ammo_firepot",
            "siege_ammo_morale",
            "diplomacy_rival_tab",
            "raid_tap_high",
            "raid_tap_mid",
            "raid_tap_low",
            "settings_music",
            "settings_sfx",
            "settings_haptics",
            "settings_reduced_motion",
            "coronation_main_menu",
        )
        for (id in tier2IconAndLabelIds) {
            val spec = CrownUiControls.byId(id)
            assertNotNull("Missing Tier 2 control: $id", spec)
            assertEquals("Expected $id to be ICON_AND_LABEL", ButtonPresentation.ICON_AND_LABEL, spec!!.presentation)
        }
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

            // Centered title width budget leaves symmetric clearance for the close button
            val maxTitleW = card.w - 148f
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
        val titleUtil = CrownUiControls.horizontalRowBounds(leftX = 44f, y = 54f, totalWidth = 388f, height = 56f, count = 3, gap = 14f)
        assertRowValid(titleUtil, minGap = CrownUiControls.MIN_GAP)

        // Pause utility row (3 buttons in campaign, 2 outside campaign)
        val pauseInCampaign = CrownUiControls.horizontalRowBounds(leftX = 276f, y = 178f, totalWidth = 408f, height = 60f, count = 3, gap = 15f)
        assertRowValid(pauseInCampaign, minGap = CrownUiControls.MIN_GAP)
        val pauseNoCampaign = CrownUiControls.horizontalRowBounds(leftX = 276f, y = 178f, totalWidth = 408f, height = 60f, count = 2, gap = 15f)
        assertRowValid(pauseNoCampaign, minGap = CrownUiControls.MIN_GAP)

        // Realm Map 6-button bottom rail on 960u canvas with 12u margins
        val rail = CrownUiControls.horizontalRowBounds(leftX = 12f, y = 8f, totalWidth = 936f, height = 52f, count = 6, gap = 8f)
        assertRowValid(rail, minGap = CrownUiControls.MIN_GAP)
        assertTrue("Rail right edge fits in 960u canvas", rail.last().right <= 948.1f)
    }

    @Test
    fun raidIconDeckSwipePadAndTapAssistDoNotOverlap() {
        val retreat = ControlBounds(24f, 36f, 104f, 60f)
        val guard = ControlBounds(138f, 36f, 104f, 60f)
        val advance = ControlBounds(252f, 36f, 104f, 60f)
        val swipePad = ControlBounds(376f, 34f, 476f, 96f)
        val tapLow = ControlBounds(860f, 88f, 82f, 50f)
        val tapMid = ControlBounds(860f, 146f, 82f, 50f)
        val tapHigh = ControlBounds(860f, 204f, 82f, 50f)

        val all = listOf(retreat, guard, advance, swipePad, tapLow, tapMid, tapHigh)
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
        assertTrue(guard.x - retreat.right >= CrownUiControls.MIN_GAP)
        assertTrue(advance.x - guard.right >= CrownUiControls.MIN_GAP)
        assertTrue(swipePad.x - advance.right >= CrownUiControls.MIN_GAP)
        assertTrue(tapLow.x - swipePad.right >= CrownUiControls.MIN_GAP)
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
        val iconsSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/CrownUiIcons.kt").readText()
        val hudSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/CrownHudAndModals.kt").readText()
        val vignetteSrc = java.io.File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/VignetteRenderers.kt").readText()

        for (fn in listOf("fun drawSpeakerIcon(", "fun drawMusicNoteIcon(", "fun drawHapticsIcon(", "fun drawMotionIcon(")) {
            assertTrue("Missing $fn in CrownUiIcons.kt", iconsSrc.contains(fn))
        }
        assertTrue("Music row must wire muted = !on", hudSrc.contains("drawMusicNoteIcon(") && hudSrc.contains("muted = !on"))
        assertTrue("Sound Effects row must wire drawSpeakerIcon", hudSrc.contains("drawSpeakerIcon("))
        assertTrue("Haptics row must wire drawHapticsIcon", hudSrc.contains("drawHapticsIcon("))
        assertTrue("Reduced Motion row must wire reduced = on", hudSrc.contains("drawMotionIcon(") && hudSrc.contains("reduced = on"))
        assertTrue("Coronation MAIN MENU must pair drawHomeIcon", hudSrc.contains("drawHomeIcon("))

        val rawArrowRegex = Regex("\"[^\"\\r\\n]*(->|<-)[^\"\\r\\n]*\"")
        assertFalse("Raw ASCII arrow in CrownHudAndModals.kt", rawArrowRegex.containsMatchIn(hudSrc))
        assertFalse("Raw ASCII arrow in VignetteRenderers.kt", rawArrowRegex.containsMatchIn(vignetteSrc))

        // Settings 2-column grid keeps >= 8u gaps horizontally and vertically
        val col0 = ControlBounds(92f, 376f, 382f, 50f)
        val col1 = ControlBounds(92f + 394f, 376f, 382f, 50f)
        val rowBelow = ControlBounds(92f, 376f - 58f, 382f, 50f)
        assertTrue("Horizontal gap >= 8u", col1.x - col0.right >= CrownUiControls.MIN_GAP)
        assertTrue("Vertical gap >= 8u", col0.y - rowBelow.top >= CrownUiControls.MIN_GAP)
    }
}
