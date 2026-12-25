package com.happypuppy.crownandlance.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.crownandlance.SafeInsets
import com.happypuppy.crownandlance.render.CrownSprites
import com.happypuppy.crownandlance.render.VignetteRenderers
import com.happypuppy.crownandlance.sim.BattleOutcome
import com.happypuppy.crownandlance.sim.BattlePreview
import com.happypuppy.crownandlance.sim.BriarwoodPower
import com.happypuppy.crownandlance.sim.CampaignEngine
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignSetupConfig
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.Difficulty
import com.happypuppy.crownandlance.sim.DiplomacySystem
import com.happypuppy.crownandlance.sim.GamePhase
import com.happypuppy.crownandlance.sim.GameSettings
import com.happypuppy.crownandlance.sim.HallOfFameEntry
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.JoustWager
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.UnitCosts

enum class ActiveModal {
    NONE,
    HELP,
    MUSTER,
    DIPLOMACY,
    BRIARWOOD,
    JOUST_PICKER,
    RAID_PICKER,
    BATTLE_CONFIRM,
    BATTLE_RESULT,
    TURN_SUMMARY,
    PAUSED,
    SETTINGS,
    HALL_OF_FAME,
    ABOUT,
    RESET_SAVE_CONFIRM,
    VIGNETTE_RULES,
    VIGNETTE_RESULT,
}

sealed class HudAction {
    data object ResumeCampaign : HudAction()
    data object OpenNewSoloSetup : HudAction()
    data object OpenPassPlaySetup : HudAction()
    data object OpenHallOfFame : HudAction()
    data object OpenSettings : HudAction()
    data object OpenAbout : HudAction()
    data object BackToTitle : HudAction()
    data object StartConfiguredCampaign : HudAction()
    data object ToggleScale : HudAction()
    data object CycleDifficulty : HudAction()
    data object CyclePlayerCount : HudAction()
    data class CycleSlotHouse(val slotIndex: Int) : HudAction()
    data object DismissPrivacyCurtain : HudAction()
    data class OpenModal(val modal: ActiveModal) : HudAction()
    data object CloseModal : HudAction()
    data class Recruit(val footmen: Int, val knights: Int, val catapults: Int) : HudAction()
    data object BuildKeep : HudAction()
    data object HireScout : HudAction()
    data class DiplomacyTruce(val target: HouseId) : HudAction()
    data class DiplomacyTribute(val target: HouseId) : HudAction()
    data class DiplomacyGift(val target: HouseId) : HudAction()
    data class SelectDiplomacyTarget(val target: HouseId) : HudAction()
    data class SelectJoustRival(val rival: HouseId) : HudAction()
    data class UseBriarwood(val power: BriarwoodPower) : HudAction()
    data class StartJoust(val rival: HouseId, val wager: JoustWager) : HudAction()
    data class StartRaid(val rival: HouseId) : HudAction()
    data class ConfirmMarch(val fromShireId: Int, val toShireId: Int) : HudAction()
    data class LaunchSiege(val fromShireId: Int, val toShireId: Int) : HudAction()
    data object EndTurn : HudAction()
    data object ResumeFromPause : HudAction()
    data object SaveAndQuitToTitle : HudAction()
    data class ToggleSetting(val index: Int) : HudAction()
    data object RequestResetSave : HudAction()
    data object ConfirmResetSave : HudAction()
    data object OpenPrivacyPolicy : HudAction()
    data object RateApp : HudAction()
    data object DismissVignetteRules : HudAction()
    data object DismissVignetteResult : HudAction()
    data object RaidTapParryHigh : HudAction()
    data object RaidTapParryMid : HudAction()
    data object RaidTapParryLow : HudAction()
}

data class PendingBattlePrompt(
    val fromShireId: Int,
    val toShireId: Int,
    val preview: BattlePreview,
)

data class VignetteResultBanner(
    val title: String,
    val subtitle: String,
    val accentSuccess: Boolean,
)

class CrownHudAndModals(
    private val sprites: CrownSprites,
    private val vignetteRenderers: VignetteRenderers,
    private val fontScaleFactor: Float,
    private val appVersionName: String,
    private val appVersionCode: Int,
    private val rateAppSubtitle: String,
) {
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val buttonTargets = ArrayList<Pair<HitRect, HudAction>>(24)

    var selectedDiplomacyTarget: HouseId = HouseId.DREADSTONE
    var selectedJoustWager: JoustWager = JoustWager.FAME
    var selectedJoustRival: HouseId = HouseId.DEVANE

    fun handleTouchDown(wx: Float, wy: Float): HudAction? {
        for (i in buttonTargets.indices.reversed()) {
            val (rect, action) = buttonTargets[i]
            if (rect.contains(wx, wy)) {
                return action
            }
        }
        return null
    }

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        phase: GamePhase,
        modal: ActiveModal,
        state: CampaignState?,
        hasSavedCampaign: Boolean,
        setupConfig: CampaignSetupConfig,
        passPlayCount: Int,
        selectedShireId: Int?,
        settings: GameSettings,
        hallOfFame: List<HallOfFameEntry>,
        pendingBattlePrompt: PendingBattlePrompt?,
        lastBattleOutcome: BattleOutcome?,
        vignetteRulesTitle: String,
        vignetteRulesLines: List<String>,
        vignetteResult: VignetteResultBanner?,
        statusBanner: String?,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safe: SafeInsets,
    ) {
        buttonTargets.clear()

        val minX = leftX + safe.left + 12f
        val maxX = leftX + worldW - safe.right - 12f
        val minY = bottomY + safe.bottom + 8f
        val maxY = bottomY + worldH - safe.top - 8f

        when (phase) {
            GamePhase.TITLE -> renderTitleScreen(
                batch, shapes, font, hasSavedCampaign,
                leftX, bottomY, worldW, worldH, minX, maxX, minY, maxY,
            )
            GamePhase.CAMPAIGN_SETUP -> renderSetupScreen(
                batch, shapes, font, setupConfig, passPlayCount,
                leftX, bottomY, worldW, worldH, minX, maxX, minY, maxY,
            )
            GamePhase.CORONATION -> if (state != null) {
                renderCoronationScreen(batch, shapes, font, state, leftX, bottomY, worldW, worldH, minX, maxX, minY, maxY)
            }
            GamePhase.REALM_MAP, GamePhase.PASS_CURTAIN, GamePhase.TURN_SUMMARY -> if (state != null) {
                renderRealmHud(batch, shapes, font, state, selectedShireId, statusBanner, minX, maxX, minY, maxY)
                if (state.pendingPrivacyCurtain && modal == ActiveModal.NONE) {
                    renderPrivacyCurtain(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
                }
            }
            GamePhase.VIGNETTE_JOUST, GamePhase.VIGNETTE_RAID, GamePhase.VIGNETTE_SIEGE -> {
                renderVignetteTopBar(batch, shapes, font, phase, settings, minX, maxX, maxY)
            }
            GamePhase.PAUSED -> {
                if (state != null && modal == ActiveModal.NONE) {
                    renderRealmHud(batch, shapes, font, state, selectedShireId, statusBanner, minX, maxX, minY, maxY)
                }
            }
            GamePhase.INTRO -> Unit
        }

        // Modal overlays consume everything underneath
        when (modal) {
            ActiveModal.NONE -> Unit
            ActiveModal.HELP -> renderHelpModal(batch, shapes, font, leftX, bottomY, worldW, worldH)
            ActiveModal.MUSTER -> if (state != null) renderMusterModal(batch, shapes, font, state, selectedShireId, leftX, bottomY, worldW, worldH)
            ActiveModal.DIPLOMACY -> if (state != null) renderDiplomacyModal(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
            ActiveModal.BRIARWOOD -> if (state != null) renderBriarwoodModal(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
            ActiveModal.JOUST_PICKER -> if (state != null) renderJoustPickerModal(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
            ActiveModal.RAID_PICKER -> if (state != null) renderRaidPickerModal(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
            ActiveModal.BATTLE_CONFIRM -> if (state != null && pendingBattlePrompt != null) {
                renderBattleConfirmModal(batch, shapes, font, state, pendingBattlePrompt, leftX, bottomY, worldW, worldH)
            }
            ActiveModal.BATTLE_RESULT -> if (lastBattleOutcome != null) {
                renderSimpleInfoModal(batch, shapes, font, if (lastBattleOutcome.attackerWon) "VICTORY ON THE FIELD" else "ARMY REPULSED", listOf(lastBattleOutcome.summary, "Attacker lost ${lastBattleOutcome.attackerCasualties.totalUnits} | Defender lost ${lastBattleOutcome.defenderCasualties.totalUnits}"), leftX, bottomY, worldW, worldH)
            }
            ActiveModal.TURN_SUMMARY -> if (state != null) {
                renderSimpleInfoModal(batch, shapes, font, "SEASON CHRONICLE", state.turnLog.takeLast(4), leftX, bottomY, worldW, worldH)
            }
            ActiveModal.PAUSED -> renderPauseModal(batch, shapes, font, state != null, leftX, bottomY, worldW, worldH)
            ActiveModal.SETTINGS -> renderSettingsModal(batch, shapes, font, settings, leftX, bottomY, worldW, worldH)
            ActiveModal.HALL_OF_FAME -> renderHallOfFameModal(batch, shapes, font, hallOfFame, leftX, bottomY, worldW, worldH)
            ActiveModal.ABOUT -> renderAboutModal(batch, shapes, font, leftX, bottomY, worldW, worldH)
            ActiveModal.RESET_SAVE_CONFIRM -> renderResetConfirmModal(batch, shapes, font, leftX, bottomY, worldW, worldH)
            ActiveModal.VIGNETTE_RULES -> renderVignetteRulesModal(batch, shapes, font, vignetteRulesTitle, vignetteRulesLines, leftX, bottomY, worldW, worldH)
            ActiveModal.VIGNETTE_RESULT -> if (vignetteResult != null) renderVignetteResultModal(batch, shapes, font, vignetteResult, leftX, bottomY, worldW, worldH)
        }
    }

    private fun addBtn(
        shapes: ShapeRenderer,
        rect: HitRect,
        fill: Color,
        border: Color,
        action: HudAction,
        radius: Float = 12f,
    ) {
        GameUiPrimitives.drawButton(shapes, rect, fill, border, radius)
        buttonTargets.add(rect to action)
    }

    private fun addModalCloseBtn(shapes: ShapeRenderer, card: HitRect): HitRect {
        val b = CrownUiControls.modalCloseBounds(card.x, card.y, card.w, card.h)
        val rect = HitRect(b.x, b.y, b.w, b.h)
        addBtn(shapes, rect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal, 10f)
        CrownUiIcons.drawCloseIcon(shapes, b.centerX, b.centerY, GameUiPalette.TEXT_PRIMARY, scale = 0.95f)
        return rect
    }

    private fun renderTitleScreen(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        hasSavedCampaign: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        batch.begin()
        vignetteRenderers.drawCoverBackdrop(batch, sprites.bgTitleKeep, leftX, bottomY, worldW, worldH, 0.90f)
        batch.end()

        val card = HitRect(minX + 14f, minY + 18f, 424f, maxY - minY - 36f)
        val btnW = card.w - 36f
        val btnX = card.x + 18f
        val ctaH = if (hasSavedCampaign) 54f else 58f
        val ctaStep = if (hasSavedCampaign) 66f else 72f
        val firstCtaY = if (hasSavedCampaign) card.y + card.h - 170f else card.y + card.h - 196f
        val utilRow = CrownUiControls.horizontalRowBounds(btnX, card.y + 28f, btnW, 56f, 3, 14f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)

        var cy = firstCtaY
        if (hasSavedCampaign) {
            addBtn(shapes, HitRect(btnX, cy, btnW, ctaH), GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeCampaign)
            cy -= ctaStep
        }
        addBtn(
            shapes,
            HitRect(btnX, cy, btnW, ctaH),
            if (hasSavedCampaign) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ROYAL_GOLD,
            GameUiPalette.TEXT_PRIMARY,
            HudAction.OpenNewSoloSetup,
        )
        cy -= ctaStep
        addBtn(shapes, HitRect(btnX, cy, btnW, ctaH), GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenPassPlaySetup)

        // Icon-only utility row: Hall of Fame (trophy), Settings (gear), About (info)
        val hofRect = HitRect(utilRow[0].x, utilRow[0].y, utilRow[0].w, utilRow[0].h)
        val setRect = HitRect(utilRow[1].x, utilRow[1].y, utilRow[1].w, utilRow[1].h)
        val abtRect = HitRect(utilRow[2].x, utilRow[2].y, utilRow[2].w, utilRow[2].h)
        addBtn(shapes, hofRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.OpenHallOfFame)
        addBtn(shapes, setRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        addBtn(shapes, abtRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)

        CrownUiIcons.drawTrophyIcon(shapes, utilRow[0].centerX, utilRow[0].centerY, GameUiPalette.ROYAL_GOLD, GameUiPalette.SURFACE_ELEVATED, scale = 1.12f)
        CrownUiIcons.drawSettingsGearIcon(shapes, utilRow[1].centerX, utilRow[1].centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.12f)
        CrownUiIcons.drawInfoIcon(shapes, utilRow[2].centerX, utilRow[2].centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.12f)

        val rx = maxX - 196f
        GameUiPrimitives.drawRoundedRectFilled(shapes, rx - 180f, minY + 38f, 360f, 36f, 10f, GameUiPalette.MAP_PILL_BG)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CROWN & LANCE",
            card.x + card.w * 0.5f, card.y + card.h - 46f,
            fontScaleFactor * UiTypography.HERO, GameUiPalette.ROYAL_GOLD,
            maxWidth = card.w - 28f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "16-Bit Realm Conquest",
            card.x + card.w * 0.5f, card.y + card.h - 86f,
            fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = card.w - 28f,
        )

        var ty = firstCtaY + ctaH * 0.5f
        if (hasSavedCampaign) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME CAMPAIGN", btnX + btnW * 0.5f, ty, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = btnW - 20f)
            ty -= ctaStep
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "NEW CAMPAIGN",
            btnX + btnW * 0.5f, ty, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = btnW - 20f,
        )
        ty -= ctaStep
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PASS & PLAY (2-4P)", btnX + btnW * 0.5f, ty, fontScaleFactor * UiTypography.CTA, GameUiPalette.TEXT_PRIMARY, maxWidth = btnW - 20f)

        // Right side heraldic crest showcase
        batch.draw(sprites.crestFor(HouseId.ASHFORD), rx - 82f, minY + 186f, 70f, 70f)
        batch.draw(sprites.crestFor(HouseId.HIGHKEEP), rx + 12f, minY + 186f, 70f, 70f)
        batch.draw(sprites.crestFor(HouseId.THORN), rx - 82f, minY + 98f, 70f, 70f)
        batch.draw(sprites.crestFor(HouseId.IRONHORN), rx + 12f, minY + 98f, 70f, 70f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "THE SHATTERED REALM OF ELDERMERE",
            rx, minY + 56f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 340f, shadow = true,
        )
        batch.end()
    }

    private fun renderSetupScreen(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        config: CampaignSetupConfig,
        passPlayCount: Int,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        batch.begin()
        vignetteRenderers.drawCoverBackdrop(batch, sprites.bgTitleKeep, leftX, bottomY, worldW, worldH, 0.55f)
        batch.end()

        val card = HitRect(minX + 12f, minY + 10f, maxX - minX - 24f, maxY - minY - 20f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        val topRowY = card.y + card.h - 116f
        val colW = (card.w - 64f) / 3f
        val scaleBtn = HitRect(card.x + 20f, topRowY, colW, 54f)
        val diffBtn = HitRect(card.x + 32f + colW, topRowY, colW, 54f)
        val playersBtn = HitRect(card.x + 44f + colW * 2f, topRowY, colW, 54f)
        addBtn(shapes, scaleBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.ToggleScale)
        addBtn(shapes, diffBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.CycleDifficulty)
        addBtn(shapes, playersBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.CyclePlayerCount)

        // Champion cards (up to 4 slots)
        val count = passPlayCount.coerceIn(1, 4)
        val slotH = 192f
        val slotY = topRowY - slotH - 16f
        val slotW = (card.w - 40f - (count - 1) * 10f) / count
        for (i in 0 until count) {
            val r = HitRect(card.x + 20f + i * (slotW + 10f), slotY, slotW, slotH)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            addBtn(shapes, r, GameUiPalette.SURFACE_ELEVATED, Color.valueOf(house.colorHex), HudAction.CycleSlotHouse(i), 14f)
        }

        val backBtn = HitRect(card.x + 20f, card.y + 18f, 64f, 54f)
        val startBtn = HitRect(card.x + card.w - 280f, card.y + 18f, 260f, 54f)
        addBtn(shapes, backBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.BackToTitle)
        CrownUiIcons.drawBackArrowIcon(shapes, backBtn.x + backBtn.w * 0.5f, backBtn.y + backBtn.h * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 1.08f)
        addBtn(shapes, startBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.StartConfiguredCampaign)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN SETUP", card.x + card.w * 0.5f, card.y + card.h - 32f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, config.scale.label, scaleBtn.x + scaleBtn.w * 0.5f, scaleBtn.y + 27f, fontScaleFactor * UiTypography.BUTTON, maxWidth = scaleBtn.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Difficulty: ${config.difficulty.label}", diffBtn.x + diffBtn.w * 0.5f, diffBtn.y + 27f, fontScaleFactor * UiTypography.BUTTON, maxWidth = diffBtn.w - 16f)
        val modeStr = if (passPlayCount <= 1) "Solo (1P vs AI)" else "Pass & Play: ${passPlayCount}P"
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeStr, playersBtn.x + playersBtn.w * 0.5f, playersBtn.y + 27f, fontScaleFactor * UiTypography.BUTTON, maxWidth = playersBtn.w - 16f)

        for (i in 0 until count) {
            val r = HitRect(card.x + 20f + i * (slotW + 10f), slotY, slotW, slotH)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            batch.draw(sprites.crestFor(house), r.x + r.w * 0.5f - 26f, r.y + r.h - 60f, 52f, 52f)
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "P${i + 1}: ${house.lordName}",
                r.x + r.w * 0.5f, r.y + r.h - 80f,
                fontScaleFactor * UiTypography.BUTTON, Color.valueOf(house.colorHex),
                maxWidth = r.w - 16f,
            )
            if (count >= 3) {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout,
                    "Lead ${house.leadership} | Joust ${house.jousting}\nSword ${house.swordplay}",
                    r.x + r.w * 0.5f, r.y + 66f,
                    fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                    maxWidth = r.w - 16f,
                )
            } else {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout,
                    "Lead ${house.leadership}  |  Joust ${house.jousting}  |  Sword ${house.swordplay}",
                    r.x + r.w * 0.5f, r.y + 68f,
                    fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                    maxWidth = r.w - 20f,
                )
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "Tap to change House",
                r.x + r.w * 0.5f, r.y + 24f,
                fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                maxWidth = r.w - 16f,
            )
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN CAMPAIGN", startBtn.x + startBtn.w * 0.5f, startBtn.y + 27f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = startBtn.w - 18f)
        batch.end()
    }

    private fun renderRealmHud(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        selectedShireId: Int?,
        statusBanner: String?,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        val active = state.activeHouse
        val topBarH = 58f
        val topBar = HitRect(minX, maxY - topBarH, maxX - minX, topBarH)
        val pauseBtn = HitRect(maxX - 54f, maxY - 54f, 50f, 50f)
        val helpBtn = HitRect(maxX - 112f, maxY - 54f, 50f, 50f)

        val railY = minY
        val gap = 8f
        val railW = maxX - minX
        val btnW = (railW - gap * 5f) / 6f
        val railH = 52f
        val musterBtn = HitRect(minX, railY, btnW, railH)
        val tourneyBtn = HitRect(minX + (btnW + gap), railY, btnW, railH)
        val raidBtn = HitRect(minX + (btnW + gap) * 2f, railY, btnW, railH)
        val envoyBtn = HitRect(minX + (btnW + gap) * 3f, railY, btnW, railH)
        val briarBtn = HitRect(minX + (btnW + gap) * 4f, railY, btnW, railH)
        val endBtn = HitRect(minX + (btnW + gap) * 5f, railY, btnW, railH)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, topBar, GameUiPalette.SURFACE_HUD, Color.valueOf(active.id.colorHex), 12f)
        addBtn(shapes, helpBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenModal(ActiveModal.HELP), 10f)
        CrownUiIcons.drawHelpIcon(shapes, helpBtn.x + 25f, helpBtn.y + 25f, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.0f)
        addBtn(shapes, pauseBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)
        CrownUiIcons.drawPauseIcon(shapes, pauseBtn.x + 25f, pauseBtn.y + 25f, GameUiPalette.TEXT_PRIMARY, scale = 1.05f)

        val railCenterY = railY + railH * 0.5f
        val iconOffsetX = 21f
        val actionBg = if (state.actionTakenThisTurn) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED
        addBtn(shapes, musterBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.MUSTER), 10f)
        CrownUiIcons.drawCrossedSwordsIcon(shapes, musterBtn.x + iconOffsetX, railCenterY, GameUiPalette.ACCENT_PRIMARY, scale = 0.80f)
        addBtn(shapes, tourneyBtn, actionBg, GameUiPalette.ROYAL_GOLD, HudAction.OpenModal(ActiveModal.JOUST_PICKER), 10f)
        CrownUiIcons.drawLanceIcon(shapes, tourneyBtn.x + iconOffsetX, railCenterY, GameUiPalette.ROYAL_GOLD, scale = 0.82f)
        addBtn(shapes, raidBtn, actionBg, GameUiPalette.ACCENT_DANGER, HudAction.OpenModal(ActiveModal.RAID_PICKER), 10f)
        CrownUiIcons.drawDaggerIcon(shapes, raidBtn.x + iconOffsetX, railCenterY, GameUiPalette.ACCENT_DANGER, scale = 0.82f)
        addBtn(shapes, envoyBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenModal(ActiveModal.DIPLOMACY), 10f)
        CrownUiIcons.drawScrollSealIcon(shapes, envoyBtn.x + iconOffsetX, railCenterY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.ROYAL_GOLD, GameUiPalette.SURFACE_ELEVATED, scale = 0.82f)
        addBtn(shapes, briarBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.OpenModal(ActiveModal.BRIARWOOD), 10f)
        addBtn(shapes, endBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.EndTurn, 10f)
        CrownUiIcons.drawHourglassIcon(shapes, endBtn.x + iconOffsetX, railCenterY, GameUiPalette.BG_CANVAS, scale = 0.82f)

        // One-Tap Shire Inspection Card (top-right safe corner below top bar)
        val topo = RealmMapCatalog.topology(state.scale)
        var inspectMarchOrigin: Int? = null
        var inspectSiegeNeeded = false
        val inspectW = 270f
        val inspectH = 216f
        val inspectCard = if (selectedShireId != null) {
            HitRect(maxX - inspectW, maxY - topBarH - 10f - inspectH, inspectW, inspectH).also { card ->
                GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 14f)
                val sel = state.shires.getValue(selectedShireId)
                if (sel.owner != active.id && !state.actionTakenThisTurn) {
                    inspectMarchOrigin = topo.neighborsOf(selectedShireId, state.season)
                        .firstOrNull { nId ->
                            val ns = state.shires.getValue(nId)
                            ns.owner == active.id && ns.garrison.totalUnits > 1
                        }
                    if (inspectMarchOrigin != null) {
                        inspectSiegeNeeded = sel.hasKeep && sel.owner != null && state.shires.getValue(inspectMarchOrigin!!).garrison.catapults > 0
                        val cta = HitRect(card.x + 12f, card.y + 10f, card.w - 24f, 50f)
                        addBtn(
                            shapes,
                            cta,
                            if (inspectSiegeNeeded) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY,
                            GameUiPalette.TEXT_PRIMARY,
                            if (inspectSiegeNeeded) HudAction.LaunchSiege(inspectMarchOrigin!!, selectedShireId) else HudAction.ConfirmMarch(inspectMarchOrigin!!, selectedShireId),
                            10f,
                        )
                    }
                }
            }
        } else null

        if (!statusBanner.isNullOrBlank()) {
            val pillW = (maxX - minX - 180f).coerceIn(320f, 640f)
            val cx = (minX + maxX) * 0.5f
            GameUiPrimitives.drawCard(
                shapes,
                HitRect(cx - pillW * 0.5f, minY + railH + 8f, pillW, 38f),
                fill = GameUiPalette.SURFACE_HUD,
                border = GameUiPalette.ACCENT_PRIMARY,
                radius = 10f,
            )
        }
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(active.id), minX + 8f, maxY - 50f, 42f, 42f)
        val statsMaxW = (maxX - 270f) - (minX + 58f)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, active.id.lordName,
            minX + 58f, maxY - 19f, fontScaleFactor * UiTypography.BUTTON, Color.valueOf(active.id.colorHex),
            maxWidth = statsMaxW,
        )
        val shiresHeld = state.shires.values.count { it.owner == active.id }
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            "GOLD ${active.gold}g  |  FAME ${active.fame}/12  |  SHIRES $shiresHeld/${state.shires.size}  |  FAVOR ${active.favor}/3",
            minX + 58f, maxY - 43f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            maxWidth = statsMaxW,
        )
        GameUiPrimitives.drawRightText(
            batch, font, layout,
            "Y${state.turnNumber} ${state.season.displayName.uppercase()}",
            helpBtn.x - 14f, maxY - topBarH * 0.5f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD,
            maxWidth = 148f,
        )

        val railTextShift = 36f
        val railMaxW = btnW - 44f
        val railTextCenterOffset = railTextShift + (btnW - railTextShift - 8f) * 0.5f
        batch.draw(sprites.crestBriarwood, briarBtn.x + 8f, railCenterY - 13f, 26f, 26f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MUSTER", musterBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TOURNEY", tourneyBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID", raidBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ENVOY", envoyBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BRIAR (${active.favor})", briarBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "END TURN", endBtn.x + railTextCenterOffset, railCenterY, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.BG_CANVAS, maxWidth = railMaxW)

        if (inspectCard != null && selectedShireId != null) {
            val node = topo.node(selectedShireId)
            val shire = state.shires.getValue(selectedShireId)
            val padX = inspectCard.x + 14f
            val innerW = inspectCard.w - 28f
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "${node.name} (${node.terrain.label})",
                padX, inspectCard.y + inspectCard.h - 24f,
                fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD,
                maxWidth = innerW,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "Owner: ${shire.owner?.displayName ?: "Unclaimed"} | Tax ${node.baseTax}g",
                padX, inspectCard.y + inspectCard.h - 56f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                maxWidth = innerW,
            )
            val scouted = shire.owner == active.id || shire.owner == null || active.scouts >= UnitCosts.MAX_SCOUTS ||
                (active.scouts > 0 && topo.neighborsOf(selectedShireId, state.season).any { state.shires[it]?.owner == active.id })
            val gText = if (scouted) {
                "Foot ${shire.garrison.footmen} | Knt ${shire.garrison.knights} | Cat ${shire.garrison.catapults}"
            } else {
                "Garrison hidden (Hire Scout)"
            }
            GameUiPrimitives.drawLeftText(
                batch, font, layout, gText,
                padX, inspectCard.y + inspectCard.h - 88f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
                maxWidth = innerW,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, if (shire.hasKeep) "Fortified Stone Keep (+50%)" else "Open Field Shire",
                padX, inspectCard.y + inspectCard.h - 120f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                maxWidth = innerW,
            )

            if (inspectMarchOrigin != null) {
                val label = if (inspectSiegeNeeded) "SIEGE KEEP" else "MARCH HERE"
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout, label,
                    inspectCard.x + inspectCard.w * 0.5f, inspectCard.y + 35f,
                    fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS,
                    maxWidth = innerW,
                )
            } else {
                GameUiPrimitives.drawWrappedLeftText(
                    batch, font, layout, "Drag friendly army onto neighbor to march",
                    padX, inspectCard.y + 52f, innerW,
                    fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                )
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            val pillW = (maxX - minX - 180f).coerceIn(320f, 640f)
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, statusBanner,
                (minX + maxX) * 0.5f, minY + railH + 27f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_PRIMARY,
                maxWidth = pillW - 24f,
            )
        }
        batch.end()
    }

    private fun renderPrivacyCurtain(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(170f, 95f, 620f, 350f)
        val readyBtn = HitRect(310f, 122f, 340f, 58f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_PRIVACY
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, Color.valueOf(state.activeHouseId.colorHex), 18f)
        addBtn(shapes, readyBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissPrivacyCurtain)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(state.activeHouseId), 444f, 354f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAND DEVICE TO ${state.activeHouseId.displayName.uppercase()}",
            480f, 322f, fontScaleFactor * UiTypography.TITLE, Color.valueOf(state.activeHouseId.colorHex),
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "${state.activeHouseId.lordName} - Year ${state.turnNumber} ${state.season.displayName}",
            480f, 274f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "Secret treasury & garrisons concealed",
            480f, 230f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP READY TO REVEAL", 480f, readyBtn.y + 29f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = 316f)
        batch.end()
    }

    private fun renderVignetteTopBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        phase: GamePhase,
        settings: GameSettings,
        minX: Float,
        maxX: Float,
        maxY: Float,
    ) {
        val pauseBtn = HitRect(maxX - 54f, maxY - 54f, 50f, 50f)
        val assistX = maxX - 88f
        val assistW = 82f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        addBtn(shapes, pauseBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)
        CrownUiIcons.drawPauseIcon(shapes, pauseBtn.x + 25f, pauseBtn.y + 25f, GameUiPalette.TEXT_PRIMARY, scale = 1.05f)
        if (phase == GamePhase.VIGNETTE_RAID && settings.raidTapAssist) {
            val hBtn = HitRect(assistX, 204f, assistW, 50f)
            val mBtn = HitRect(assistX, 146f, assistW, 50f)
            val lBtn = HitRect(assistX, 88f, assistW, 50f)
            addBtn(shapes, hBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.RaidTapParryHigh, 10f)
            addBtn(shapes, mBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.RaidTapParryMid, 10f)
            addBtn(shapes, lBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.RaidTapParryLow, 10f)
            CrownUiIcons.drawUpChevronIcon(shapes, assistX + 16f, 229f, GameUiPalette.ACCENT_WARN, scale = 0.90f)
            CrownUiIcons.drawMidDashIcon(shapes, assistX + 16f, 171f, GameUiPalette.ACCENT_PRIMARY, scale = 0.90f)
            CrownUiIcons.drawDownChevronIcon(shapes, assistX + 16f, 113f, GameUiPalette.ACCENT_SUCCESS, scale = 0.90f)
        }
        shapes.end()

        if (phase == GamePhase.VIGNETTE_RAID && settings.raidTapAssist) {
            batch.begin()
            val labelX = assistX + 54f
            GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH", labelX, 229f, fontScaleFactor * UiTypography.BODY, maxWidth = 46f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "MID", labelX, 171f, fontScaleFactor * UiTypography.BODY, maxWidth = 46f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "LOW", labelX, 113f, fontScaleFactor * UiTypography.BODY, maxWidth = 46f)
            batch.end()
        }
    }

    private fun renderMusterModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        selectedShireId: Int?,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(110f, 82f, 740f, 376f)
        val active = state.activeHouse
        val targetShire = selectedShireId?.takeIf { state.shires[it]?.owner == active.id } ?: active.homeShireId
        val shire = state.shires.getValue(targetShire)
        val node = RealmMapCatalog.topology(state.scale).node(targetShire)

        val f1 = HitRect(140f, 286f, 218f, 62f)
        val f5 = HitRect(371f, 286f, 218f, 62f)
        val k1 = HitRect(602f, 286f, 218f, 62f)
        val c1 = HitRect(140f, 208f, 218f, 62f)
        val keepBtn = HitRect(371f, 208f, 218f, 62f)
        val scoutBtn = HitRect(602f, 208f, 218f, 62f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        addBtn(shapes, f1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(1, 0, 0))
        addBtn(shapes, f5, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(5, 0, 0))
        addBtn(shapes, k1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.Recruit(0, 1, 0))
        addBtn(shapes, c1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.Recruit(0, 0, 1))
        addBtn(shapes, keepBtn, if (shire.hasKeep) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.BuildKeep)
        addBtn(shapes, scoutBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.HireScout)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MUSTER & FORTIFY - ${node.name.uppercase()}",
            480f, 422f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = 590f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Treasury: ${active.gold}g  |  Scouts: ${active.scouts}/${UnitCosts.MAX_SCOUTS}  |  Season: ${state.season.displayName}",
            480f, 380f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = 680f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Foot (${CampaignEngine.footmanBatchCost(1, state.season)}g)", f1.x + f1.w * 0.5f, f1.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = f1.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+5 Foot (${CampaignEngine.footmanBatchCost(5, state.season)}g)", f5.x + f5.w * 0.5f, f5.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = f5.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Knight (${CampaignEngine.knightCost(state.activeEvent)}g)", k1.x + k1.w * 0.5f, k1.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = k1.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Catapult (${UnitCosts.CATAPULT}g)", c1.x + c1.w * 0.5f, c1.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = c1.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, if (shire.hasKeep) "KEEP BUILT" else "KEEP (${UnitCosts.KEEP}g)", keepBtn.x + keepBtn.w * 0.5f, keepBtn.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = keepBtn.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCOUT (${UnitCosts.SCOUT}g)", scoutBtn.x + scoutBtn.w * 0.5f, scoutBtn.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = scoutBtn.w - 16f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Garrison: ${shire.garrison.footmen} Foot, ${shire.garrison.knights} Knights, ${shire.garrison.catapults} Catapults",
            480f, 140f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 700f,
        )
        batch.end()
    }

    private fun renderDiplomacyModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val rivals = state.houses.values.filter { it.id != state.activeHouseId && !it.eliminated }
        if (rivals.none { it.id == selectedDiplomacyTarget } && rivals.isNotEmpty()) {
            selectedDiplomacyTarget = rivals.first().id
        }
        val card = HitRect(90f, 78f, 780f, 384f)
        val truceBtn = HitRect(120f, 148f, 228f, 62f)
        val tributeBtn = HitRect(366f, 148f, 228f, 62f)
        val giftBtn = HitRect(612f, 148f, 228f, 62f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        val visibleRivals = rivals.take(5)
        val tabGap = 10f
        val tabW = if (visibleRivals.isNotEmpty()) (720f - tabGap * (visibleRivals.size - 1)) / visibleRivals.size else 136f
        visibleRivals.forEachIndexed { idx, r ->
            val tab = HitRect(120f + idx * (tabW + tabGap), 324f, tabW, 56f)
            val isSel = r.id == selectedDiplomacyTarget
            addBtn(
                shapes, tab,
                if (isSel) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_HUD,
                Color.valueOf(r.id.colorHex),
                HudAction.SelectDiplomacyTarget(r.id),
                10f,
            )
        }

        addBtn(shapes, truceBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.DiplomacyTruce(selectedDiplomacyTarget))
        addBtn(shapes, tributeBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.DiplomacyTribute(selectedDiplomacyTarget))
        addBtn(shapes, giftBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.DiplomacyGift(selectedDiplomacyTarget))
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROYAL ENVOY & DIPLOMACY", 480f, 426f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 620f)
        visibleRivals.forEachIndexed { idx, r ->
            val tab = HitRect(120f + idx * (tabW + tabGap), 324f, tabW, 56f)
            val shortTab = r.id.displayName.removePrefix("House ")
            batch.draw(sprites.crestFor(r.id), tab.x + 10f, tab.y + 14f, 28f, 28f)
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, shortTab,
                tab.x + 42f + (tab.w - 50f) * 0.5f, tab.y + 28f,
                fontScaleFactor * UiTypography.BODY, Color.valueOf(r.id.colorHex),
                maxWidth = tab.w - 50f,
            )
        }
        val rel = DiplomacySystem.relationBetween(state, state.activeHouseId, selectedDiplomacyTarget)
        val tHouse = state.houses[selectedDiplomacyTarget]
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "${selectedDiplomacyTarget.lordName}  |  Relation: ${rel.relation}  |  Truce: ${rel.truceTurnsRemaining}t  |  Gold: ${tHouse?.gold ?: 0}g",
            480f, 268f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 740f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TRUCE (${DiplomacySystem.TRUCE_COST_GOLD}g)", truceBtn.x + truceBtn.w * 0.5f, truceBtn.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = truceBtn.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DEMAND TRIBUTE", tributeBtn.x + tributeBtn.w * 0.5f, tributeBtn.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = tributeBtn.w - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GIFT (${DiplomacySystem.GIFT_COST_GOLD}g)", giftBtn.x + giftBtn.w * 0.5f, giftBtn.y + 31f, fontScaleFactor * UiTypography.BUTTON, maxWidth = giftBtn.w - 16f)
        batch.end()
    }

    private fun renderBriarwoodModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(100f, 68f, 760f, 404f)
        val b1 = HitRect(130f, 304f, 700f, 76f)
        val b2 = HitRect(130f, 212f, 700f, 76f)
        val b3 = HitRect(130f, 120f, 700f, 76f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_SUCCESS, 16f)
        addModalCloseBtn(shapes, card)
        addBtn(shapes, b1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.AMBUSH))
        addBtn(shapes, b2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.VAULT_GUIDE))
        addBtn(shapes, b3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.FOREST_LEVIES))
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestBriarwood, 128f, 406f, 52f, 52f)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "KESTREL OF BRIARWOOD (Favor: ${state.activeHouse.favor}/3)",
            192f, 432f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_SUCCESS,
            maxWidth = 592f,
        )
        listOf(
            b1 to BriarwoodPower.AMBUSH,
            b2 to BriarwoodPower.VAULT_GUIDE,
            b3 to BriarwoodPower.FOREST_LEVIES,
        ).forEach { (rect, power) ->
            GameUiPrimitives.drawCenteredText(batch, font, layout, power.label.uppercase(), 480f, rect.y + 52f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ACCENT_SUCCESS, maxWidth = rect.w - 24f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, power.description, 480f, rect.y + 24f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = rect.w - 24f)
        }
        batch.end()
    }

    private fun renderJoustPickerModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val rivals = state.houses.values.filter { it.id != state.activeHouseId && !it.eliminated }
        if (rivals.none { it.id == selectedJoustRival } && rivals.isNotEmpty()) {
            selectedJoustRival = rivals.first().id
        }
        val card = HitRect(120f, 54f, 720f, 432f)
        val w1 = HitRect(156f, 294f, 648f, 58f)
        val w2 = HitRect(156f, 224f, 648f, 58f)
        val w3 = HitRect(156f, 154f, 648f, 58f)
        val closeBtn = HitRect(370f, 76f, 220f, 54f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, w1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.StartJoust(selectedJoustRival, JoustWager.FAME))
        addBtn(shapes, w2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.StartJoust(selectedJoustRival, JoustWager.GOLD))
        addBtn(shapes, w3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.StartJoust(selectedJoustRival, JoustWager.BORDER_SHIRE))
        addBtn(shapes, closeBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "GRAND JOUST VS ${selectedJoustRival.lordName.uppercase()}",
            480f, 444f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = 680f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Choose tournament wager to ride:", 480f, 394f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.FAME.label, 480f, w1.y + 29f, fontScaleFactor * UiTypography.BUTTON, maxWidth = w1.w - 24f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.GOLD.label, 480f, w2.y + 29f, fontScaleFactor * UiTypography.BUTTON, maxWidth = w2.w - 24f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.BORDER_SHIRE.label, 480f, w3.y + 29f, fontScaleFactor * UiTypography.BUTTON, maxWidth = w3.w - 24f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeBtn.y + 27f, fontScaleFactor * UiTypography.CTA)
        batch.end()
    }

    private fun renderRaidPickerModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val rivals = state.houses.values.filter { it.id != state.activeHouseId && !it.eliminated }.take(3)
        val card = HitRect(120f, 54f, 720f, 432f)
        val closeBtn = HitRect(370f, 76f, 220f, 54f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        rivals.forEachIndexed { idx, r ->
            val row = HitRect(156f, 294f - idx * 70f, 648f, 58f)
            addBtn(shapes, row, GameUiPalette.SURFACE_ELEVATED, Color.valueOf(r.id.colorHex), HudAction.StartRaid(r.id))
        }
        addBtn(shapes, closeBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NIGHT CASTLE RAID TARGET", 480f, 444f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_DANGER, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Infiltrate a rival treasury & rescue captives:", 480f, 394f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        rivals.forEachIndexed { idx, r ->
            val rowY = 294f - idx * 70f
            batch.draw(sprites.crestFor(r.id), 172f, rowY + 13f, 32f, 32f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID ${r.id.displayName.uppercase()} (${r.gold}g Treasury)", 496f, rowY + 29f, fontScaleFactor * UiTypography.BUTTON, maxWidth = 572f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeBtn.y + 27f, fontScaleFactor * UiTypography.CTA)
        batch.end()
    }

    private fun renderBattleConfirmModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        prompt: PendingBattlePrompt,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val topo = RealmMapCatalog.topology(state.scale)
        val fromName = topo.node(prompt.fromShireId).name
        val toName = topo.node(prompt.toShireId).name
        val card = HitRect(130f, 84f, 700f, 372f)
        val cancelBtn = HitRect(170f, 110f, 260f, 58f)
        val confirmBtn = HitRect(470f, 110f, 320f, 58f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, cancelBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        addBtn(shapes, confirmBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.ConfirmMarch(prompt.fromShireId, prompt.toShireId))
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MARCH: $fromName TO $toName", 480f, 408f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 660f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Odds: ${prompt.preview.oddsLabel.label} (${prompt.preview.attackScore.toInt()} vs ${prompt.preview.defenseScore.toInt()})",
            480f, 336f, fontScaleFactor * UiTypography.CTA, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 660f,
        )
        val mod = buildString {
            if (prompt.preview.keepBonusApplied) append("Keep +50%  ")
            if (prompt.preview.winterMoralePenalty) append("Winter -15%  ")
            if (prompt.preview.ambushApplied) append("Briarwood Ambush -25%")
            if (isEmpty()) append("Standard Open-Field Engagement")
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, mod, 480f, 268f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 660f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", cancelBtn.x + cancelBtn.w * 0.5f, cancelBtn.y + 29f, fontScaleFactor * UiTypography.CTA)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SOUND THE CHARGE", confirmBtn.x + confirmBtn.w * 0.5f, confirmBtn.y + 29f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = confirmBtn.w - 20f)
        batch.end()
    }

    private fun renderSimpleInfoModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        title: String,
        lines: List<String>,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(80f, 44f, 800f, 452f)
        val okBtn = HitRect(360f, 68f, 240f, 56f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)
        addBtn(shapes, okBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 454f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = card.w - 148f)
        var cursorY = 406f
        lines.take(5).forEach { line ->
            val blockH = GameUiPrimitives.drawWrappedCenteredText(
                batch, font, layout, line,
                480f, cursorY, 730f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            )
            cursorY -= blockH + 18f
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CONTINUE", 480f, okBtn.y + 28f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderHelpModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        renderSimpleInfoModal(
            batch, shapes, font,
            "HOW TO RULE ELDERMERE",
            listOf(
                "1. Tap any shire to inspect; drag friendly army to a neighbor to march.",
                "2. Hold >= 65% shires & >= 12 Fame for Royal Mandate, or conquer all Keeps.",
                "3. Seasons: Spring -15% levies, Summer +1g tax, Autumn +25% raid loot, Winter ice bridges.",
                "4. Use Grand Joust, Castle Raid, Diplomacy & Briarwood Favor to outwit Barons.",
            ),
            leftX, bottomY, worldW, worldH,
        )
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        inCampaign: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(240f, 114f, 480f, 312f)
        val resumeBtn = HitRect(276f, 276f, 408f, 58f)
        val utilCount = if (inCampaign) 3 else 2
        val utilRow = CrownUiControls.horizontalRowBounds(276f, 178f, 408f, 60f, utilCount, 15f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addBtn(shapes, resumeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeFromPause)

        val setRect = HitRect(utilRow[0].x, utilRow[0].y, utilRow[0].w, utilRow[0].h)
        val abtRect = HitRect(utilRow[1].x, utilRow[1].y, utilRow[1].w, utilRow[1].h)
        addBtn(shapes, setRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        CrownUiIcons.drawSettingsGearIcon(shapes, utilRow[0].centerX, utilRow[0].centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.15f)
        addBtn(shapes, abtRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)
        CrownUiIcons.drawInfoIcon(shapes, utilRow[1].centerX, utilRow[1].centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.15f)
        if (inCampaign) {
            val quitRect = HitRect(utilRow[2].x, utilRow[2].y, utilRow[2].w, utilRow[2].h)
            addBtn(shapes, quitRect, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.SaveAndQuitToTitle)
            CrownUiIcons.drawHomeIcon(shapes, utilRow[2].centerX, utilRow[2].centerY, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_HUD, scale = 1.15f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 480f, 386f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", 480f, resumeBtn.y + 29f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        if (inCampaign) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "Campaign auto-saved",
                480f, 144f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
                maxWidth = 420f,
            )
        }
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        settings: GameSettings,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(52f, 40f, 856f, 464f)
        val labels = listOf(
            "Music" to settings.musicEnabled,
            "Sound Effects" to settings.soundEnabled,
            "Haptics" to settings.hapticsEnabled,
            "Confirm Battles" to settings.confirmActions,
            "Fast-Forward AI" to settings.autoFastForwardAi,
            "Joust Quick-Strike" to settings.joustQuickStrike,
            "Raid Tap-Assist" to settings.raidTapAssist,
            "Reduced Motion" to settings.reducedMotion,
            "High-Contrast Map" to settings.highContrastBorders,
        )
        val resetBtn = HitRect(345f, 64f, 270f, 52f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        labels.forEachIndexed { idx, (_, on) ->
            val col = idx % 2
            val row = idx / 2
            val r = HitRect(92f + col * 394f, 376f - row * 58f, 382f, 50f)
            val rowFill = if (on) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_HUD
            addBtn(
                shapes,
                r,
                rowFill,
                if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE,
                HudAction.ToggleSetting(idx),
            )
            val iconX = r.x + 26f
            val iconY = r.y + r.h * 0.5f
            val iconColor = when (idx) {
                0, 1, 2 -> if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY
                7 -> if (on) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
                else -> GameUiPalette.TEXT_PRIMARY
            }
            when (idx) {
                0 -> CrownUiIcons.drawMusicNoteIcon(shapes, iconX, iconY, iconColor, muted = !on, scale = 0.92f)
                1 -> CrownUiIcons.drawSpeakerIcon(shapes, iconX, iconY, iconColor, muted = !on, scale = 0.92f)
                2 -> CrownUiIcons.drawHapticsIcon(shapes, iconX, iconY, iconColor, rowFill, muted = !on, scale = 0.92f)
                7 -> CrownUiIcons.drawMotionIcon(shapes, iconX, iconY, iconColor, reduced = on, scale = 0.92f)
            }
        }
        addBtn(shapes, resetBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.RequestResetSave)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", 480f, 468f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 680f)
        labels.forEachIndexed { idx, (name, on) ->
            val col = idx % 2
            val row = idx / 2
            val x = 92f + col * 394f
            val y = 376f - row * 58f + 25f
            val hasIcon = idx == 0 || idx == 1 || idx == 2 || idx == 7
            val labelX = if (hasIcon) x + 48f else x + 16f
            val labelMaxW = if (hasIcon) 252f else 286f
            GameUiPrimitives.drawLeftText(batch, font, layout, name, labelX, y, fontScaleFactor * UiTypography.BUTTON, maxWidth = labelMaxW)
            GameUiPrimitives.drawRightText(
                batch, font, layout, if (on) "ON" else "OFF",
                x + 364f, y, fontScaleFactor * UiTypography.BUTTON,
                if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY,
            )
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABANDON SAVE", resetBtn.x + resetBtn.w * 0.5f, resetBtn.y + 26f, fontScaleFactor * UiTypography.CTA, GameUiPalette.ACCENT_DANGER, maxWidth = resetBtn.w - 18f)
        batch.end()
    }

    private fun renderResetConfirmModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(160f, 114f, 640f, 312f)
        val cancelBtn = HitRect(200f, 142f, 250f, 56f)
        val confirmBtn = HitRect(510f, 142f, 250f, 56f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        addBtn(shapes, cancelBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        addBtn(shapes, confirmBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.ConfirmResetSave)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABANDON SAVED CAMPAIGN?", 480f, 370f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_DANGER, maxWidth = 600f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Active campaign progress will be cleared.", 480f, 294f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_SECONDARY, maxWidth = 600f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", cancelBtn.x + cancelBtn.w * 0.5f, cancelBtn.y + 28f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEAR SAVE", confirmBtn.x + confirmBtn.w * 0.5f, confirmBtn.y + 28f, fontScaleFactor * UiTypography.CTA, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderHallOfFameModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        entries: List<HallOfFameEntry>,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(80f, 62f, 800f, 416f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addModalCloseBtn(shapes, card)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HALL OF FAME", 480f, 440f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 640f)
        if (entries.isEmpty()) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "No coronations recorded yet. Claim Eldermere!", 480f, 256f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_SECONDARY, maxWidth = 740f)
        } else {
            entries.take(7).forEachIndexed { idx, e ->
                GameUiPrimitives.drawLeftText(
                    batch, font, layout,
                    "#${idx + 1}  ${e.houseId.lordName}  |  ${e.scale.name} (${e.difficulty.label})  |  ${e.turns}t  |  ${e.score} pts",
                    116f, 384f - idx * 44f, fontScaleFactor * UiTypography.BODY,
                    maxWidth = 728f,
                )
            }
        }
        batch.end()
    }

    private fun renderAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(120f, 64f, 720f, 412f)
        val privBtn = HitRect(156f, 118f, 304f, 56f)
        val rateBtn = HitRect(500f, 118f, 304f, 56f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 260f, 220f, 440f, 32f, 16f, GameUiPalette.SURFACE_ELEVATED)
        addModalCloseBtn(shapes, card)
        addBtn(shapes, privBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenPrivacyPolicy)
        addBtn(shapes, rateBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.RateApp)
        shapes.end()

        batch.begin()
        batch.draw(sprites.happyPuppyLogo, 446f, 390f, 68f, 68f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CROWN & LANCE", 480f, 362f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 560f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Version $appVersionName ($appVersionCode)  |  Happy Puppy Apps  |  MIT", 480f, 320f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-bit strategy & chivalry spiritual successor", 480f, 278f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Offline - Ad-free - No data collected", 480f, 236f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_SUCCESS, maxWidth = 408f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", privBtn.x + privBtn.w * 0.5f, privBtn.y + 28f, fontScaleFactor * UiTypography.BUTTON, maxWidth = privBtn.w - 20f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, rateAppSubtitle.take(24), rateBtn.x + rateBtn.w * 0.5f, rateBtn.y + 28f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = rateBtn.w - 20f)
        batch.end()
    }

    private fun renderVignetteRulesModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        title: String,
        lines: List<String>,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(90f, 62f, 780f, 416f)
        val goBtn = HitRect(350f, 88f, 260f, 58f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, goBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteRules)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 434f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 740f)
        var cursorY = 384f
        lines.take(4).forEach { line ->
            val blockH = GameUiPrimitives.drawWrappedCenteredText(
                batch, font, layout, line,
                480f, cursorY, 710f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            )
            cursorY -= blockH + 18f
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN", 480f, goBtn.y + 29f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderVignetteResultModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        banner: VignetteResultBanner,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = HitRect(130f, 96f, 700f, 348f)
        val okBtn = HitRect(330f, 124f, 300f, 58f)
        val border = if (banner.accentSuccess) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, border, 16f)
        addBtn(shapes, okBtn, border, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteResult)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, banner.title, 480f, 392f, fontScaleFactor * UiTypography.TITLE, border, maxWidth = 660f)
        GameUiPrimitives.drawWrappedCenteredText(
            batch, font, layout, banner.subtitle,
            480f, 326f, 640f,
            fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RETURN TO REALM", 480f, okBtn.y + 29f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = okBtn.w - 20f)
        batch.end()
    }

    private fun renderCoronationScreen(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        val v = state.victory ?: return
        batch.begin()
        vignetteRenderers.drawCoverBackdrop(batch, sprites.bgCoronationThrone, leftX, bottomY, worldW, worldH, 0.86f)
        batch.end()

        val card = HitRect(150f, 78f, 660f, 384f)
        val menuBtn = HitRect(340f, 108f, 280f, 58f)
        val menuText = "MAIN MENU"
        val menuScale = fontScaleFactor * UiTypography.CTA
        font.data.setScale(menuScale)
        layout.setText(font, menuText)
        val menuIconW = 24f
        val menuIconGap = 12f
        val menuGroupW = menuIconW + menuIconGap + layout.width
        val menuStartX = menuBtn.x + (menuBtn.w - menuGroupW) * 0.5f
        val menuCenterY = menuBtn.y + menuBtn.h * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 18f)
        addBtn(shapes, menuBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.BackToTitle)
        CrownUiIcons.drawHomeIcon(shapes, menuStartX + menuIconW * 0.5f, menuCenterY, GameUiPalette.BG_CANVAS, GameUiPalette.ROYAL_GOLD, scale = 0.88f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(v.winner), 444f, 370f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ALL HAIL ${v.winner.lordName.uppercase()}!", 480f, 336f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 620f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, v.reason.label, 480f, 284f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ACCENT_SUCCESS, maxWidth = 620f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Turns: ${state.turnNumber}  |  Final Score: ${v.score}", 480f, 232f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY, maxWidth = 620f)
        GameUiPrimitives.drawLeftText(batch, font, layout, menuText, menuStartX + menuIconW + menuIconGap, menuCenterY, menuScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }
}
