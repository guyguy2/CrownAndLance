package com.happypuppy.crownandlance.sim

import com.happypuppy.crownandlance.SafeInsets
import com.happypuppy.crownandlance.ui.ActiveModal
import com.happypuppy.crownandlance.ui.ControlBounds
import com.happypuppy.crownandlance.ui.CrownUiControls
import com.happypuppy.crownandlance.ui.GameFlowController
import com.happypuppy.crownandlance.ui.NavigationState
import com.happypuppy.crownandlance.ui.VignetteLayoutCalculator
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pinning JVM unit tests for F1 (Pause->Settings/About/Abandon Save softlock),
 * F2 (BACK/pause on VIGNETTE_RESULT & BACK on TITLE), F8 (no per-frame decodeCampaign),
 * F9 (vignette backdrop preserved while paused), F10 (>= 64u / >= 48dp touch targets),
 * and F11 (SafeInsets compliance & zero Raid Tap-Assist overlap on 16:9).
 */
class GameFlowAndLayoutTest {

    // --- F1: Pause -> Settings / About / Abandon Save ---

    @Test
    fun closingSettingsOrAboutFromPauseReturnsToPauseNeverFrozenNone() {
        val paused = GameFlowController.openModal(
            NavigationState(phase = GamePhase.REALM_MAP),
            ActiveModal.PAUSED,
        )
        assertEquals(GamePhase.PAUSED, paused.phase)
        assertEquals(ActiveModal.PAUSED, paused.activeModal)

        val inSettings = GameFlowController.openSettings(paused)
        assertEquals(GamePhase.PAUSED, inSettings.phase)
        assertEquals(ActiveModal.SETTINGS, inSettings.activeModal)

        val closedSettings = GameFlowController.closeModal(inSettings, hasCampaign = true)
        assertEquals(GamePhase.PAUSED, closedSettings.state.phase)
        assertEquals(ActiveModal.PAUSED, closedSettings.state.activeModal)

        val inAbout = GameFlowController.openAbout(paused)
        val backFromAbout = GameFlowController.handleBackKey(inAbout, hasCampaign = true)
        assertEquals(GamePhase.PAUSED, backFromAbout.state.phase)
        assertEquals(ActiveModal.PAUSED, backFromAbout.state.activeModal)

        // Closing PAUSED itself resumes active gameplay
        val resumed = GameFlowController.closeModal(backFromAbout.state, hasCampaign = true)
        assertEquals(GamePhase.REALM_MAP, resumed.state.phase)
        assertEquals(ActiveModal.NONE, resumed.state.activeModal)
    }

    @Test
    fun abandonSaveFromPauseSettingsTransitionsCleanlyToTitleNeverSoftlocks() {
        val paused = GameFlowController.openModal(
            NavigationState(phase = GamePhase.VIGNETTE_JOUST),
            ActiveModal.PAUSED,
        )
        val inSettings = GameFlowController.openSettings(paused)
        val confirmPrompt = GameFlowController.requestResetSave(inSettings)
        assertEquals(ActiveModal.RESET_SAVE_CONFIRM, confirmPrompt.activeModal)

        // Cancel returns to SETTINGS (never drops to NONE while PAUSED)
        val cancelled = GameFlowController.closeModal(confirmPrompt, hasCampaign = true)
        assertEquals(GamePhase.PAUSED, cancelled.state.phase)
        assertEquals(ActiveModal.SETTINGS, cancelled.state.activeModal)

        // Confirm clears save + vignette engines and moves phase to TITLE while keeping SETTINGS open
        val confirmed = GameFlowController.confirmResetSave(confirmPrompt)
        assertTrue(confirmed.clearVignetteEngines)
        assertEquals(GamePhase.TITLE, confirmed.state.phase)
        assertEquals(ActiveModal.SETTINGS, confirmed.state.activeModal)

        // Closing Settings afterwards lands cleanly on TITLE with NONE
        val done = GameFlowController.closeModal(confirmed.state, hasCampaign = false)
        assertEquals(GamePhase.TITLE, done.state.phase)
        assertEquals(ActiveModal.NONE, done.state.activeModal)
    }

    // --- F2: BACK & pause() on VIGNETTE_RESULT; BACK on TITLE ---

    @Test
    fun backKeyOnVignetteResultDismissesAndClearsEngines() {
        val state = NavigationState(
            phase = GamePhase.VIGNETTE_RAID,
            activeModal = ActiveModal.VIGNETTE_RESULT,
        )
        val res = GameFlowController.handleBackKey(state, hasCampaign = true)
        assertTrue(res.dismissVignetteResult)
        assertTrue(res.clearVignetteEngines)
        assertEquals(ActiveModal.NONE, res.state.activeModal)
    }

    @Test
    fun systemPauseAndResumePreservesVignetteResultModalInsteadOfStrandingPlayer() {
        val resultState = NavigationState(
            phase = GamePhase.VIGNETTE_SIEGE,
            activeModal = ActiveModal.VIGNETTE_RESULT,
        )
        val paused = GameFlowController.onSystemPause(resultState)
        assertEquals(GamePhase.PAUSED, paused.phase)
        assertEquals(ActiveModal.PAUSED, paused.activeModal)
        assertEquals(GamePhase.VIGNETTE_SIEGE, paused.phaseBeforePause)
        assertEquals(ActiveModal.VIGNETTE_RESULT, paused.modalBeforePause)

        val resumed = GameFlowController.resumeFromPause(paused, hasCampaign = true)
        assertEquals(GamePhase.VIGNETTE_SIEGE, resumed.phase)
        assertEquals(ActiveModal.VIGNETTE_RESULT, resumed.activeModal)
        assertEquals(ActiveModal.NONE, resumed.modalBeforePause)

        // Dismissing afterwards cleanly returns to Realm Map or Coronation
        val dismissedToMap = GameFlowController.dismissVignetteResult(hasVictory = false)
        assertEquals(GamePhase.REALM_MAP, dismissedToMap.state.phase)
        assertTrue(dismissedToMap.clearVignetteEngines)

        val dismissedToCoronation = GameFlowController.dismissVignetteResult(hasVictory = true)
        assertEquals(GamePhase.CORONATION, dismissedToCoronation.state.phase)
    }

    @Test
    fun backKeyOnTitleRequestsAppExitInsteadOfSwallowing() {
        val titleState = NavigationState(phase = GamePhase.TITLE, activeModal = ActiveModal.NONE)
        val res = GameFlowController.handleBackKey(titleState, hasCampaign = false)
        assertTrue("BACK on TITLE with no modal must request app exit", res.exitApp)

        val titleWithModal = NavigationState(phase = GamePhase.TITLE, activeModal = ActiveModal.SETTINGS)
        val closeRes = GameFlowController.handleBackKey(titleWithModal, hasCampaign = false)
        assertFalse(closeRes.exitApp)
        assertEquals(ActiveModal.NONE, closeRes.state.activeModal)
    }

    // --- F9: Pausing during vignettes preserves vignette backdrop ---

    @Test
    fun displayPhasePreservesVignetteBackdropWhilePaused() {
        assertEquals(
            GamePhase.VIGNETTE_JOUST,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_JOUST),
        )
        assertEquals(
            GamePhase.VIGNETTE_RAID,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_RAID),
        )
        assertEquals(
            GamePhase.VIGNETTE_SIEGE,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_SIEGE),
        )
        assertEquals(
            GamePhase.VIGNETTE_BALLISTA,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_BALLISTA),
        )
        assertEquals(
            GamePhase.VIGNETTE_BATTLE,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_BATTLE),
        )
        assertEquals(
            GamePhase.VIGNETTE_ARCHERY,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.VIGNETTE_ARCHERY),
        )
        assertEquals(
            GamePhase.REALM_MAP,
            GameFlowController.displayPhaseFor(GamePhase.PAUSED, GamePhase.REALM_MAP),
        )
    }

    // --- F10 & F11: >= 64u touch targets, SafeInsets containment, zero overlap ---

    @Test
    fun vignetteAndSettingsLayoutsRespectSafeInsetsMin64uAndZeroOverlapOn16By9() {
        val safeCases = listOf(
            SafeInsets(0f, 0f, 0f, 0f),
            SafeInsets(left = 48f, top = 0f, right = 48f, bottom = 64f),
            SafeInsets(left = 36f, top = 12f, right = 36f, bottom = 48f),
        )

        for (safe in safeCases) {
            val leftX = 0f
            val bottomY = 0f
            val worldW = 960f
            val worldH = 540f

            // Joust
            val joust = VignetteLayoutCalculator.computeJoust(leftX, bottomY, worldW, worldH, safe)
            assertControlsValid("Joust($safe)", listOf(joust.spur, joust.strike, joust.pause), leftX, bottomY, worldW, worldH, safe)

            // Raid (Duel mode controls + Tap-Assist + Pause)
            val raid = VignetteLayoutCalculator.computeRaid(leftX, bottomY, worldW, worldH, safe)
            val raidDuelControls = listOf(
                raid.retreat, raid.guard, raid.advance, raid.swipePad,
                raid.tapLow, raid.tapMid, raid.tapHigh, raid.pause,
            )
            assertControlsValid("RaidDuel($safe)", raidDuelControls, leftX, bottomY, worldW, worldH, safe)

            // Raid (Escape + Tap-Assist must never overlap either)
            val raidVaultControls = listOf(
                raid.retreat, raid.guard, raid.advance, raid.escape,
                raid.tapLow, raid.tapMid, raid.tapHigh, raid.pause,
            )
            assertControlsValid("RaidVault($safe)", raidVaultControls, leftX, bottomY, worldW, worldH, safe)
            for (chest in raid.chests) {
                assertInsideSafe("RaidChest($safe)", chest, leftX, bottomY, worldW, worldH, safe)
                assertTrue("Chest w >= 64f", chest.w >= CrownUiControls.MIN_TOUCH_TARGET)
                assertTrue("Chest h >= 64f", chest.h >= CrownUiControls.MIN_TOUCH_TARGET)
            }

            // Siege
            val siege = VignetteLayoutCalculator.computeSiege(leftX, bottomY, worldW, worldH, safe)
            val siegeControls = siege.ammo + listOf(
                siege.angleMinus, siege.anglePlus, siege.powerMinus, siege.powerPlus, siege.loose, siege.pause,
            )
            assertControlsValid("Siege($safe)", siegeControls, leftX, bottomY, worldW, worldH, safe)

            // Ballista Defense
            val ballista = VignetteLayoutCalculator.computeBallista(leftX, bottomY, worldW, worldH, safe)
            assertControlsValid(
                "Ballista($safe)",
                listOf(ballista.aimDown, ballista.aimUp, ballista.heavyBolt, ballista.pierceToggle, ballista.fireBtn, ballista.pause),
                leftX, bottomY, worldW, worldH, safe,
            )

            // Field Battle
            val battle = VignetteLayoutCalculator.computeFieldBattle(leftX, bottomY, worldW, worldH, safe)
            assertControlsValid(
                "FieldBattle($safe)",
                listOf(battle.retreatBtn) + battle.orders + listOf(battle.rallyBtn, battle.pause),
                leftX, bottomY, worldW, worldH, safe,
            )

            // Royal Archery
            val archery = VignetteLayoutCalculator.computeArchery(leftX, bottomY, worldW, worldH, safe)
            assertControlsValid(
                "Archery($safe)",
                listOf(archery.drawFireBtn, archery.pause),
                leftX, bottomY, worldW, worldH, safe,
            )

            // Settings Modal
            val settings = VignetteLayoutCalculator.computeSettingsModal(leftX, bottomY, worldW, worldH, safe)
            assertInsideSafe("SettingsCard($safe)", settings.card, leftX, bottomY, worldW, worldH, safe)
            val settingsControls = settings.toggles + listOf(settings.resetBtn, settings.closeBtn)
            assertControlsValid("Settings($safe)", settingsControls, leftX, bottomY, worldW, worldH, safe)
        }
    }

    @Test
    fun realmMapLayoutAdaptsCleanlyAcrossPhone20By9Phone16By9AndIpad4By3() {
        data class ViewportCase(
            val name: String,
            val leftX: Float,
            val bottomY: Float,
            val worldW: Float,
            val worldH: Float,
            val safe: SafeInsets,
            val expectDualSide: Boolean,
            val minMapH: Float,
        )

        val cases = listOf(
            ViewportCase("Pixel10_20x9", -126f, 0f, 1212f, 540f, SafeInsets(48f, 8f, 12f, 24f), true, 490f),
            ViewportCase("iPhone_19_5x9", -105f, 0f, 1170f, 540f, SafeInsets(56f, 8f, 56f, 24f), true, 490f),
            ViewportCase("Phone_16x9_Clean", 0f, 0f, 960f, 540f, SafeInsets(), false, 380f),
            ViewportCase("Phone_16x9_HeavySafe", 0f, 0f, 960f, 540f, SafeInsets(48f, 12f, 48f, 64f), false, 320f),
            ViewportCase("iPad_4x3", 0f, -90f, 960f, 720f, SafeInsets(12f, 20f, 12f, 24f), false, 530f),
        )

        for (tc in cases) {
            val ml = VignetteLayoutCalculator.computeRealmMap(tc.leftX, tc.bottomY, tc.worldW, tc.worldH, tc.safe)
            assertEquals("${tc.name} dual-side mode", tc.expectDualSide, ml.isDualSide)
            assertTrue("${tc.name} mapArea.h ${ml.mapArea.h} < ${tc.minMapH}", ml.mapArea.h >= tc.minMapH)

            val allButtons = listOf(
                ml.helpBtn, ml.pauseBtn,
                ml.musterBtn, ml.joustBtn, ml.raidBtn, ml.archeryBtn, ml.endTurnBtn,
                ml.inspectCtaBtn,
            )
            assertControlsValid("RealmMapButtons(${tc.name})", allButtons, tc.leftX, tc.bottomY, tc.worldW, tc.worldH, tc.safe)

            // Cards and mapArea stay strictly inside safe insets and never overlap each other
            assertInsideSafe("${tc.name}.headerCard", ml.headerCard, tc.leftX, tc.bottomY, tc.worldW, tc.worldH, tc.safe)
            assertInsideSafe("${tc.name}.inspectCard", ml.inspectCard, tc.leftX, tc.bottomY, tc.worldW, tc.worldH, tc.safe)
            assertInsideSafe("${tc.name}.mapArea", ml.mapArea, tc.leftX, tc.bottomY, tc.worldW, tc.worldH, tc.safe)
            assertFalse("${tc.name} header overlaps inspect", ml.headerCard.overlaps(ml.inspectCard))
            assertFalse("${tc.name} header overlaps mapArea", ml.headerCard.overlaps(ml.mapArea))
            assertFalse("${tc.name} inspect overlaps mapArea", ml.inspectCard.overlaps(ml.mapArea))
            for (btn in listOf(ml.helpBtn, ml.pauseBtn, ml.musterBtn, ml.joustBtn, ml.raidBtn, ml.archeryBtn, ml.endTurnBtn)) {
                assertFalse("${tc.name} right dock btn overlaps mapArea", btn.overlaps(ml.mapArea))
                assertFalse("${tc.name} right dock btn overlaps headerCard", btn.overlaps(ml.headerCard))
                assertFalse("${tc.name} right dock btn overlaps inspectCard", btn.overlaps(ml.inspectCard))
            }

            // Right dock vertical gaps >= 8u
            assertTrue("${tc.name} help-muster gap", ml.helpBtn.y - ml.musterBtn.top >= CrownUiControls.MIN_GAP - 0.01f)
            assertTrue("${tc.name} muster-joust gap", ml.musterBtn.y - ml.joustBtn.top >= CrownUiControls.MIN_GAP - 0.01f)
            assertTrue("${tc.name} joust-raid gap", ml.joustBtn.y - ml.raidBtn.top >= CrownUiControls.MIN_GAP - 0.01f)
            assertTrue("${tc.name} raid-archery gap", ml.raidBtn.y - ml.archeryBtn.top >= CrownUiControls.MIN_GAP - 0.01f)
            assertTrue("${tc.name} archery-endTurn gap", ml.archeryBtn.y - ml.endTurnBtn.top >= CrownUiControls.MIN_GAP - 0.01f)

            // Every Quick Crown and Grand Realm shire center stays comfortably inside mapArea
            for (scale in CampaignScale.entries) {
                for (node in RealmMapCatalog.topology(scale).nodes) {
                    val cx = ml.mapToWorldX(node.centerX)
                    val cy = ml.mapToWorldY(node.centerY)
                    assertTrue("${tc.name} $scale node ${node.name} X inside mapArea", cx >= ml.mapArea.x + 28f && cx <= ml.mapArea.right - 28f)
                    assertTrue("${tc.name} $scale node ${node.name} Y inside mapArea", cy >= ml.mapArea.y + 34f && cy <= ml.mapArea.top - 34f)
                }
            }
        }
    }

    @Test
    fun touchTargetFloorMeets48dpPhysicalMinimumOn411dpPhone() {
        // Pixel_10 landscape height = 411dp mapped onto 540 virtual world units
        val dpPerWorldUnit = 411f / 540f
        val minPhysicalDp = CrownUiControls.MIN_TOUCH_TARGET * dpPerWorldUnit
        assertTrue(
            "MIN_TOUCH_TARGET (${CrownUiControls.MIN_TOUCH_TARGET}u = ${minPhysicalDp}dp) must be >= 48dp",
            minPhysicalDp >= 48f,
        )
    }

    // --- F8 & F6 source-level hygiene guards ---

    @Test
    fun mainGameCachesSavePresenceAndInvalidatesMapTextureOnResume() {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        val gameSrc = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/CrownAndLanceGdxGame.kt").readText()
        val renderSceneBlock = gameSrc.substringAfter("private fun renderScene(").substringBefore("private fun renderStartupSplash(")
        assertFalse(
            "renderScene() must not call CrownSaveCodec.decodeCampaign() every frame",
            renderSceneBlock.contains("CrownSaveCodec.decodeCampaign"),
        )
        assertTrue(
            "resume() must call mapPixmapRenderer.invalidateTexture()",
            gameSrc.contains("mapPixmapRenderer.invalidateTexture()"),
        )
        assertTrue(
            "renderScene() must use GameFlowController.displayPhaseFor",
            renderSceneBlock.contains("GameFlowController.displayPhaseFor("),
        )
    }

    private fun assertInsideSafe(
        label: String,
        b: ControlBounds,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safe: SafeInsets,
    ) {
        val safeLeft = leftX + safe.left
        val safeRight = leftX + worldW - safe.right
        val safeBottom = bottomY + safe.bottom
        val safeTop = bottomY + worldH - safe.top
        assertTrue("$label left ${b.x} < safeLeft $safeLeft", b.x >= safeLeft - 0.01f)
        assertTrue("$label right ${b.right} > safeRight $safeRight", b.right <= safeRight + 0.01f)
        assertTrue("$label bottom ${b.y} < safeBottom $safeBottom", b.y >= safeBottom - 0.01f)
        assertTrue("$label top ${b.top} > safeTop $safeTop", b.top <= safeTop + 0.01f)
    }

    private fun assertControlsValid(
        label: String,
        controls: List<ControlBounds>,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safe: SafeInsets,
    ) {
        for ((idx, c) in controls.withIndex()) {
            assertTrue("$label[$idx] width ${c.w} < ${CrownUiControls.MIN_TOUCH_TARGET}", c.w >= CrownUiControls.MIN_TOUCH_TARGET - 0.01f)
            assertTrue("$label[$idx] height ${c.h} < ${CrownUiControls.MIN_TOUCH_TARGET}", c.h >= CrownUiControls.MIN_TOUCH_TARGET - 0.01f)
            assertInsideSafe("$label[$idx]", c, leftX, bottomY, worldW, worldH, safe)
        }
        for (i in controls.indices) {
            for (j in i + 1 until controls.size) {
                assertFalse(
                    "$label controls $i (${controls[i]}) and $j (${controls[j]}) overlap",
                    controls[i].overlaps(controls[j]),
                )
            }
        }
    }
}
