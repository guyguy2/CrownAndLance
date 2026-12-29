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
import com.happypuppy.crownandlance.sim.HouseState
import com.happypuppy.crownandlance.sim.JoustWager
import com.happypuppy.crownandlance.sim.MinigameKind
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.UnitCosts
import java.util.EnumMap

sealed class HudAction {
    data object ResumeCampaign : HudAction()
    data object OpenNewSoloSetup : HudAction()
    data object OpenPassPlaySetup : HudAction()
    data object OpenMinigameHub : HudAction()
    data class LaunchQuickMinigame(val kind: MinigameKind) : HudAction()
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
    data object StartArchery : HudAction()
    data class ConfirmMarch(val fromShireId: Int, val toShireId: Int) : HudAction()
    data class LaunchSiege(val fromShireId: Int, val toShireId: Int) : HudAction()
    data class LaunchBallista(val fromShireId: Int, val toShireId: Int) : HudAction()
    data class LaunchFieldBattle(val fromShireId: Int, val toShireId: Int) : HudAction()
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

    // Pre-allocated pools & caches so render() performs zero per-frame HitRect/Color/collection churn
    private val buttonRectPool = Array(MAX_BUTTONS) { HitRect() }
    private val buttonActions = arrayOfNulls<HudAction>(MAX_BUTTONS)
    private var buttonCount: Int = 0

    private val houseColors = EnumMap<HouseId, Color>(HouseId::class.java).apply {
        for (h in HouseId.entries) {
            put(h, Color.valueOf(h.colorHex))
        }
    }

    private val cardRect = HitRect()
    private val tmpRect = HitRect()
    private val closeRect = HitRect()
    private val inspectCardRect = HitRect()
    private val rivalsBuf = ArrayList<HouseState>(8)
    private val battleResultLinesBuf = ArrayList<String>(2)
    private val turnLogLinesBuf = ArrayList<String>(4)
    private val modSb = StringBuilder(96)

    // Cached safe-inset-aware layouts for Settings & Vignette top bar
    private var lastLayoutKeyLeft = Float.NaN
    private var lastLayoutKeyBottom = Float.NaN
    private var lastLayoutKeyW = Float.NaN
    private var lastLayoutKeyH = Float.NaN
    private var lastSafeL = Float.NaN
    private var lastSafeT = Float.NaN
    private var lastSafeR = Float.NaN
    private var lastSafeB = Float.NaN
    private var cachedSettingsLayout: SettingsModalLayout =
        VignetteLayoutCalculator.computeSettingsModal(0f, 0f, 960f, 540f, SafeInsets())
    private var cachedRaidLayout: RaidLayout =
        VignetteLayoutCalculator.computeRaid(0f, 0f, 960f, 540f, SafeInsets())
    private var cachedRealmMapLayout: RealmMapLayout =
        VignetteLayoutCalculator.computeRealmMap(0f, 0f, 960f, 540f, SafeInsets())

    var selectedDiplomacyTarget: HouseId = HouseId.DREADSTONE
    var selectedJoustWager: JoustWager = JoustWager.FAME
    var selectedJoustRival: HouseId = HouseId.DEVANE

    private fun houseColor(id: HouseId): Color = houseColors[id] ?: GameUiPalette.ACCENT_PRIMARY

    private fun ensureCachedLayouts(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets) {
        if (leftX != lastLayoutKeyLeft ||
            bottomY != lastLayoutKeyBottom ||
            worldW != lastLayoutKeyW ||
            worldH != lastLayoutKeyH ||
            safe.left != lastSafeL ||
            safe.top != lastSafeT ||
            safe.right != lastSafeR ||
            safe.bottom != lastSafeB
        ) {
            lastLayoutKeyLeft = leftX
            lastLayoutKeyBottom = bottomY
            lastLayoutKeyW = worldW
            lastLayoutKeyH = worldH
            lastSafeL = safe.left
            lastSafeT = safe.top
            lastSafeR = safe.right
            lastSafeB = safe.bottom
            cachedSettingsLayout = VignetteLayoutCalculator.computeSettingsModal(leftX, bottomY, worldW, worldH, safe)
            cachedRaidLayout = VignetteLayoutCalculator.computeRaid(leftX, bottomY, worldW, worldH, safe)
            cachedRealmMapLayout = VignetteLayoutCalculator.computeRealmMap(leftX, bottomY, worldW, worldH, safe)
        }
    }

    fun handleTouchDown(wx: Float, wy: Float): HudAction? {
        for (i in buttonCount - 1 downTo 0) {
            if (buttonRectPool[i].contains(wx, wy)) {
                return buttonActions[i]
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
        buttonCount = 0
        ensureCachedLayouts(leftX, bottomY, worldW, worldH, safe)

        val minX = VignetteLayoutCalculator.safeMinX(leftX, safe)
        val maxX = VignetteLayoutCalculator.safeMaxX(leftX, worldW, safe)
        val minY = VignetteLayoutCalculator.safeMinY(bottomY, safe)
        val maxY = VignetteLayoutCalculator.safeMaxY(bottomY, worldH, safe)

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
                renderRealmHud(batch, shapes, font, state, selectedShireId, statusBanner, cachedRealmMapLayout)
                if (state.pendingPrivacyCurtain && modal == ActiveModal.NONE) {
                    renderPrivacyCurtain(batch, shapes, font, state, leftX, bottomY, worldW, worldH)
                }
            }
            GamePhase.VIGNETTE_JOUST,
            GamePhase.VIGNETTE_RAID,
            GamePhase.VIGNETTE_SIEGE,
            GamePhase.VIGNETTE_BALLISTA,
            GamePhase.VIGNETTE_BATTLE,
            GamePhase.VIGNETTE_ARCHERY -> {
                renderVignetteTopBar(batch, shapes, font, phase, settings)
            }
            GamePhase.PAUSED -> {
                if (state != null && modal == ActiveModal.NONE) {
                    renderRealmHud(batch, shapes, font, state, selectedShireId, statusBanner, cachedRealmMapLayout)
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
            ActiveModal.MINIGAME_HUB -> renderMinigameHubModal(batch, shapes, font, leftX, bottomY, worldW, worldH)
            ActiveModal.BATTLE_CONFIRM -> if (state != null && pendingBattlePrompt != null) {
                renderBattleConfirmModal(batch, shapes, font, state, pendingBattlePrompt, leftX, bottomY, worldW, worldH)
            }
            ActiveModal.BATTLE_RESULT -> if (lastBattleOutcome != null) {
                battleResultLinesBuf.clear()
                battleResultLinesBuf.add(lastBattleOutcome.summary)
                battleResultLinesBuf.add("Attacker lost ${lastBattleOutcome.attackerCasualties.totalUnits} | Defender lost ${lastBattleOutcome.defenderCasualties.totalUnits}")
                renderSimpleInfoModal(
                    batch, shapes, font,
                    if (lastBattleOutcome.attackerWon) "VICTORY ON THE FIELD" else "ARMY REPULSED",
                    battleResultLinesBuf, leftX, bottomY, worldW, worldH,
                )
            }
            ActiveModal.TURN_SUMMARY -> if (state != null) {
                turnLogLinesBuf.clear()
                val log = state.turnLog
                val start = (log.size - 4).coerceAtLeast(0)
                for (i in start until log.size) turnLogLinesBuf.add(log[i])
                renderSimpleInfoModal(batch, shapes, font, "SEASON CHRONICLE", turnLogLinesBuf, leftX, bottomY, worldW, worldH)
            }
            ActiveModal.PAUSED -> renderPauseModal(batch, shapes, font, inCampaign = state != null, showHome = state != null || phase == GamePhase.PAUSED, leftX, bottomY, worldW, worldH)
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
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fill: Color,
        border: Color,
        action: HudAction,
        radius: Float = 12f,
    ) {
        val idx = buttonCount
        if (idx >= MAX_BUTTONS) return
        val rect = buttonRectPool[idx].set(x, y, w, h)
        GameUiPrimitives.drawButton(shapes, rect, fill, border, radius)
        buttonActions[idx] = action
        buttonCount = idx + 1
    }

    private fun addBtn(
        shapes: ShapeRenderer,
        bounds: ControlBounds,
        fill: Color,
        border: Color,
        action: HudAction,
        radius: Float = 12f,
    ) {
        addBtn(shapes, bounds.x, bounds.y, bounds.w, bounds.h, fill, border, action, radius)
    }

    private fun addModalCloseBtn(shapes: ShapeRenderer, card: HitRect) {
        val size = CrownUiControls.MODAL_CLOSE_SIZE
        val inset = CrownUiControls.MODAL_CLOSE_INSET
        val bx = card.x + card.w - inset - size
        val by = card.y + card.h - inset - size
        closeRect.set(bx, by, size, size)
        addBtn(shapes, bx, by, size, size, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal, 10f)
        CrownUiIcons.drawCloseIcon(shapes, bx + size * 0.5f, by + size * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 1.05f)
    }

    private fun populateLivingRivals(state: CampaignState) {
        rivalsBuf.clear()
        for (h in state.houses.values) {
            if (h.id != state.activeHouseId && !h.eliminated) {
                rivalsBuf.add(h)
            }
        }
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

        val card = cardRect.set(minX + 10f, minY + 10f, 434f, (maxY - minY - 20f).coerceAtLeast(432f))
        val btnW = card.w - 36f
        val btnX = card.x + 18f
        val ctaH = MIN_TARGET
        val utilY = card.y + 14f
        val utilGap = 14f
        val utilW = (btnW - utilGap * 2f) / 3f
        val ctaCount = if (hasSavedCampaign) 4 else 3
        val ctaStep = if (hasSavedCampaign) 68f else 74f
        val firstCtaY = if (hasSavedCampaign) {
            (card.y + card.h - 146f).coerceAtLeast(utilY + ctaH + 10f + ctaStep * (ctaCount - 1))
        } else {
            card.y + card.h - 168f
        }

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)

        var cy = firstCtaY
        if (hasSavedCampaign) {
            addBtn(shapes, btnX, cy, btnW, ctaH, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeCampaign)
            cy -= ctaStep
        }
        addBtn(
            shapes,
            btnX, cy, btnW, ctaH,
            if (hasSavedCampaign) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ROYAL_GOLD,
            GameUiPalette.TEXT_PRIMARY,
            HudAction.OpenNewSoloSetup,
        )
        cy -= ctaStep
        addBtn(shapes, btnX, cy, btnW, ctaH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.OpenMinigameHub)
        CrownUiIcons.drawBallistaIcon(shapes, btnX + 30f, cy + ctaH * 0.5f, GameUiPalette.ROYAL_GOLD, scale = 0.92f)
        cy -= ctaStep
        addBtn(shapes, btnX, cy, btnW, ctaH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenPassPlaySetup)

        // Icon-only utility row: Hall of Fame (trophy), Settings (gear), About (info)
        val u0x = btnX
        val u1x = btnX + utilW + utilGap
        val u2x = btnX + (utilW + utilGap) * 2f
        val utilCy = utilY + ctaH * 0.5f
        addBtn(shapes, u0x, utilY, utilW, ctaH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.OpenHallOfFame)
        addBtn(shapes, u1x, utilY, utilW, ctaH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        addBtn(shapes, u2x, utilY, utilW, ctaH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)

        CrownUiIcons.drawTrophyIcon(shapes, u0x + utilW * 0.5f, utilCy, GameUiPalette.ROYAL_GOLD, GameUiPalette.SURFACE_ELEVATED, scale = 1.15f)
        CrownUiIcons.drawSettingsGearIcon(shapes, u1x + utilW * 0.5f, utilCy, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.15f)
        CrownUiIcons.drawInfoIcon(shapes, u2x + utilW * 0.5f, utilCy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.15f)

        val rx = maxX - 196f
        GameUiPrimitives.drawRoundedRectFilled(shapes, rx - 180f, minY + 38f, 360f, 36f, 10f, GameUiPalette.MAP_PILL_BG)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CROWN & LANCE",
            card.x + card.w * 0.5f, card.y + card.h - 36f,
            fontScaleFactor * UiTypography.HERO, GameUiPalette.ROYAL_GOLD,
            maxWidth = card.w - 28f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "6 Medieval Action Minigames & Conquest",
            card.x + card.w * 0.5f, card.y + card.h - 68f,
            fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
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
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MINIGAMES (QUICK PLAY)",
            btnX + 46f + (btnW - 56f) * 0.5f, ty, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = btnW - 56f,
        )
        ty -= ctaStep
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PASS & PLAY (2-4P)", btnX + btnW * 0.5f, ty, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY, maxWidth = btnW - 20f)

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

        val card = cardRect.set(minX + 8f, minY + 8f, maxX - minX - 16f, maxY - minY - 16f)
        val topRowH = MIN_TARGET
        val topRowY = card.y + card.h - 54f - topRowH
        val colW = (card.w - 64f) / 3f
        val scaleX = card.x + 20f
        val diffX = card.x + 32f + colW
        val playersX = card.x + 44f + colW * 2f

        val bottomBtnY = card.y + 14f
        val bottomBtnH = MIN_TARGET
        val count = passPlayCount.coerceIn(1, 4)
        val slotY = bottomBtnY + bottomBtnH + 14f
        val slotH = (topRowY - slotY - 14f).coerceAtLeast(136f)
        val slotW = (card.w - 40f - (count - 1) * 10f) / count

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        addBtn(shapes, scaleX, topRowY, colW, topRowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.ToggleScale)
        addBtn(shapes, diffX, topRowY, colW, topRowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.CycleDifficulty)
        addBtn(shapes, playersX, topRowY, colW, topRowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.CyclePlayerCount)

        for (i in 0 until count) {
            val sx = card.x + 20f + i * (slotW + 10f)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            addBtn(shapes, sx, slotY, slotW, slotH, GameUiPalette.SURFACE_ELEVATED, houseColor(house), HudAction.CycleSlotHouse(i), 14f)
        }

        val backX = card.x + 20f
        val startW = 260f
        val startX = card.x + card.w - startW - 20f
        addBtn(shapes, backX, bottomBtnY, MIN_TARGET, bottomBtnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.BackToTitle)
        CrownUiIcons.drawBackArrowIcon(shapes, backX + MIN_TARGET * 0.5f, bottomBtnY + bottomBtnH * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 1.12f)
        addBtn(shapes, startX, bottomBtnY, startW, bottomBtnH, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.StartConfiguredCampaign)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN SETUP", card.x + card.w * 0.5f, card.y + card.h - 28f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, config.scale.label, scaleX + colW * 0.5f, topRowY + topRowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = colW - 16f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Difficulty: ${config.difficulty.label}", diffX + colW * 0.5f, topRowY + topRowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = colW - 16f)
        val modeStr = if (passPlayCount <= 1) "Solo (1P vs AI)" else "Pass & Play: ${passPlayCount}P"
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeStr, playersX + colW * 0.5f, topRowY + topRowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = colW - 16f)

        for (i in 0 until count) {
            val sx = card.x + 20f + i * (slotW + 10f)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            batch.draw(sprites.crestFor(house), sx + slotW * 0.5f - 24f, slotY + slotH - 54f, 48f, 48f)
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "P${i + 1}: ${house.lordName}",
                sx + slotW * 0.5f, slotY + slotH - 72f,
                fontScaleFactor * UiTypography.BUTTON, houseColor(house),
                maxWidth = slotW - 16f,
            )
            if (count >= 3) {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout,
                    "Lead ${house.leadership} | Joust ${house.jousting}\nSword ${house.swordplay}",
                    sx + slotW * 0.5f, slotY + 56f,
                    fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                    maxWidth = slotW - 16f,
                )
            } else {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout,
                    "Lead ${house.leadership}  |  Joust ${house.jousting}  |  Sword ${house.swordplay}",
                    sx + slotW * 0.5f, slotY + 58f,
                    fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                    maxWidth = slotW - 20f,
                )
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "Tap to change House",
                sx + slotW * 0.5f, slotY + 20f,
                fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                maxWidth = slotW - 16f,
            )
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN CAMPAIGN", startX + startW * 0.5f, bottomBtnY + bottomBtnH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = startW - 18f)
        batch.end()
    }

    private fun renderRealmHud(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        selectedShireId: Int?,
        statusBanner: String?,
        ml: RealmMapLayout,
    ) {
        val active = state.activeHouse
        val topo = RealmMapCatalog.topology(state.scale)
        var inspectMarchOrigin: Int? = null
        var attackMinigame: MinigameKind? = null

        if (selectedShireId != null) {
            val sel = state.shires.getValue(selectedShireId)
            if (sel.owner != active.id && !state.actionTakenThisTurn) {
                for (edge in topo.edges) {
                    if (edge.kind == com.happypuppy.crownandlance.sim.EdgeKind.WINTER_ICE && state.season != com.happypuppy.crownandlance.sim.Season.WINTER) continue
                    val nId = when {
                        edge.a == selectedShireId -> edge.b
                        edge.b == selectedShireId -> edge.a
                        else -> -1
                    }
                    if (nId >= 0) {
                        val ns = state.shires.getValue(nId)
                        if (ns.owner == active.id && ns.garrison.totalUnits > 1) {
                            inspectMarchOrigin = nId
                            attackMinigame = CampaignEngine.attackMinigameFor(state, nId, selectedShireId)
                            break
                        }
                    }
                }
            }
        }

        val showInspectCard = selectedShireId != null || ml.isDualSide

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // 1. Lord & Realm Header Card (Top-Left card in Dual-Side, Slim Top Bar in Compact)
        cardRect.set(ml.headerCard)
        GameUiPrimitives.drawCard(shapes, cardRect, GameUiPalette.SURFACE_HUD, houseColor(active.id), 12f)
        if (ml.isDualSide) {
            shapes.color = GameUiPalette.BORDER_SUBTLE
            shapes.rect(cardRect.x + 10f, cardRect.y + cardRect.h - 62f, cardRect.w - 20f, 1.5f)
        }

        // 2. Right Action Dock: Top Utility Icons (HELP, PAUSE) + 5 Vertical Turn Actions
        addBtn(shapes, ml.helpBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenModal(ActiveModal.HELP), 10f)
        CrownUiIcons.drawHelpIcon(shapes, ml.helpBtn.centerX, ml.helpBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.08f)
        addBtn(shapes, ml.pauseBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)
        CrownUiIcons.drawPauseIcon(shapes, ml.pauseBtn.centerX, ml.pauseBtn.centerY, GameUiPalette.TEXT_PRIMARY, scale = 1.12f)

        val iconOffsetX = 24f
        val actionBg = if (state.actionTakenThisTurn) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED
        addBtn(shapes, ml.musterBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.MUSTER), 10f)
        CrownUiIcons.drawCrossedSwordsIcon(shapes, ml.musterBtn.x + iconOffsetX, ml.musterBtn.centerY, GameUiPalette.ACCENT_PRIMARY, scale = 0.86f)
        addBtn(shapes, ml.joustBtn, actionBg, GameUiPalette.ROYAL_GOLD, HudAction.OpenModal(ActiveModal.JOUST_PICKER), 10f)
        CrownUiIcons.drawLanceIcon(shapes, ml.joustBtn.x + iconOffsetX, ml.joustBtn.centerY, GameUiPalette.ROYAL_GOLD, scale = 0.88f)
        addBtn(shapes, ml.raidBtn, actionBg, GameUiPalette.ACCENT_DANGER, HudAction.OpenModal(ActiveModal.RAID_PICKER), 10f)
        CrownUiIcons.drawDaggerIcon(shapes, ml.raidBtn.x + iconOffsetX, ml.raidBtn.centerY, GameUiPalette.ACCENT_DANGER, scale = 0.88f)
        addBtn(shapes, ml.archeryBtn, actionBg, GameUiPalette.ACCENT_SUCCESS, HudAction.StartArchery, 10f)
        CrownUiIcons.drawLongbowIcon(shapes, ml.archeryBtn.x + iconOffsetX, ml.archeryBtn.centerY, GameUiPalette.ACCENT_SUCCESS, scale = 0.88f)
        addBtn(shapes, ml.endTurnBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.EndTurn, 10f)
        CrownUiIcons.drawHourglassIcon(shapes, ml.endTurnBtn.x + iconOffsetX, ml.endTurnBtn.centerY, GameUiPalette.BG_CANVAS, scale = 0.88f)

        // 3. Selected Shire Inspector Card (Bottom-Left dock in Dual-Side, Single Bottom Strip in Compact)
        if (showInspectCard) {
            inspectCardRect.set(ml.inspectCard)
            val sel = selectedShireId?.let { state.shires.getValue(it) }
            val border = if (sel?.owner != null) houseColor(sel.owner) else GameUiPalette.ACCENT_PRIMARY
            GameUiPrimitives.drawCard(shapes, inspectCardRect, GameUiPalette.SURFACE_HUD, border, 12f)
            if (ml.isDualSide && sel != null) {
                shapes.color = GameUiPalette.BORDER_SUBTLE
                shapes.rect(inspectCardRect.x + 10f, inspectCardRect.y + inspectCardRect.h - 60f, inspectCardRect.w - 20f, 1.5f)
            }

            if (selectedShireId != null && sel != null) {
                val cta = ml.inspectCtaBtn
                if (inspectMarchOrigin != null && attackMinigame != null) {
                    val (ctaFill, ctaAction) = when (attackMinigame) {
                        MinigameKind.SIEGE -> GameUiPalette.ROYAL_GOLD to HudAction.LaunchSiege(inspectMarchOrigin!!, selectedShireId)
                        MinigameKind.BALLISTA -> GameUiPalette.ACCENT_PRIMARY to HudAction.LaunchBallista(inspectMarchOrigin!!, selectedShireId)
                        else -> GameUiPalette.ACCENT_SUCCESS to HudAction.LaunchFieldBattle(inspectMarchOrigin!!, selectedShireId)
                    }
                    addBtn(shapes, cta, ctaFill, GameUiPalette.TEXT_PRIMARY, ctaAction, 10f)
                    when (attackMinigame) {
                        MinigameKind.SIEGE -> CrownUiIcons.drawCatapultFireIcon(shapes, cta.x + 22f, cta.centerY, GameUiPalette.BG_CANVAS, ctaFill, scale = 0.82f)
                        MinigameKind.BALLISTA -> CrownUiIcons.drawBallistaIcon(shapes, cta.x + 22f, cta.centerY, GameUiPalette.BG_CANVAS, scale = 0.84f)
                        else -> CrownUiIcons.drawMarchBannerIcon(shapes, cta.x + 22f, cta.centerY, GameUiPalette.BG_CANVAS, scale = 0.84f)
                    }
                } else if (sel.owner == active.id) {
                    addBtn(shapes, cta, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.MUSTER), 10f)
                    CrownUiIcons.drawCrossedSwordsIcon(shapes, cta.x + 22f, cta.centerY, GameUiPalette.ACCENT_PRIMARY, scale = 0.78f)
                }
            }
        }

        // 4. Floating Status Toast Banner (centered over mapArea)
        if (!statusBanner.isNullOrBlank()) {
            tmpRect.set(ml.statusBanner)
            GameUiPrimitives.drawCard(
                shapes,
                tmpRect,
                fill = GameUiPalette.SURFACE_HUD,
                border = GameUiPalette.ROYAL_GOLD,
                radius = 10f,
            )
        }
        shapes.end()

        batch.begin()
        var shiresHeld = 0
        for (s in state.shires.values) {
            if (s.owner == active.id) shiresHeld++
        }
        val netIncome = CampaignEngine.computeHouseTurnIncome(state, active.id)
        val seasonStr = "Y${state.turnNumber} ${state.season.displayName.uppercase()}"

        // Header text + crest
        val hc = ml.headerCard
        if (ml.isDualSide) {
            batch.draw(sprites.crestFor(active.id), hc.x + 10f, hc.top - 52f, 42f, 42f)
            val nameMaxW = hc.w - 68f
            GameUiPrimitives.drawLeftText(
                batch, font, layout, active.id.lordName,
                hc.x + 58f, hc.top - 22f, fontScaleFactor * UiTypography.BODY, houseColor(active.id),
                maxWidth = nameMaxW,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, seasonStr,
                hc.x + 58f, hc.top - 43f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD,
                maxWidth = nameMaxW,
            )
            val statMaxW = hc.w - 22f
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "GOLD ${active.gold}g (+${netIncome}/t)",
                hc.x + 11f, hc.y + 44f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                maxWidth = statMaxW,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "SHIRES $shiresHeld/${state.shires.size}  |  FAME ${active.fame}/12",
                hc.x + 11f, hc.y + 19f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                maxWidth = statMaxW,
            )
        } else {
            val crestSize = 38f
            batch.draw(sprites.crestFor(active.id), hc.x + 8f, hc.y + (hc.h - crestSize) * 0.5f, crestSize, crestSize)
            val statsMaxW = (hc.right - 150f) - (hc.x + 52f)
            GameUiPrimitives.drawLeftText(
                batch, font, layout, active.id.lordName,
                hc.x + 52f, hc.top - 16f, fontScaleFactor * UiTypography.BODY, houseColor(active.id),
                maxWidth = statsMaxW,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout,
                "GOLD ${active.gold}g (+${netIncome}/t)  |  SHIRES $shiresHeld/${state.shires.size}  |  FAME ${active.fame}/12",
                hc.x + 52f, hc.y + 16f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_PRIMARY,
                maxWidth = statsMaxW,
            )
            GameUiPrimitives.drawRightText(
                batch, font, layout, seasonStr,
                hc.right - 12f, hc.centerY, fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD,
                maxWidth = 136f,
            )
        }

        // Right Action Dock labels
        val railTextShift = 38f
        val railMaxW = ml.musterBtn.w - 46f
        val railTextCenterX = ml.musterBtn.x + railTextShift + (ml.musterBtn.w - railTextShift - 8f) * 0.5f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MUSTER", railTextCenterX, ml.musterBtn.centerY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "JOUST", railTextCenterX, ml.joustBtn.centerY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID", railTextCenterX, ml.raidBtn.centerY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ARCHERY", railTextCenterX, ml.archeryBtn.centerY, fontScaleFactor * UiTypography.BUTTON, maxWidth = railMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "END TURN", railTextCenterX, ml.endTurnBtn.centerY, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.BG_CANVAS, maxWidth = railMaxW)

        // Selected Shire Inspector text
        if (showInspectCard) {
            val ic = ml.inspectCard
            if (selectedShireId != null) {
                val node = topo.node(selectedShireId)
                val shire = state.shires.getValue(selectedShireId)
                val ownerTxt = shire.owner?.displayName?.removePrefix("House ") ?: "Unclaimed"
                val keepTxt = if (shire.hasKeep) " | Keep" else ""
                val cta = ml.inspectCtaBtn

                if (ml.isDualSide) {
                    val infoX = ic.x + 12f
                    val infoMaxW = ic.w - 24f
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, node.name,
                        infoX, ic.top - 21f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD,
                        maxWidth = infoMaxW,
                    )
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, "$ownerTxt$keepTxt",
                        infoX, ic.top - 43f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                        maxWidth = infoMaxW,
                    )
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, "Army: ${shire.garrison.totalUnits}  |  Tax +${node.baseTax}g",
                        infoX, ic.top - 78f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                        maxWidth = infoMaxW,
                    )
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout,
                        "${shire.garrison.footmen}F  ${shire.garrison.knights}K  ${shire.garrison.catapults}C",
                        infoX, ic.top - 100f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                        maxWidth = infoMaxW,
                    )
                    val hintText = when {
                        shire.owner == active.id && !state.actionTakenThisTurn -> "Tap glowing neighbor to attack!"
                        inspectMarchOrigin != null && attackMinigame != null -> "Adjacent enemy - ready to strike!"
                        else -> "Select your shire to march"
                    }
                    val hintColor = if (shire.owner == active.id && !state.actionTakenThisTurn) {
                        GameUiPalette.ACCENT_PRIMARY
                    } else {
                        GameUiPalette.TEXT_SECONDARY
                    }
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, hintText,
                        infoX, ic.top - 122f, fontScaleFactor * UiTypography.MAP_DENSE, hintColor,
                        maxWidth = infoMaxW,
                    )

                    if (inspectMarchOrigin != null && attackMinigame != null) {
                        val label = when (attackMinigame) {
                            MinigameKind.SIEGE -> "SIEGE KEEP"
                            MinigameKind.BALLISTA -> "BALLISTA DEFENSE"
                            else -> "FIELD BATTLE"
                        }
                        GameUiPrimitives.drawCenteredText(
                            batch, font, layout, label,
                            cta.x + 40f + (cta.w - 48f) * 0.5f, cta.centerY,
                            fontScaleFactor * UiTypography.BODY, GameUiPalette.BG_CANVAS,
                            maxWidth = cta.w - 48f,
                        )
                    } else if (shire.owner == active.id) {
                        GameUiPrimitives.drawCenteredText(
                            batch, font, layout, "RECRUIT HERE",
                            cta.x + 40f + (cta.w - 48f) * 0.5f, cta.centerY,
                            fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                            maxWidth = cta.w - 48f,
                        )
                    } else {
                        GameUiPrimitives.drawCenteredText(
                            batch, font, layout, "Move adjacent to attack",
                            cta.centerX, cta.centerY,
                            fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                            maxWidth = infoMaxW,
                        )
                    }
                } else {
                    val infoX = ic.x + 12f
                    val infoMaxW = (cta.x - 12f - infoX).coerceAtLeast(160f)
                    val fullKeepTxt = if (shire.hasKeep) " | Stone Keep" else ""
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, "${node.name} ($ownerTxt$fullKeepTxt)",
                        infoX, ic.top - 17f,
                        fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD,
                        maxWidth = infoMaxW,
                    )
                    val detailLine = if (shire.owner == active.id && !state.actionTakenThisTurn) {
                        "Army: ${shire.garrison.totalUnits} (${shire.garrison.footmen}F ${shire.garrison.knights}K ${shire.garrison.catapults}C) - Tap glowing neighbor to attack!"
                    } else {
                        "Army: ${shire.garrison.totalUnits} (${shire.garrison.footmen}F ${shire.garrison.knights}K ${shire.garrison.catapults}C) | Tax +${node.baseTax}g"
                    }
                    GameUiPrimitives.drawLeftText(
                        batch, font, layout, detailLine,
                        infoX, ic.y + 15f,
                        fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_PRIMARY,
                        maxWidth = infoMaxW,
                    )

                    if (inspectMarchOrigin != null && attackMinigame != null) {
                        val label = when (attackMinigame) {
                            MinigameKind.SIEGE -> "SIEGE KEEP"
                            MinigameKind.BALLISTA -> "BALLISTA DEFENSE"
                            else -> "FIELD BATTLE"
                        }
                        GameUiPrimitives.drawCenteredText(
                            batch, font, layout, label,
                            cta.x + 38f + (cta.w - 44f) * 0.5f, cta.centerY,
                            fontScaleFactor * UiTypography.BODY, GameUiPalette.BG_CANVAS,
                            maxWidth = cta.w - 44f,
                        )
                    } else if (shire.owner == active.id) {
                        GameUiPrimitives.drawCenteredText(
                            batch, font, layout, "RECRUIT HERE",
                            cta.x + 38f + (cta.w - 44f) * 0.5f, cta.centerY,
                            fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
                            maxWidth = cta.w - 44f,
                        )
                    }
                }
            } else if (ml.isDualSide) {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout, "SELECT A SHIRE",
                    ic.centerX, ic.centerY + 18f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD,
                    maxWidth = ic.w - 24f,
                )
                GameUiPrimitives.drawWrappedCenteredText(
                    batch, font, layout, "Tap a shire to inspect or drag to march.",
                    ic.centerX, ic.centerY - 4f, ic.w - 24f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                )
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            val sb = ml.statusBanner
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, statusBanner,
                sb.centerX, sb.centerY,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD,
                maxWidth = sb.w - 24f,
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
        val card = cardRect.set(170f, 92f, 620f, 356f)
        val readyX = 310f
        val readyY = 118f
        val readyW = 340f
        val readyH = MIN_TARGET
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_PRIVACY
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, houseColor(state.activeHouseId), 18f)
        addBtn(shapes, readyX, readyY, readyW, readyH, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissPrivacyCurtain)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(state.activeHouseId), 444f, 358f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAND DEVICE TO ${state.activeHouseId.displayName.uppercase()}",
            480f, 326f, fontScaleFactor * UiTypography.TITLE, houseColor(state.activeHouseId),
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "${state.activeHouseId.lordName} - Year ${state.turnNumber} ${state.season.displayName}",
            480f, 278f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "Secret treasury & garrisons concealed",
            480f, 232f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = 580f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP READY TO REVEAL", 480f, readyY + readyH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = 316f)
        batch.end()
    }

    private fun renderVignetteTopBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        phase: GamePhase,
        settings: GameSettings,
    ) {
        val rl = cachedRaidLayout
        val pause = rl.pause
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        addBtn(shapes, pause, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)
        CrownUiIcons.drawPauseIcon(shapes, pause.centerX, pause.centerY, GameUiPalette.TEXT_PRIMARY, scale = 1.12f)
        if (phase == GamePhase.VIGNETTE_RAID && settings.raidTapAssist) {
            val hBtn = rl.tapHigh
            val mBtn = rl.tapMid
            val lBtn = rl.tapLow
            addBtn(shapes, hBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.RaidTapParryHigh, 10f)
            addBtn(shapes, mBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.RaidTapParryMid, 10f)
            addBtn(shapes, lBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.RaidTapParryLow, 10f)
            CrownUiIcons.drawUpChevronIcon(shapes, hBtn.centerX, hBtn.centerY, GameUiPalette.ACCENT_WARN, scale = 1.25f)
            CrownUiIcons.drawMidDashIcon(shapes, mBtn.centerX, mBtn.centerY, GameUiPalette.ACCENT_PRIMARY, scale = 1.25f)
            CrownUiIcons.drawDownChevronIcon(shapes, lBtn.centerX, lBtn.centerY, GameUiPalette.ACCENT_SUCCESS, scale = 1.25f)
        }
        shapes.end()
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
        val card = cardRect.set(110f, 70f, 740f, 400f)
        val active = state.activeHouse
        val targetShire = selectedShireId?.takeIf { state.shires[it]?.owner == active.id } ?: active.homeShireId
        val shire = state.shires.getValue(targetShire)
        val node = RealmMapCatalog.topology(state.scale).node(targetShire)

        val btnW = 218f
        val btnH = MIN_TARGET
        val row1Y = 278f
        val row2Y = 198f
        val c0 = 140f
        val c1 = 371f
        val c2 = 602f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        val keepFill = if (shire.hasKeep) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED
        val keepIconColor = if (shire.hasKeep) GameUiPalette.TEXT_SECONDARY else GameUiPalette.ACCENT_SUCCESS
        val r1Cy = row1Y + btnH * 0.5f
        val r2Cy = row2Y + btnH * 0.5f
        val iconOff = 24f

        addBtn(shapes, c0, row1Y, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(1, 0, 0))
        CrownUiIcons.drawSpearIcon(shapes, c0 + iconOff, r1Cy, GameUiPalette.TEXT_PRIMARY, scale = 0.86f)
        addBtn(shapes, c1, row1Y, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(5, 0, 0))
        CrownUiIcons.drawSquadSpearsIcon(shapes, c1 + iconOff, r1Cy, GameUiPalette.TEXT_PRIMARY, scale = 0.86f)
        addBtn(shapes, c2, row1Y, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.Recruit(0, 1, 0))
        CrownUiIcons.drawKnightHelmIcon(shapes, c2 + iconOff, r1Cy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.86f)
        addBtn(shapes, c0, row2Y, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.Recruit(0, 0, 1))
        CrownUiIcons.drawCatapultIcon(shapes, c0 + iconOff, r2Cy, GameUiPalette.ROYAL_GOLD, scale = 0.86f)
        addBtn(shapes, c1, row2Y, btnW, btnH, keepFill, GameUiPalette.ACCENT_SUCCESS, HudAction.BuildKeep)
        CrownUiIcons.drawCastleKeepIcon(shapes, c1 + iconOff, r2Cy, keepIconColor, keepFill, scale = 0.86f)
        addBtn(shapes, c2, row2Y, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.HireScout)
        CrownUiIcons.drawSpyglassIcon(shapes, c2 + iconOff, r2Cy, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_ELEVATED, scale = 0.86f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MUSTER & FORTIFY - ${node.name.uppercase()}",
            480f, 428f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = card.w - 164f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Treasury: ${active.gold}g  |  Scouts: ${active.scouts}/${UnitCosts.MAX_SCOUTS}  |  Season: ${state.season.displayName}",
            480f, 376f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = 680f,
        )
        val musterTextOffset = 42f + (btnW - 50f) * 0.5f
        val musterTextMaxW = btnW - 50f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Foot (${CampaignEngine.footmanBatchCost(1, state.season)}g)", c0 + musterTextOffset, r1Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+5 Foot (${CampaignEngine.footmanBatchCost(5, state.season)}g)", c1 + musterTextOffset, r1Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Knight (${CampaignEngine.knightCost(state.activeEvent)}g)", c2 + musterTextOffset, r1Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Catapult (${UnitCosts.CATAPULT}g)", c0 + musterTextOffset, r2Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, if (shire.hasKeep) "KEEP BUILT" else "KEEP (${UnitCosts.KEEP}g)", c1 + musterTextOffset, r2Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCOUT (${UnitCosts.SCOUT}g)", c2 + musterTextOffset, r2Cy, fontScaleFactor * UiTypography.BUTTON, maxWidth = musterTextMaxW)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Garrison: ${shire.garrison.footmen} Foot, ${shire.garrison.knights} Knights, ${shire.garrison.catapults} Catapults",
            480f, 130f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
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
        populateLivingRivals(state)
        var targetValid = false
        for (i in 0 until rivalsBuf.size) {
            if (rivalsBuf[i].id == selectedDiplomacyTarget) {
                targetValid = true
                break
            }
        }
        if (!targetValid && rivalsBuf.isNotEmpty()) {
            selectedDiplomacyTarget = rivalsBuf[0].id
        }

        val card = cardRect.set(90f, 64f, 780f, 412f)
        val btnW = 228f
        val btnH = MIN_TARGET
        val actionY = 144f

        val visibleCount = rivalsBuf.size.coerceAtMost(5)
        val tabGap = 10f
        val tabW = if (visibleCount > 0) (720f - tabGap * (visibleCount - 1)) / visibleCount else 136f
        val tabY = 320f
        val tabH = MIN_TARGET

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        for (idx in 0 until visibleCount) {
            val r = rivalsBuf[idx]
            val isSel = r.id == selectedDiplomacyTarget
            addBtn(
                shapes,
                120f + idx * (tabW + tabGap), tabY, tabW, tabH,
                if (isSel) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_HUD,
                houseColor(r.id),
                HudAction.SelectDiplomacyTarget(r.id),
                10f,
            )
        }

        val actCy = actionY + btnH * 0.5f
        val actIconOff = 26f
        addBtn(shapes, 120f, actionY, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.DiplomacyTruce(selectedDiplomacyTarget))
        CrownUiIcons.drawTruceSealIcon(shapes, 120f + actIconOff, actCy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.88f)
        addBtn(shapes, 366f, actionY, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.DiplomacyTribute(selectedDiplomacyTarget))
        CrownUiIcons.drawTributeIcon(shapes, 366f + actIconOff, actCy, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_ELEVATED, scale = 0.88f)
        addBtn(shapes, 612f, actionY, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.DiplomacyGift(selectedDiplomacyTarget))
        CrownUiIcons.drawCoinIcon(shapes, 612f + actIconOff, actCy, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.SURFACE_ELEVATED, scale = 0.88f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROYAL ENVOY & DIPLOMACY", 480f, 434f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = card.w - 164f)
        for (idx in 0 until visibleCount) {
            val r = rivalsBuf[idx]
            val tx = 120f + idx * (tabW + tabGap)
            val shortTab = r.id.displayName.removePrefix("House ")
            batch.draw(sprites.crestFor(r.id), tx + 10f, tabY + (tabH - 28f) * 0.5f, 28f, 28f)
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, shortTab,
                tx + 42f + (tabW - 50f) * 0.5f, tabY + tabH * 0.5f,
                fontScaleFactor * UiTypography.BODY, houseColor(r.id),
                maxWidth = tabW - 50f,
            )
        }
        val rel = DiplomacySystem.relationBetween(state, state.activeHouseId, selectedDiplomacyTarget)
        val tHouse = state.houses[selectedDiplomacyTarget]
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "${selectedDiplomacyTarget.lordName}  |  Relation: ${rel.relation}  |  Truce: ${rel.truceTurnsRemaining}t  |  Gold: ${tHouse?.gold ?: 0}g",
            480f, 264f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 740f,
        )
        val dipTextOffset = 44f + (btnW - 52f) * 0.5f
        val dipTextMaxW = btnW - 52f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TRUCE (${DiplomacySystem.TRUCE_COST_GOLD}g)", 120f + dipTextOffset, actCy, fontScaleFactor * UiTypography.BUTTON, maxWidth = dipTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DEMAND TRIBUTE", 366f + dipTextOffset, actCy, fontScaleFactor * UiTypography.BUTTON, maxWidth = dipTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GIFT (${DiplomacySystem.GIFT_COST_GOLD}g)", 612f + dipTextOffset, actCy, fontScaleFactor * UiTypography.BUTTON, maxWidth = dipTextMaxW)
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
        val card = cardRect.set(100f, 64f, 760f, 412f)
        val rowX = 130f
        val rowW = 700f
        val rowH = 76f
        val y0 = 304f
        val y1 = 212f
        val y2 = 120f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_SUCCESS, 16f)
        addModalCloseBtn(shapes, card)
        val briarIconX = rowX + 34f
        addBtn(shapes, rowX, y0, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.AMBUSH))
        CrownUiIcons.drawDaggerIcon(shapes, briarIconX, y0 + rowH * 0.5f, GameUiPalette.ACCENT_DANGER, scale = 1.04f)
        addBtn(shapes, rowX, y1, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.VAULT_GUIDE))
        CrownUiIcons.drawKeyIcon(shapes, briarIconX, y1 + rowH * 0.5f, GameUiPalette.ROYAL_GOLD, GameUiPalette.SURFACE_ELEVATED, scale = 1.04f)
        addBtn(shapes, rowX, y2, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.FOREST_LEVIES))
        CrownUiIcons.drawLongbowIcon(shapes, briarIconX, y2 + rowH * 0.5f, GameUiPalette.ACCENT_SUCCESS, scale = 1.04f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestBriarwood, 128f, 408f, 52f, 52f)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "KESTREL OF BRIARWOOD (Favor: ${state.activeHouse.favor}/3)",
            192f, 434f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_SUCCESS,
            maxWidth = 580f,
        )
        val briarTextCx = rowX + 64f + (rowW - 80f) * 0.5f
        val briarTextMaxW = rowW - 80f
        for (i in 0 until BRIARWOOD_POWERS.size) {
            val power = BRIARWOOD_POWERS[i]
            val ry = when (i) {
                0 -> y0
                1 -> y1
                else -> y2
            }
            GameUiPrimitives.drawCenteredText(batch, font, layout, power.label.uppercase(), briarTextCx, ry + 52f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ACCENT_SUCCESS, maxWidth = briarTextMaxW)
            GameUiPrimitives.drawCenteredText(batch, font, layout, power.description, briarTextCx, ry + 24f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = briarTextMaxW)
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
        populateLivingRivals(state)
        var rivalValid = false
        for (i in 0 until rivalsBuf.size) {
            if (rivalsBuf[i].id == selectedJoustRival) {
                rivalValid = true
                break
            }
        }
        if (!rivalValid && rivalsBuf.isNotEmpty()) {
            selectedJoustRival = rivalsBuf[0].id
        }
        val card = cardRect.set(120f, 44f, 720f, 452f)
        val rowX = 156f
        val rowW = 648f
        val rowH = MIN_TARGET
        val w1Y = 312f
        val w2Y = 238f
        val w3Y = 164f
        val closeX = 370f
        val closeY = 66f
        val closeW = 220f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        val joustIconX = rowX + 32f
        addBtn(shapes, rowX, w1Y, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.StartJoust(selectedJoustRival, JoustWager.FAME))
        CrownUiIcons.drawTrophyIcon(shapes, joustIconX, w1Y + rowH * 0.5f, GameUiPalette.ROYAL_GOLD, GameUiPalette.SURFACE_ELEVATED, scale = 0.94f)
        addBtn(shapes, rowX, w2Y, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.StartJoust(selectedJoustRival, JoustWager.GOLD))
        CrownUiIcons.drawCoinIcon(shapes, joustIconX, w2Y + rowH * 0.5f, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_ELEVATED, scale = 0.94f)
        addBtn(shapes, rowX, w3Y, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.StartJoust(selectedJoustRival, JoustWager.BORDER_SHIRE))
        CrownUiIcons.drawMarchBannerIcon(shapes, joustIconX, w3Y + rowH * 0.5f, GameUiPalette.ACCENT_PRIMARY, scale = 0.94f)
        addBtn(shapes, closeX, closeY, closeW, rowH, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "GRAND JOUST VS ${selectedJoustRival.lordName.uppercase()}",
            480f, 456f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = 680f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Choose tournament wager to ride:", 480f, 408f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        val joustTextCx = rowX + 58f + (rowW - 74f) * 0.5f
        val joustTextMaxW = rowW - 74f
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.FAME.label, joustTextCx, w1Y + rowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = joustTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.GOLD.label, joustTextCx, w2Y + rowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = joustTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.BORDER_SHIRE.label, joustTextCx, w3Y + rowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = joustTextMaxW)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeY + rowH * 0.5f, fontScaleFactor * UiTypography.CTA)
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
        populateLivingRivals(state)
        val visibleCount = rivalsBuf.size.coerceAtMost(3)
        val card = cardRect.set(120f, 44f, 720f, 452f)
        val rowX = 156f
        val rowW = 648f
        val rowH = MIN_TARGET
        val closeX = 370f
        val closeY = 66f
        val closeW = 220f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        for (idx in 0 until visibleCount) {
            val r = rivalsBuf[idx]
            addBtn(shapes, rowX, 312f - idx * 74f, rowW, rowH, GameUiPalette.SURFACE_ELEVATED, houseColor(r.id), HudAction.StartRaid(r.id))
        }
        addBtn(shapes, closeX, closeY, closeW, rowH, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NIGHT CASTLE RAID TARGET", 480f, 456f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_DANGER, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Infiltrate a rival treasury & rescue captives:", 480f, 408f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        for (idx in 0 until visibleCount) {
            val r = rivalsBuf[idx]
            val rowY = 312f - idx * 74f
            batch.draw(sprites.crestFor(r.id), 172f, rowY + (rowH - 32f) * 0.5f, 32f, 32f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID ${r.id.displayName.uppercase()} (${r.gold}g Treasury)", 496f, rowY + rowH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = 572f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeY + rowH * 0.5f, fontScaleFactor * UiTypography.CTA)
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
        val card = cardRect.set(130f, 76f, 700f, 388f)
        val btnY = 104f
        val btnH = MIN_TARGET

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, 170f, btnY, 260f, btnH, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        addBtn(shapes, 470f, btnY, 320f, btnH, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.ConfirmMarch(prompt.fromShireId, prompt.toShireId))
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MARCH: $fromName TO $toName", 480f, 412f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 660f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Odds: ${prompt.preview.oddsLabel.label} (${prompt.preview.attackScore.toInt()} vs ${prompt.preview.defenseScore.toInt()})",
            480f, 338f, fontScaleFactor * UiTypography.CTA, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 660f,
        )
        modSb.setLength(0)
        if (prompt.preview.keepBonusApplied) modSb.append("Keep +50%  ")
        if (prompt.preview.winterMoralePenalty) modSb.append("Winter -15%  ")
        if (prompt.preview.ambushApplied) modSb.append("Briarwood Ambush -25%")
        if (modSb.isEmpty()) modSb.append("Standard Open-Field Engagement")
        GameUiPrimitives.drawCenteredText(batch, font, layout, modSb.toString(), 480f, 270f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 660f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 170f + 130f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.CTA)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SOUND THE CHARGE", 470f + 160f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = 300f)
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
        val card = cardRect.set(80f, 40f, 800f, 460f)
        val okX = 360f
        val okY = 62f
        val okW = 240f
        val okH = MIN_TARGET
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)
        addBtn(shapes, okX, okY, okW, okH, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 458f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = card.w - 164f)
        var cursorY = 408f
        val count = lines.size.coerceAtMost(5)
        for (i in 0 until count) {
            val blockH = GameUiPrimitives.drawWrappedCenteredText(
                batch, font, layout, lines[i],
                480f, cursorY, 730f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            )
            cursorY -= blockH + 16f
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CONTINUE", 480f, okY + okH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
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
        renderSimpleInfoModal(batch, shapes, font, "HOW TO RULE ELDERMERE", HELP_LINES, leftX, bottomY, worldW, worldH)
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        inCampaign: Boolean,
        showHome: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = cardRect.set(240f, 106f, 480f, 328f)
        val resumeX = 276f
        val resumeY = 278f
        val resumeW = 408f
        val resumeH = MIN_TARGET
        val utilCount = if (showHome) 3 else 2
        val utilGap = 15f
        val utilY = 184f
        val utilH = MIN_TARGET
        val utilW = (408f - utilGap * (utilCount - 1)) / utilCount

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addBtn(shapes, resumeX, resumeY, resumeW, resumeH, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeFromPause)

        val u0x = 276f
        val u1x = 276f + utilW + utilGap
        val utilCy = utilY + utilH * 0.5f
        addBtn(shapes, u0x, utilY, utilW, utilH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        CrownUiIcons.drawSettingsGearIcon(shapes, u0x + utilW * 0.5f, utilCy, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.18f)
        addBtn(shapes, u1x, utilY, utilW, utilH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)
        CrownUiIcons.drawInfoIcon(shapes, u1x + utilW * 0.5f, utilCy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 1.18f)
        if (showHome) {
            val u2x = 276f + (utilW + utilGap) * 2f
            addBtn(shapes, u2x, utilY, utilW, utilH, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.SaveAndQuitToTitle)
            CrownUiIcons.drawHomeIcon(shapes, u2x + utilW * 0.5f, utilCy, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_HUD, scale = 1.18f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 480f, 394f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", 480f, resumeY + resumeH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        if (inCampaign) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "Campaign auto-saved",
                480f, 142f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
                maxWidth = 420f,
            )
        }
        batch.end()
    }

    private fun settingValue(settings: GameSettings, idx: Int): Boolean = when (idx) {
        0 -> settings.musicEnabled
        1 -> settings.soundEnabled
        2 -> settings.hapticsEnabled
        3 -> settings.confirmActions
        4 -> settings.autoFastForwardAi
        5 -> settings.joustQuickStrike
        6 -> settings.raidTapAssist
        7 -> settings.reducedMotion
        else -> settings.highContrastBorders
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
        val sl = cachedSettingsLayout
        val card = cardRect.set(sl.card)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addModalCloseBtn(shapes, card)

        for (idx in 0 until SETTINGS_NAMES.size) {
            val on = settingValue(settings, idx)
            val r = sl.toggles[idx]
            val rowFill = if (on) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_HUD
            addBtn(
                shapes,
                r,
                rowFill,
                if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE,
                HudAction.ToggleSetting(idx),
            )
            val iconX = r.x + 26f
            val iconY = r.centerY
            val iconColor = when (idx) {
                7 -> if (on) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
                else -> if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY
            }
            when (idx) {
                0 -> CrownUiIcons.drawMusicNoteIcon(shapes, iconX, iconY, iconColor, muted = !on, scale = 0.94f)
                1 -> CrownUiIcons.drawSpeakerIcon(shapes, iconX, iconY, iconColor, muted = !on, scale = 0.94f)
                2 -> CrownUiIcons.drawHapticsIcon(shapes, iconX, iconY, iconColor, rowFill, muted = !on, scale = 0.94f)
                3 -> CrownUiIcons.drawShieldCheckIcon(shapes, iconX, iconY, iconColor, rowFill, scale = 0.92f)
                4 -> CrownUiIcons.drawFastForwardIcon(shapes, iconX, iconY, iconColor, scale = 0.92f)
                5 -> CrownUiIcons.drawReticleIcon(shapes, iconX, iconY, iconColor, rowFill, scale = 0.90f)
                6 -> CrownUiIcons.drawTapAssistIcon(shapes, iconX, iconY, iconColor, scale = 0.94f)
                7 -> CrownUiIcons.drawMotionIcon(shapes, iconX, iconY, iconColor, reduced = on, scale = 0.94f)
                else -> CrownUiIcons.drawContrastIcon(shapes, iconX, iconY, iconColor, rowFill, scale = 0.92f)
            }
        }
        addBtn(shapes, sl.resetBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.RequestResetSave)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS",
            sl.card.centerX, sl.titleCenterY,
            fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = sl.card.w - 164f,
        )
        for (idx in 0 until SETTINGS_NAMES.size) {
            val on = settingValue(settings, idx)
            val r = sl.toggles[idx]
            val labelX = r.x + 48f
            val labelMaxW = r.w - 118f
            GameUiPrimitives.drawLeftText(batch, font, layout, SETTINGS_NAMES[idx], labelX, r.centerY, fontScaleFactor * UiTypography.BUTTON, maxWidth = labelMaxW)
            GameUiPrimitives.drawRightText(
                batch, font, layout, if (on) "ON" else "OFF",
                r.right - 16f, r.centerY, fontScaleFactor * UiTypography.BUTTON,
                if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ABANDON SAVE",
            sl.resetBtn.centerX, sl.resetBtn.centerY,
            fontScaleFactor * UiTypography.CTA, GameUiPalette.ACCENT_DANGER,
            maxWidth = sl.resetBtn.w - 20f,
        )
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
        val card = cardRect.set(160f, 108f, 640f, 324f)
        val btnY = 136f
        val btnH = MIN_TARGET
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        addBtn(shapes, 200f, btnY, 250f, btnH, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        addBtn(shapes, 510f, btnY, 250f, btnH, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.ConfirmResetSave)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABANDON SAVED CAMPAIGN?", 480f, 376f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_DANGER, maxWidth = 600f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Active campaign progress will be cleared.", 480f, 298f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_SECONDARY, maxWidth = 600f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 200f + 125f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEAR SAVE", 510f + 125f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.ACCENT_DANGER)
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
        val card = cardRect.set(80f, 56f, 800f, 428f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addModalCloseBtn(shapes, card)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HALL OF FAME", 480f, 442f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = card.w - 164f)
        if (entries.isEmpty()) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "No coronations recorded yet. Claim Eldermere!", 480f, 256f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_SECONDARY, maxWidth = 740f)
        } else {
            val count = entries.size.coerceAtMost(7)
            for (idx in 0 until count) {
                val e = entries[idx]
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
        val card = cardRect.set(120f, 58f, 720f, 424f)
        val btnY = 104f
        val btnH = MIN_TARGET
        val btnW = 304f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 260f, 220f, 440f, 32f, 16f, GameUiPalette.SURFACE_ELEVATED)
        addModalCloseBtn(shapes, card)
        addBtn(shapes, 156f, btnY, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenPrivacyPolicy)
        addBtn(shapes, 500f, btnY, btnW, btnH, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.RateApp)
        shapes.end()

        batch.begin()
        batch.draw(sprites.happyPuppyLogo, 446f, 396f, 68f, 68f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CROWN & LANCE", 480f, 366f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = card.w - 164f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Version $appVersionName ($appVersionCode)  |  Happy Puppy Apps  |  MIT", 480f, 322f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-bit strategy & chivalry spiritual successor", 480f, 280f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = 680f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Offline - Ad-free - No data collected", 480f, 236f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_SUCCESS, maxWidth = 408f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", 156f + btnW * 0.5f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.BUTTON, maxWidth = btnW - 20f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, rateAppSubtitle.take(24), 500f + btnW * 0.5f, btnY + btnH * 0.5f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = btnW - 20f)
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
        val card = cardRect.set(90f, 56f, 780f, 428f)
        val goX = 350f
        val goY = 82f
        val goW = 260f
        val goH = MIN_TARGET
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, goX, goY, goW, goH, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteRules)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 438f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 740f)
        var cursorY = 388f
        val count = lines.size.coerceAtMost(4)
        for (i in 0 until count) {
            val blockH = GameUiPrimitives.drawWrappedCenteredText(
                batch, font, layout, lines[i],
                480f, cursorY, 710f,
                fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            )
            cursorY -= blockH + 18f
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN", 480f, goY + goH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderMinigameHubModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val card = cardRect.set(70f, 44f, 820f, 452f)
        val colGap = 14f
        val rowGap = 14f
        val tileW = (card.w - 48f - colGap * 2f) / 3f
        val tileH = 128f
        val row0Y = 236f
        val row1Y = row0Y - tileH - rowGap
        val startX = card.x + 24f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addModalCloseBtn(shapes, card)

        for (i in MINIGAME_KINDS.indices) {
            val kind = MINIGAME_KINDS[i]
            val col = i % 3
            val row = i / 3
            val tx = startX + col * (tileW + colGap)
            val ty = if (row == 0) row0Y else row1Y
            val border = when (kind) {
                MinigameKind.JOUST -> GameUiPalette.ROYAL_GOLD
                MinigameKind.BALLISTA -> GameUiPalette.ACCENT_PRIMARY
                MinigameKind.SIEGE -> GameUiPalette.ACCENT_WARN
                MinigameKind.RAID -> GameUiPalette.ACCENT_DANGER
                MinigameKind.BATTLE -> GameUiPalette.ACCENT_SUCCESS
                MinigameKind.ARCHERY -> GameUiPalette.ACCENT_SUCCESS
            }
            addBtn(shapes, tx, ty, tileW, tileH, GameUiPalette.SURFACE_ELEVATED, border, HudAction.LaunchQuickMinigame(kind), 14f)
            val icx = tx + tileW * 0.5f
            val icy = ty + tileH - 36f
            when (kind) {
                MinigameKind.JOUST -> CrownUiIcons.drawLanceIcon(shapes, icx, icy, border, scale = 1.35f)
                MinigameKind.BALLISTA -> CrownUiIcons.drawBallistaIcon(shapes, icx, icy, border, scale = 1.40f)
                MinigameKind.SIEGE -> CrownUiIcons.drawCatapultIcon(shapes, icx, icy, border, scale = 1.35f)
                MinigameKind.RAID -> CrownUiIcons.drawDaggerIcon(shapes, icx, icy, border, scale = 1.35f)
                MinigameKind.BATTLE -> CrownUiIcons.drawCrossedSwordsIcon(shapes, icx, icy, border, scale = 1.35f)
                MinigameKind.ARCHERY -> CrownUiIcons.drawLongbowIcon(shapes, icx, icy, border, scale = 1.35f)
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ACTION MINIGAMES - QUICK PLAY",
            480f, 452f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD,
            maxWidth = card.w - 164f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "Jump straight into any classic Defender of the Crown challenge:",
            480f, 404f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_SECONDARY,
            maxWidth = card.w - 80f,
        )
        for (i in MINIGAME_KINDS.indices) {
            val kind = MINIGAME_KINDS[i]
            val col = i % 3
            val row = i / 3
            val tx = startX + col * (tileW + colGap)
            val ty = if (row == 0) row0Y else row1Y
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, kind.title.uppercase(),
                tx + tileW * 0.5f, ty + 48f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
                maxWidth = tileW - 18f,
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, kind.subtitle,
                tx + tileW * 0.5f, ty + 22f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY,
                maxWidth = tileW - 18f,
            )
        }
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
        val card = cardRect.set(130f, 90f, 700f, 360f)
        val okX = 330f
        val okY = 118f
        val okW = 300f
        val okH = MIN_TARGET
        val border = if (banner.accentSuccess) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, border, 16f)
        addBtn(shapes, okX, okY, okW, okH, border, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteResult)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, banner.title, 480f, 396f, fontScaleFactor * UiTypography.TITLE, border, maxWidth = 660f)
        GameUiPrimitives.drawWrappedCenteredText(
            batch, font, layout, banner.subtitle,
            480f, 330f, 640f,
            fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CONTINUE", 480f, okY + okH * 0.5f, fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = okW - 20f)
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

        val card = cardRect.set(150f, 76f, 660f, 388f)
        val menuX = 340f
        val menuY = 104f
        val menuW = 280f
        val menuH = MIN_TARGET
        val menuText = "MAIN MENU"
        val menuScale = fontScaleFactor * UiTypography.CTA
        font.data.setScale(menuScale)
        layout.setText(font, menuText)
        val menuIconW = 24f
        val menuIconGap = 12f
        val menuGroupW = menuIconW + menuIconGap + layout.width
        val menuStartX = menuX + (menuW - menuGroupW) * 0.5f
        val menuCenterY = menuY + menuH * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 18f)
        addBtn(shapes, menuX, menuY, menuW, menuH, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.BackToTitle)
        CrownUiIcons.drawHomeIcon(shapes, menuStartX + menuIconW * 0.5f, menuCenterY, GameUiPalette.BG_CANVAS, GameUiPalette.ROYAL_GOLD, scale = 0.88f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(v.winner), 444f, 374f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ALL HAIL ${v.winner.lordName.uppercase()}!", 480f, 340f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ROYAL_GOLD, maxWidth = 620f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, v.reason.label, 480f, 286f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ACCENT_SUCCESS, maxWidth = 620f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Turns: ${state.turnNumber}  |  Final Score: ${v.score}", 480f, 234f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY, maxWidth = 620f)
        GameUiPrimitives.drawLeftText(batch, font, layout, menuText, menuStartX + menuIconW + menuIconGap, menuCenterY, menuScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    companion object {
        private const val MAX_BUTTONS = 40
        private const val MIN_TARGET = CrownUiControls.MIN_TOUCH_TARGET

        private val HELP_LINES = listOf(
            "1. Tap your shire, then tap any glowing neighbor (or drag) to launch BATTLE, BALLISTA, or SIEGE.",
            "2. Use the bottom rail to MUSTER troops or launch GRAND JOUST, CASTLE RAID, or ROYAL ARCHERY.",
            "3. Every shire displays its exact army strength. Hold 65% of shires & 12 Fame to claim the Crown!",
            "4. Jump straight into any of the 6 action minigames anytime from the Title MINIGAMES hub.",
        )

        private val MINIGAME_KINDS = MinigameKind.entries.toTypedArray()

        private val SETTINGS_NAMES = arrayOf(
            "Music",
            "Sound Effects",
            "Haptics",
            "Confirm Battles",
            "Fast-Forward AI",
            "Joust Quick-Strike",
            "Raid Tap-Assist",
            "Reduced Motion",
            "High-Contrast Map",
        )

        private val BRIARWOOD_POWERS = arrayOf(
            BriarwoodPower.AMBUSH,
            BriarwoodPower.VAULT_GUIDE,
            BriarwoodPower.FOREST_LEVIES,
        )
    }
}
