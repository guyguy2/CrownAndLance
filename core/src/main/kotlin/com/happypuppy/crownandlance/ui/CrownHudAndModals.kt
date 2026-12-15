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

        val card = HitRect(minX + 16f, minY + 28f, 390f, maxY - minY - 56f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)

        var cy = card.y + card.h - 138f
        val btnW = card.w - 40f
        val btnX = card.x + 20f

        if (hasSavedCampaign) {
            addBtn(shapes, HitRect(btnX, cy, btnW, 50f), GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeCampaign)
            cy -= 58f
        }
        addBtn(
            shapes,
            HitRect(btnX, cy, btnW, 50f),
            if (hasSavedCampaign) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ROYAL_GOLD,
            GameUiPalette.TEXT_PRIMARY,
            HudAction.OpenNewSoloSetup,
        )
        cy -= 58f
        addBtn(shapes, HitRect(btnX, cy, btnW, 50f), GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenPassPlaySetup)
        cy -= 58f

        val halfW = (btnW - 10f) * 0.5f
        addBtn(shapes, HitRect(btnX, cy, halfW, 48f), GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenHallOfFame)
        addBtn(shapes, HitRect(btnX + halfW + 10f, cy, halfW, 48f), GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        cy -= 56f
        addBtn(shapes, HitRect(btnX, cy, btnW, 48f), GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CROWN & LANCE", card.x + card.w * 0.5f, card.y + card.h - 36f, fontScaleFactor * 1.05f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-Bit Realm Conquest", card.x + card.w * 0.5f, card.y + card.h - 68f, fontScaleFactor * 0.64f, GameUiPalette.TEXT_SECONDARY)

        var ty = card.y + card.h - 138f + 25f
        if (hasSavedCampaign) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME CAMPAIGN", btnX + btnW * 0.5f, ty, fontScaleFactor * 0.72f, GameUiPalette.BG_CANVAS)
            ty -= 58f
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "NEW CAMPAIGN",
            btnX + btnW * 0.5f, ty, fontScaleFactor * 0.72f, GameUiPalette.BG_CANVAS,
        )
        ty -= 58f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PASS & PLAY (2-4P)", btnX + btnW * 0.5f, ty, fontScaleFactor * 0.70f, GameUiPalette.TEXT_PRIMARY)
        ty -= 58f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HALL OF FAME", btnX + halfW * 0.5f, ty, fontScaleFactor * 0.60f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", btnX + halfW + 10f + halfW * 0.5f, ty, fontScaleFactor * 0.60f, GameUiPalette.TEXT_PRIMARY)
        ty -= 56f
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT CROWN & LANCE", btnX + btnW * 0.5f, ty, fontScaleFactor * 0.62f, GameUiPalette.TEXT_SECONDARY)

        // Right side heraldic crest showcase
        val rx = maxX - 180f
        batch.draw(sprites.crestFor(HouseId.ASHFORD), rx - 80f, minY + 180f, 68f, 68f)
        batch.draw(sprites.crestFor(HouseId.HIGHKEEP), rx + 12f, minY + 180f, 68f, 68f)
        batch.draw(sprites.crestFor(HouseId.THORN), rx - 80f, minY + 95f, 68f, 68f)
        batch.draw(sprites.crestFor(HouseId.IRONHORN), rx + 12f, minY + 95f, 68f, 68f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "THE SHATTERED REALM OF ELDERMERE", rx, minY + 62f, fontScaleFactor * 0.58f, GameUiPalette.TEXT_PRIMARY)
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

        val card = HitRect(minX + 16f, minY + 12f, maxX - minX - 32f, maxY - minY - 24f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        val topRowY = card.y + card.h - 108f
        val colW = (card.w - 64f) / 3f
        val scaleBtn = HitRect(card.x + 20f, topRowY, colW, 50f)
        val diffBtn = HitRect(card.x + 32f + colW, topRowY, colW, 50f)
        val playersBtn = HitRect(card.x + 44f + colW * 2f, topRowY, colW, 50f)
        addBtn(shapes, scaleBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.ToggleScale)
        addBtn(shapes, diffBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.CycleDifficulty)
        addBtn(shapes, playersBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.CyclePlayerCount)

        // Champion cards (up to 4 slots)
        val slotY = topRowY - 178f
        val slotW = (card.w - 70f) / passPlayCount.coerceIn(1, 4)
        for (i in 0 until passPlayCount.coerceIn(1, 4)) {
            val r = HitRect(card.x + 20f + i * (slotW + 10f), slotY, slotW, 164f)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            addBtn(shapes, r, GameUiPalette.SURFACE_ELEVATED, Color.valueOf(house.colorHex), HudAction.CycleSlotHouse(i), 14f)
        }

        val backBtn = HitRect(card.x + 20f, card.y + 18f, 160f, 52f)
        val startBtn = HitRect(card.x + card.w - 260f, card.y + 18f, 240f, 52f)
        addBtn(shapes, backBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.BackToTitle)
        addBtn(shapes, startBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.StartConfiguredCampaign)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN SETUP", card.x + card.w * 0.5f, card.y + card.h - 28f, fontScaleFactor * 0.90f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, config.scale.label, scaleBtn.x + scaleBtn.w * 0.5f, scaleBtn.y + 25f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Difficulty: ${config.difficulty.label}", diffBtn.x + diffBtn.w * 0.5f, diffBtn.y + 25f, fontScaleFactor * 0.58f)
        val modeStr = if (passPlayCount <= 1) "Mode: Solo (1P vs AI)" else "Pass & Play: ${passPlayCount}P"
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeStr, playersBtn.x + playersBtn.w * 0.5f, playersBtn.y + 25f, fontScaleFactor * 0.58f)

        for (i in 0 until passPlayCount.coerceIn(1, 4)) {
            val r = HitRect(card.x + 20f + i * (slotW + 10f), slotY, slotW, 164f)
            val house = config.humanHouses.getOrElse(i) { HouseId.PLAYABLE[i] }
            batch.draw(sprites.crestFor(house), r.x + r.w * 0.5f - 24f, r.y + r.h - 56f, 48f, 48f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "P${i + 1}: ${house.lordName}", r.x + r.w * 0.5f, r.y + r.h - 72f, fontScaleFactor * 0.56f, Color.valueOf(house.colorHex))
            GameUiPrimitives.drawCenteredText(batch, font, layout, "Lead ${house.leadership} | Joust ${house.jousting} | Sword ${house.swordplay}", r.x + r.w * 0.5f, r.y + 56f, fontScaleFactor * 0.48f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "Tap to change House", r.x + r.w * 0.5f, r.y + 22f, fontScaleFactor * 0.46f, GameUiPalette.TEXT_SECONDARY)
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", backBtn.x + backBtn.w * 0.5f, backBtn.y + 26f, fontScaleFactor * 0.68f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN CAMPAIGN", startBtn.x + startBtn.w * 0.5f, startBtn.y + 26f, fontScaleFactor * 0.72f, GameUiPalette.BG_CANVAS)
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
        val topBar = HitRect(minX, maxY - 50f, maxX - minX, 50f)
        val pauseBtn = HitRect(maxX - 52f, maxY - 49f, 48f, 48f)
        val helpBtn = HitRect(maxX - 108f, maxY - 49f, 48f, 48f)

        val railY = minY
        val gap = 8f
        val railW = maxX - minX
        val btnW = (railW - gap * 5f) / 6f
        val musterBtn = HitRect(minX, railY, btnW, 50f)
        val tourneyBtn = HitRect(minX + (btnW + gap), railY, btnW, 50f)
        val raidBtn = HitRect(minX + (btnW + gap) * 2f, railY, btnW, 50f)
        val envoyBtn = HitRect(minX + (btnW + gap) * 3f, railY, btnW, 50f)
        val briarBtn = HitRect(minX + (btnW + gap) * 4f, railY, btnW, 50f)
        val endBtn = HitRect(minX + (btnW + gap) * 5f, railY, btnW, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, topBar, GameUiPalette.SURFACE_HUD, Color.valueOf(active.id.colorHex), 12f)
        addBtn(shapes, helpBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenModal(ActiveModal.HELP), 10f)
        addBtn(shapes, pauseBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)

        addBtn(shapes, musterBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.MUSTER), 10f)
        val actionBg = if (state.actionTakenThisTurn) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED
        addBtn(shapes, tourneyBtn, actionBg, GameUiPalette.ROYAL_GOLD, HudAction.OpenModal(ActiveModal.JOUST_PICKER), 10f)
        addBtn(shapes, raidBtn, actionBg, GameUiPalette.ACCENT_DANGER, HudAction.OpenModal(ActiveModal.RAID_PICKER), 10f)
        addBtn(shapes, envoyBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenModal(ActiveModal.DIPLOMACY), 10f)
        addBtn(shapes, briarBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.OpenModal(ActiveModal.BRIARWOOD), 10f)
        addBtn(shapes, endBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.EndTurn, 10f)

        // One-Tap Shire Inspection Card (top-right safe corner below top bar)
        val topo = RealmMapCatalog.topology(state.scale)
        var inspectMarchOrigin: Int? = null
        var inspectSiegeNeeded = false
        val inspectCard = if (selectedShireId != null) {
            HitRect(maxX - 248f, maxY - 252f, 248f, 194f).also { card ->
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
                        val cta = HitRect(card.x + 12f, card.y + 10f, card.w - 24f, 48f)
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
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(active.id), minX + 8f, maxY - 43f, 36f, 36f)
        GameUiPrimitives.drawLeftText(batch, font, layout, active.id.lordName, minX + 52f, maxY - 18f, fontScaleFactor * 0.58f, Color.valueOf(active.id.colorHex))
        val shiresHeld = state.shires.values.count { it.owner == active.id }
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            "GOLD ${active.gold}g  |  FAME ${active.fame}/12  |  SHIRES $shiresHeld/${state.shires.size}  |  FAVOR ${active.favor}/3",
            minX + 52f, maxY - 37f, fontScaleFactor * 0.52f, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Y${state.turnNumber} ${state.season.displayName.uppercase()}",
            maxX - 188f, maxY - 25f, fontScaleFactor * 0.58f, GameUiPalette.ROYAL_GOLD,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "?", helpBtn.x + 24f, helpBtn.y + 24f, fontScaleFactor * 0.72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "II", pauseBtn.x + 24f, pauseBtn.y + 24f, fontScaleFactor * 0.68f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "MUSTER", musterBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TOURNEY", tourneyBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID", raidBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ENVOY", envoyBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BRIAR (${active.favor})", briarBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "END TURN", endBtn.x + btnW * 0.5f, railY + 25f, fontScaleFactor * 0.58f, GameUiPalette.BG_CANVAS)

        if (inspectCard != null && selectedShireId != null) {
            val node = topo.node(selectedShireId)
            val shire = state.shires.getValue(selectedShireId)
            GameUiPrimitives.drawLeftText(batch, font, layout, "${node.name} (${node.terrain.label})", inspectCard.x + 12f, inspectCard.y + inspectCard.h - 20f, fontScaleFactor * 0.56f, GameUiPalette.ROYAL_GOLD)
            GameUiPrimitives.drawLeftText(batch, font, layout, "Owner: ${shire.owner?.displayName ?: "Unclaimed"} | Tax ${node.baseTax}g", inspectCard.x + 12f, inspectCard.y + inspectCard.h - 44f, fontScaleFactor * 0.48f)
            val scouted = shire.owner == active.id || shire.owner == null || active.scouts >= UnitCosts.MAX_SCOUTS ||
                (active.scouts > 0 && topo.neighborsOf(selectedShireId, state.season).any { state.shires[it]?.owner == active.id })
            val gText = if (scouted) {
                "Foot ${shire.garrison.footmen} | Knt ${shire.garrison.knights} | Cat ${shire.garrison.catapults}"
            } else {
                "Garrison hidden (Hire Scout)"
            }
            GameUiPrimitives.drawLeftText(batch, font, layout, gText, inspectCard.x + 12f, inspectCard.y + inspectCard.h - 68f, fontScaleFactor * 0.48f, GameUiPalette.TEXT_SECONDARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, if (shire.hasKeep) "Fortified Stone Keep (+50%)" else "Open Field Shire", inspectCard.x + 12f, inspectCard.y + inspectCard.h - 92f, fontScaleFactor * 0.48f)

            if (inspectMarchOrigin != null) {
                val label = if (inspectSiegeNeeded) "SIEGE KEEP" else "MARCH HERE"
                GameUiPrimitives.drawCenteredText(batch, font, layout, label, inspectCard.x + inspectCard.w * 0.5f, inspectCard.y + 34f, fontScaleFactor * 0.62f, GameUiPalette.BG_CANVAS)
            } else {
                GameUiPrimitives.drawLeftText(batch, font, layout, "Drag friendly army onto neighbor", inspectCard.x + 12f, inspectCard.y + 32f, fontScaleFactor * 0.46f, GameUiPalette.TEXT_SECONDARY)
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, statusBanner, (minX + maxX) * 0.5f, minY + 66f, fontScaleFactor * 0.58f, GameUiPalette.ACCENT_PRIMARY)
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
        val card = HitRect(230f, 120f, 500f, 300f)
        val readyBtn = HitRect(340f, 144f, 280f, 54f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_PRIVACY
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, Color.valueOf(state.activeHouseId.colorHex), 18f)
        addBtn(shapes, readyBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissPrivacyCurtain)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(state.activeHouseId), 444f, 336f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HAND DEVICE TO ${state.activeHouseId.displayName.uppercase()}", 480f, 306f, fontScaleFactor * 0.78f, Color.valueOf(state.activeHouseId.colorHex))
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${state.activeHouseId.lordName} - Year ${state.turnNumber} ${state.season.displayName}", 480f, 266f, fontScaleFactor * 0.62f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Secret treasury & garrisons concealed", 480f, 232f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP READY TO REVEAL", 480f, readyBtn.y + 27f, fontScaleFactor * 0.72f, GameUiPalette.BG_CANVAS)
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
        val pauseBtn = HitRect(maxX - 52f, maxY - 49f, 48f, 48f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        addBtn(shapes, pauseBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_PRIMARY, HudAction.OpenModal(ActiveModal.PAUSED), 10f)
        if (phase == GamePhase.VIGNETTE_RAID && settings.raidTapAssist) {
            val hBtn = HitRect(maxX - 72f, 200f, 64f, 48f)
            val mBtn = HitRect(maxX - 72f, 144f, 64f, 48f)
            val lBtn = HitRect(maxX - 72f, 88f, 64f, 48f)
            addBtn(shapes, hBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.RaidTapParryHigh, 10f)
            addBtn(shapes, mBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.RaidTapParryMid, 10f)
            addBtn(shapes, lBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.RaidTapParryLow, 10f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "II", pauseBtn.x + 24f, pauseBtn.y + 24f, fontScaleFactor * 0.68f)
        if (phase == GamePhase.VIGNETTE_RAID && settings.raidTapAssist) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH", maxX - 40f, 224f, fontScaleFactor * 0.54f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "MID", maxX - 40f, 168f, fontScaleFactor * 0.54f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "LOW", maxX - 40f, 112f, fontScaleFactor * 0.54f)
        }
        batch.end()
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
        val card = HitRect(170f, 70f, 620f, 400f)
        val active = state.activeHouse
        val targetShire = selectedShireId?.takeIf { state.shires[it]?.owner == active.id } ?: active.homeShireId
        val shire = state.shires.getValue(targetShire)
        val node = RealmMapCatalog.topology(state.scale).node(targetShire)

        val f1 = HitRect(200f, 300f, 175f, 52f)
        val f5 = HitRect(390f, 300f, 175f, 52f)
        val k1 = HitRect(580f, 300f, 180f, 52f)
        val c1 = HitRect(200f, 230f, 175f, 52f)
        val keepBtn = HitRect(390f, 230f, 175f, 52f)
        val scoutBtn = HitRect(580f, 230f, 180f, 52f)
        val closeBtn = HitRect(390f, 92f, 180f, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        addBtn(shapes, f1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(1, 0, 0))
        addBtn(shapes, f5, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.Recruit(5, 0, 0))
        addBtn(shapes, k1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, HudAction.Recruit(0, 1, 0))
        addBtn(shapes, c1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.Recruit(0, 0, 1))
        addBtn(shapes, keepBtn, if (shire.hasKeep) GameUiPalette.SURFACE_HUD else GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.BuildKeep)
        addBtn(shapes, scoutBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, HudAction.HireScout)
        addBtn(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MUSTER & FORTIFY - ${node.name.uppercase()}", 480f, 438f, fontScaleFactor * 0.78f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Treasury: ${active.gold}g  |  Scouts: ${active.scouts}/${UnitCosts.MAX_SCOUTS}  |  Season: ${state.season.displayName}", 480f, 404f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Foot (${CampaignEngine.footmanBatchCost(1, state.season)}g)", f1.x + f1.w * 0.5f, f1.y + 26f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+5 Foot (${CampaignEngine.footmanBatchCost(5, state.season)}g)", f5.x + f5.w * 0.5f, f5.y + 26f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Knight (${CampaignEngine.knightCost(state.activeEvent)}g)", k1.x + k1.w * 0.5f, k1.y + 26f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "+1 Catapult (${UnitCosts.CATAPULT}g)", c1.x + c1.w * 0.5f, c1.y + 26f, fontScaleFactor * 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, if (shire.hasKeep) "KEEP BUILT" else "KEEP (${UnitCosts.KEEP}g)", keepBtn.x + keepBtn.w * 0.5f, keepBtn.y + 26f, fontScaleFactor * 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCOUT (${UnitCosts.SCOUT}g)", scoutBtn.x + scoutBtn.w * 0.5f, scoutBtn.y + 26f, fontScaleFactor * 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Garrison: ${shire.garrison.footmen} Foot, ${shire.garrison.knights} Knt, ${shire.garrison.catapults} Cat", 480f, 182f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", closeBtn.x + closeBtn.w * 0.5f, closeBtn.y + 25f, fontScaleFactor * 0.68f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(140f, 68f, 680f, 404f)
        val truceBtn = HitRect(170f, 166f, 195f, 52f)
        val tributeBtn = HitRect(382f, 166f, 195f, 52f)
        val giftBtn = HitRect(594f, 166f, 195f, 52f)
        val closeBtn = HitRect(390f, 92f, 180f, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        rivals.take(5).forEachIndexed { idx, r ->
            val tab = HitRect(166f + idx * 126f, 342f, 118f, 50f)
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
        addBtn(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROYAL ENVOY & DIPLOMACY", 480f, 440f, fontScaleFactor * 0.80f, GameUiPalette.ROYAL_GOLD)
        rivals.take(5).forEachIndexed { idx, r ->
            val tab = HitRect(166f + idx * 126f, 342f, 118f, 50f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, r.id.lordName.substringBefore(" "), tab.x + 59f, tab.y + 25f, fontScaleFactor * 0.50f, Color.valueOf(r.id.colorHex))
        }
        val rel = DiplomacySystem.relationBetween(state, state.activeHouseId, selectedDiplomacyTarget)
        val tHouse = state.houses[selectedDiplomacyTarget]
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "${selectedDiplomacyTarget.lordName}  |  Relation: ${rel.relation}  |  Truce: ${rel.truceTurnsRemaining}t  |  Gold: ${tHouse?.gold ?: 0}g",
            480f, 286f, fontScaleFactor * 0.58f,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TRUCE (${DiplomacySystem.TRUCE_COST_GOLD}g)", truceBtn.x + 97f, truceBtn.y + 26f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DEMAND TRIBUTE", tributeBtn.x + 97f, tributeBtn.y + 26f, fontScaleFactor * 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GIFT (${DiplomacySystem.GIFT_COST_GOLD}g)", giftBtn.x + 97f, giftBtn.y + 26f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", closeBtn.x + 90f, closeBtn.y + 25f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(180f, 80f, 600f, 380f)
        val b1 = HitRect(210f, 290f, 540f, 54f)
        val b2 = HitRect(210f, 224f, 540f, 54f)
        val b3 = HitRect(210f, 158f, 540f, 54f)
        val closeBtn = HitRect(390f, 96f, 180f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_SUCCESS, 16f)
        addBtn(shapes, b1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.AMBUSH))
        addBtn(shapes, b2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.VAULT_GUIDE))
        addBtn(shapes, b3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, HudAction.UseBriarwood(BriarwoodPower.FOREST_LEVIES))
        addBtn(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestBriarwood, 210f, 376f, 54f, 54f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "KESTREL OF BRIARWOOD (Favor: ${state.activeHouse.favor}/3)", 276f, 404f, fontScaleFactor * 0.66f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${BriarwoodPower.AMBUSH.label}: ${BriarwoodPower.AMBUSH.description}", 480f, b1.y + 27f, fontScaleFactor * 0.50f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${BriarwoodPower.VAULT_GUIDE.label}: ${BriarwoodPower.VAULT_GUIDE.description}", 480f, b2.y + 27f, fontScaleFactor * 0.50f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${BriarwoodPower.FOREST_LEVIES.label}: ${BriarwoodPower.FOREST_LEVIES.description}", 480f, b3.y + 27f, fontScaleFactor * 0.50f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", 480f, closeBtn.y + 24f, fontScaleFactor * 0.64f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(170f, 80f, 620f, 380f)
        val w1 = HitRect(200f, 290f, 560f, 52f)
        val w2 = HitRect(200f, 226f, 560f, 52f)
        val w3 = HitRect(200f, 162f, 560f, 52f)
        val closeBtn = HitRect(390f, 96f, 180f, 48f)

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
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ENTER GRAND JOUST VS ${selectedJoustRival.lordName.uppercase()}", 480f, 418f, fontScaleFactor * 0.72f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Choose tournament wager to ride:", 480f, 376f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.FAME.label, 480f, w1.y + 26f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.GOLD.label, 480f, w2.y + 26f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, JoustWager.BORDER_SHIRE.label, 480f, w3.y + 26f, fontScaleFactor * 0.58f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeBtn.y + 24f, fontScaleFactor * 0.62f)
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
        val card = HitRect(170f, 80f, 620f, 380f)
        val closeBtn = HitRect(390f, 96f, 180f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        rivals.forEachIndexed { idx, r ->
            val row = HitRect(200f, 290f - idx * 64f, 560f, 52f)
            addBtn(shapes, row, GameUiPalette.SURFACE_ELEVATED, Color.valueOf(r.id.colorHex), HudAction.StartRaid(r.id))
        }
        addBtn(shapes, closeBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NIGHT CASTLE RAID TARGET", 480f, 418f, fontScaleFactor * 0.76f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Infiltrate a rival treasury & rescue captives:", 480f, 376f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        rivals.forEachIndexed { idx, r ->
            val y = 290f - idx * 64f + 26f
            GameUiPrimitives.drawCenteredText(batch, font, layout, "RAID ${r.id.displayName.uppercase()} (${r.gold}g Treasury)", 480f, y, fontScaleFactor * 0.58f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", 480f, closeBtn.y + 24f, fontScaleFactor * 0.62f)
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
        val card = HitRect(200f, 110f, 560f, 320f)
        val confirmBtn = HitRect(500f, 134f, 230f, 52f)
        val cancelBtn = HitRect(230f, 134f, 230f, 52f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, cancelBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, HudAction.CloseModal)
        addBtn(shapes, confirmBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.ConfirmMarch(prompt.fromShireId, prompt.toShireId))
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MARCH: $fromName -> $toName", 480f, 390f, fontScaleFactor * 0.70f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Odds: ${prompt.preview.oddsLabel.label} (${prompt.preview.attackScore.toInt()} vs ${prompt.preview.defenseScore.toInt()})", 480f, 336f, fontScaleFactor * 0.64f)
        val mod = buildString {
            if (prompt.preview.keepBonusApplied) append("Keep +50%  ")
            if (prompt.preview.winterMoralePenalty) append("Winter -15%  ")
            if (prompt.preview.ambushApplied) append("Briarwood Ambush -25%")
            if (isEmpty()) append("Standard Open-Field Engagement")
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, mod, 480f, 286f, fontScaleFactor * 0.54f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", cancelBtn.x + 115f, cancelBtn.y + 26f, fontScaleFactor * 0.64f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SOUND THE CHARGE", confirmBtn.x + 115f, confirmBtn.y + 26f, fontScaleFactor * 0.62f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(190f, 100f, 580f, 340f)
        val okBtn = HitRect(380f, 124f, 200f, 52f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addBtn(shapes, okBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 404f, fontScaleFactor * 0.78f, GameUiPalette.ROYAL_GOLD)
        lines.take(5).forEachIndexed { i, line ->
            GameUiPrimitives.drawCenteredText(batch, font, layout, line, 480f, 346f - i * 32f, fontScaleFactor * 0.54f, GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CONTINUE", 480f, okBtn.y + 26f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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
                "1. Tap any shire to inspect; drag friendly army to neighbor to march.",
                "2. Hold >= 65% shires & >= 12 Fame for Royal Mandate, or conquer all Keeps.",
                "3. Seasons matter: Spring -15% levies, Summer +1g tax, Autumn +25% raid loot, Winter ice bridges.",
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
        val card = HitRect(270f, 95f, 420f, 350f)
        val resumeBtn = HitRect(300f, 315f, 360f, 52f)
        val settingsBtn = HitRect(300f, 250f, 360f, 52f)
        val aboutBtn = HitRect(300f, 185f, 360f, 52f)
        val quitBtn = HitRect(300f, 120f, 360f, 52f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addBtn(shapes, resumeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.ResumeFromPause)
        addBtn(shapes, settingsBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenSettings)
        addBtn(shapes, aboutBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenAbout)
        if (inCampaign) {
            addBtn(shapes, quitBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.SaveAndQuitToTitle)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 480f, 405f, fontScaleFactor * 0.90f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", 480f, resumeBtn.y + 26f, fontScaleFactor * 0.70f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", 480f, settingsBtn.y + 26f, fontScaleFactor * 0.66f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT", 480f, aboutBtn.y + 26f, fontScaleFactor * 0.66f)
        if (inCampaign) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "SAVE & MAIN MENU", 480f, quitBtn.y + 26f, fontScaleFactor * 0.64f, GameUiPalette.ACCENT_DANGER)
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
        val card = HitRect(70f, 34f, 820f, 472f)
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
        val resetBtn = HitRect(110f, 54f, 240f, 48f)
        val closeBtn = HitRect(610f, 54f, 240f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)

        labels.forEachIndexed { idx, (_, on) ->
            val col = idx % 2
            val row = idx / 2
            val r = HitRect(110f + col * 380f, 386f - row * 62f, 360f, 50f)
            addBtn(
                shapes,
                r,
                if (on) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_HUD,
                if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE,
                HudAction.ToggleSetting(idx),
            )
        }
        addBtn(shapes, resetBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.RequestResetSave)
        addBtn(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", 480f, 474f, fontScaleFactor * 0.84f, GameUiPalette.ROYAL_GOLD)
        labels.forEachIndexed { idx, (name, on) ->
            val col = idx % 2
            val row = idx / 2
            val x = 110f + col * 380f
            val y = 386f - row * 62f + 25f
            GameUiPrimitives.drawLeftText(batch, font, layout, name, x + 16f, y, fontScaleFactor * 0.58f)
            GameUiPrimitives.drawLeftText(batch, font, layout, if (on) "ON" else "OFF", x + 300f, y, fontScaleFactor * 0.58f, if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABANDON SAVE", resetBtn.x + 120f, resetBtn.y + 24f, fontScaleFactor * 0.58f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", closeBtn.x + 120f, closeBtn.y + 24f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(230f, 140f, 500f, 260f)
        val cancelBtn = HitRect(260f, 166f, 200f, 52f)
        val confirmBtn = HitRect(500f, 166f, 200f, 52f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_DANGER, 16f)
        addBtn(shapes, cancelBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        addBtn(shapes, confirmBtn, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, HudAction.ConfirmResetSave)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABANDON SAVED CAMPAIGN?", 480f, 344f, fontScaleFactor * 0.72f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Active campaign progress will be cleared.", 480f, 286f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", cancelBtn.x + 100f, cancelBtn.y + 26f, fontScaleFactor * 0.64f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEAR SAVE", confirmBtn.x + 100f, confirmBtn.y + 26f, fontScaleFactor * 0.64f, GameUiPalette.ACCENT_DANGER)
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
        val card = HitRect(150f, 68f, 660f, 404f)
        val closeBtn = HitRect(380f, 88f, 200f, 50f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, closeBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HALL OF FAME", 480f, 438f, fontScaleFactor * 0.84f, GameUiPalette.ROYAL_GOLD)
        if (entries.isEmpty()) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "No coronations recorded yet. Claim Eldermere!", 480f, 278f, fontScaleFactor * 0.62f, GameUiPalette.TEXT_SECONDARY)
        } else {
            entries.take(6).forEachIndexed { idx, e ->
                GameUiPrimitives.drawLeftText(
                    batch, font, layout,
                    "#${idx + 1}  ${e.houseId.lordName}  |  ${e.scale.name} (${e.difficulty.label})  |  ${e.turns}t  |  ${e.score} pts",
                    186f, 382f - idx * 38f, fontScaleFactor * 0.54f,
                )
            }
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", 480f, closeBtn.y + 25f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(190f, 68f, 580f, 404f)
        val privBtn = HitRect(220f, 152f, 240f, 50f)
        val rateBtn = HitRect(500f, 152f, 240f, 50f)
        val closeBtn = HitRect(380f, 88f, 200f, 50f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ACCENT_PRIMARY, 16f)
        addBtn(shapes, privBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, HudAction.OpenPrivacyPolicy)
        addBtn(shapes, rateBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ROYAL_GOLD, HudAction.RateApp)
        addBtn(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY, HudAction.CloseModal)
        shapes.end()

        batch.begin()
        batch.draw(sprites.happyPuppyLogo, 444f, 376f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CROWN & LANCE", 480f, 352f, fontScaleFactor * 0.80f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Version $appVersionName ($appVersionCode)  |  HappyPuppyApps", 480f, 314f, fontScaleFactor * 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-bit strategy & chivalry spiritual successor", 480f, 278f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Offline-first - No data collected - MIT License", 480f, 240f, fontScaleFactor * 0.56f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", privBtn.x + 120f, privBtn.y + 25f, fontScaleFactor * 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, rateAppSubtitle.take(22), rateBtn.x + 120f, rateBtn.y + 25f, fontScaleFactor * 0.52f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", 480f, closeBtn.y + 25f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(190f, 110f, 580f, 320f)
        val goBtn = HitRect(360f, 134f, 240f, 54f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 16f)
        addBtn(shapes, goBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteRules)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 480f, 392f, fontScaleFactor * 0.78f, GameUiPalette.ROYAL_GOLD)
        lines.take(4).forEachIndexed { idx, line ->
            GameUiPrimitives.drawCenteredText(batch, font, layout, line, 480f, 332f - idx * 32f, fontScaleFactor * 0.56f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEGIN", 480f, goBtn.y + 27f, fontScaleFactor * 0.72f, GameUiPalette.BG_CANVAS)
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
        val card = HitRect(210f, 130f, 540f, 280f)
        val okBtn = HitRect(360f, 154f, 240f, 54f)
        val border = if (banner.accentSuccess) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, border, 16f)
        addBtn(shapes, okBtn, border, GameUiPalette.TEXT_PRIMARY, HudAction.DismissVignetteResult)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, banner.title, 480f, 356f, fontScaleFactor * 0.80f, border)
        GameUiPrimitives.drawCenteredText(batch, font, layout, banner.subtitle, 480f, 284f, fontScaleFactor * 0.60f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RETURN TO REALM", 480f, okBtn.y + 27f, fontScaleFactor * 0.66f, GameUiPalette.BG_CANVAS)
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

        val card = HitRect(220f, 100f, 520f, 340f)
        val menuBtn = HitRect(360f, 126f, 240f, 54f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, card, GameUiPalette.SURFACE_CARD, GameUiPalette.ROYAL_GOLD, 18f)
        addBtn(shapes, menuBtn, GameUiPalette.ROYAL_GOLD, GameUiPalette.TEXT_PRIMARY, HudAction.BackToTitle)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(v.winner), 444f, 350f, 72f, 72f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ALL HAIL ${v.winner.lordName.uppercase()}!", 480f, 316f, fontScaleFactor * 0.76f, GameUiPalette.ROYAL_GOLD)
        GameUiPrimitives.drawCenteredText(batch, font, layout, v.reason.label, 480f, 274f, fontScaleFactor * 0.62f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Turns: ${state.turnNumber}  |  Final Score: ${v.score}", 480f, 232f, fontScaleFactor * 0.60f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", 480f, menuBtn.y + 27f, fontScaleFactor * 0.70f, GameUiPalette.BG_CANVAS)
        batch.end()
    }
}
