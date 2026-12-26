package com.happypuppy.crownandlance

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.crownandlance.audio.CrownAudioController
import com.happypuppy.crownandlance.input.CrownInputController
import com.happypuppy.crownandlance.render.CampaignMapRenderer
import com.happypuppy.crownandlance.render.CrownSprites
import com.happypuppy.crownandlance.render.RealmMapPixmapRenderer
import com.happypuppy.crownandlance.render.VignetteRenderers
import com.happypuppy.crownandlance.sim.BattleOutcome
import com.happypuppy.crownandlance.sim.BattlePreview
import com.happypuppy.crownandlance.sim.CampaignEngine
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignSetupConfig
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.CrownSaveCodec
import com.happypuppy.crownandlance.sim.Difficulty
import com.happypuppy.crownandlance.sim.DiplomacyActionResultKind
import com.happypuppy.crownandlance.sim.DiplomacySystem
import com.happypuppy.crownandlance.sim.DuelHeight
import com.happypuppy.crownandlance.sim.GamePhase
import com.happypuppy.crownandlance.sim.GameSettings
import com.happypuppy.crownandlance.sim.HallOfFameEntry
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.JoustEngine
import com.happypuppy.crownandlance.sim.JoustSubPhase
import com.happypuppy.crownandlance.sim.JoustWager
import com.happypuppy.crownandlance.sim.LordAiSystem
import com.happypuppy.crownandlance.sim.RaidEngine
import com.happypuppy.crownandlance.sim.RaidStage
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.SiegeEngine
import com.happypuppy.crownandlance.sim.SiegeOutcome
import com.happypuppy.crownandlance.sim.SplitMix64
import com.happypuppy.crownandlance.ui.ActiveModal
import com.happypuppy.crownandlance.ui.CrownHudAndModals
import com.happypuppy.crownandlance.ui.GameFlowController
import com.happypuppy.crownandlance.ui.GameUiPalette
import com.happypuppy.crownandlance.ui.GameUiPrimitives
import com.happypuppy.crownandlance.ui.HitRect
import com.happypuppy.crownandlance.ui.HudAction
import com.happypuppy.crownandlance.ui.NavigationResult
import com.happypuppy.crownandlance.ui.NavigationState
import com.happypuppy.crownandlance.ui.PendingBattlePrompt
import com.happypuppy.crownandlance.ui.StartupSplashController
import com.happypuppy.crownandlance.ui.UiTypography
import com.happypuppy.crownandlance.ui.VignetteLayoutCalculator
import com.happypuppy.crownandlance.ui.VignetteResultBanner

class CrownAndLanceGdxGame(
    private val bridge: PlatformBridge = PlatformBridge(),
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private var fontScaleFactor: Float = 1f

    private lateinit var store: PreferencesStore
    private lateinit var sprites: CrownSprites
    private lateinit var mapPixmapRenderer: RealmMapPixmapRenderer
    private lateinit var mapRenderer: CampaignMapRenderer
    private lateinit var vignetteRenderers: VignetteRenderers
    private lateinit var audio: CrownAudioController
    private lateinit var inputController: CrownInputController
    private lateinit var hud: CrownHudAndModals

    private val startupSplash = StartupSplashController()
    private val splashLayout = GlyphLayout()
    private val splashScratchColor = Color()
    private val touchWorld = Vector2()
    private val shakeOffset = FloatArray(2)
    private var rng = SplitMix64(1149L)

    private var phase: GamePhase = GamePhase.TITLE
    private var phaseBeforePause: GamePhase = GamePhase.TITLE
    private var activeModal: ActiveModal = ActiveModal.NONE
    private var modalBeforePause: ActiveModal = ActiveModal.NONE

    private var settings: GameSettings = GameSettings()
    private var hallOfFame: List<HallOfFameEntry> = emptyList()
    private var campaign: CampaignState? = null
    private var savedCampaignSnapshot: String = ""
    private var hasSavedCampaign: Boolean = false

    // Cached SafeInsets & BattlePreview for allocation-free render()
    private var cachedSafeWorldInsets = SafeInsets()
    private var lastRawSafeL = Float.NaN
    private var lastRawSafeT = Float.NaN
    private var lastRawSafeR = Float.NaN
    private var lastRawSafeB = Float.NaN
    private var lastSafeWorldW = Float.NaN
    private var lastSafeWorldH = Float.NaN
    private var lastSafeGfxW = -1
    private var lastSafeGfxH = -1

    private var lastLayoutLeft = Float.NaN
    private var lastLayoutBottom = Float.NaN
    private var lastLayoutW = Float.NaN
    private var lastLayoutH = Float.NaN
    private var lastLayoutSafeL = Float.NaN
    private var lastLayoutSafeT = Float.NaN
    private var lastLayoutSafeR = Float.NaN
    private var lastLayoutSafeB = Float.NaN

    private var cachedBattlePreview: BattlePreview? = null
    private var lastPreviewCampaign: CampaignState? = null
    private var lastPreviewOrigin: Int? = null
    private var lastPreviewTarget: Int? = null

    private var setupConfig = CampaignSetupConfig()
    private var passPlayCount: Int = 1

    private var selectedShireId: Int? = null
    private var pendingBattlePrompt: PendingBattlePrompt? = null
    private var lastBattleOutcome: BattleOutcome? = null
    private var statusBanner: String? = null
    private var statusBannerTimer: Float = 0f

    // Active Vignettes
    private var joustEngine: JoustEngine? = null
    private var joustWagerTarget: HouseId? = null
    private var joustResultCommitted = false

    private var raidEngine: RaidEngine? = null
    private var raidResultCommitted = false

    private var siegeEngine: SiegeEngine? = null
    private var siegeFromShireId: Int = -1
    private var siegeToShireId: Int = -1
    private var siegeResultCommitted = false

    private var vignetteRulesShownForJoust = false
    private var vignetteRulesShownForRaid = false
    private var vignetteRulesShownForSiege = false
    private var vignetteRulesTitle: String = ""
    private var vignetteRulesLines: List<String> = emptyList()
    private var vignetteResult: VignetteResultBanner? = null

    private var pulseTime: Float = 0f
    private var firstFrameNotified: Boolean = false
    private var systemReducedMotion: Boolean = false
    private var victoryRecordedForCampaign = false

    // Shared Vignette HitRects (Y-up 960x540 world coords, clear of bottom gesture bar)
    private val joustSpurRect = HitRect(32f, 36f, 102f, 96f)
    private val joustStrikeRect = HitRect(756f, 44f, 164f, 70f)
    private val joustAimBox = HitRect(340f, 144f, 280f, 256f)

    private val raidRetreatRect = HitRect(24f, 36f, 104f, 60f)
    private val raidGuardRect = HitRect(138f, 36f, 104f, 60f)
    private val raidAdvanceRect = HitRect(252f, 36f, 104f, 60f)
    private val raidSwipePadRect = HitRect(376f, 34f, 476f, 96f)
    private val raidEscapeRect = HitRect(700f, 36f, 206f, 58f)
    private val raidChestRects = listOf(
        HitRect(270f, 165f, 62f, 62f),
        HitRect(390f, 165f, 62f, 62f),
        HitRect(510f, 165f, 62f, 62f),
    )
    private val raidNobleRect = HitRect(625f, 160f, 92f, 128f)

    private val siegeAmmoRects = listOf(
        HitRect(24f, 36f, 134f, 54f),
        HitRect(166f, 36f, 156f, 54f),
        HitRect(330f, 36f, 148f, 54f),
    )
    private val siegeAngleMinus = HitRect(492f, 36f, 52f, 54f)
    private val siegeAnglePlus = HitRect(552f, 36f, 52f, 54f)
    private val siegePowerMinus = HitRect(622f, 36f, 52f, 54f)
    private val siegePowerPlus = HitRect(682f, 36f, 52f, 54f)
    private val siegeLooseRect = HitRect(756f, 34f, 168f, 58f)

    override fun create() {
        camera = OrthographicCamera()
        viewport = ExtendViewport(WORLD_W, WORLD_H, camera)
        viewport.apply(true)

        batch = SpriteBatch()
        shapes = ShapeRenderer()

        val fontFile = Gdx.files.internal("fonts/arcade_ui.fnt")
        font = if (fontFile.exists()) {
            BitmapFont(fontFile).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
                setFixedWidthGlyphs("0123456789")
            }
        } else {
            BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
        }
        fontScaleFactor = UiTypography.computeFontScaleFactor(font.data.capHeight)

        store = bridge.storeFactory()
        settings = CrownSaveCodec.decodeSettings(store.getString(KEY_SETTINGS))
        hallOfFame = CrownSaveCodec.decodeHallOfFame(store.getString(KEY_HALL_OF_FAME))
        savedCampaignSnapshot = store.getString(KEY_CAMPAIGN)
        hasSavedCampaign = CrownSaveCodec.decodeCampaign(savedCampaignSnapshot) != null
        systemReducedMotion = bridge.systemReducedMotionProvider()

        sprites = CrownSprites()
        mapPixmapRenderer = RealmMapPixmapRenderer()
        mapRenderer = CampaignMapRenderer(sprites, mapPixmapRenderer, fontScaleFactor)
        vignetteRenderers = VignetteRenderers(sprites, fontScaleFactor)
        audio = CrownAudioController(bridge.hapticDriver).apply {
            load()
            applySettings(settings, systemReducedMotion)
        }
        inputController = CrownInputController()
        hud = CrownHudAndModals(
            sprites = sprites,
            vignetteRenderers = vignetteRenderers,
            fontScaleFactor = fontScaleFactor,
            appVersionName = bridge.appVersionName,
            appVersionCode = bridge.appVersionCode,
            rateAppSubtitle = bridge.rateAppSubtitle,
        )

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (startupSplash.isActive) {
                    if (startupSplash.skip()) audio.playUiClick()
                    return true
                }
                viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                val wx = touchWorld.x
                val wy = touchWorld.y

                // 1. Check Privacy Curtain or Modal isolation
                val curCampaign = campaign
                if (activeModal != ActiveModal.NONE ||
                    phase == GamePhase.TITLE ||
                    phase == GamePhase.CAMPAIGN_SETUP ||
                    phase == GamePhase.CORONATION ||
                    (curCampaign?.pendingPrivacyCurtain == true)
                ) {
                    hud.handleTouchDown(wx, wy)?.let { action ->
                        audio.playUiClick()
                        handleHudAction(action)
                    }
                    return true
                }

                // 2. Top HUD / Rail buttons
                hud.handleTouchDown(wx, wy)?.let { action ->
                    audio.playUiClick()
                    handleHudAction(action)
                    return true
                }

                // 3. Active Gameplay / Vignette Touch
                when (phase) {
                    GamePhase.REALM_MAP -> if (curCampaign != null) {
                        inputController.onMapTouchDown(pointer, wx, wy, curCampaign) { shireId ->
                            selectedShireId = shireId
                            audio.playUiClick()
                        }
                    }
                    GamePhase.VIGNETTE_JOUST -> joustEngine?.let { je ->
                        inputController.onJoustTouchDown(
                            pointer, wx, wy, je, joustSpurRect, joustStrikeRect, joustAimBox,
                            onSpur = { good ->
                                audio.playSfx(if (good) "spur_click" else "lance_couch", 0.85f)
                                if (good) audio.haptic(HapticKind.JOUST_SPUR)
                            },
                            onStrike = { triggerJoustStrike() },
                        )
                    }
                    GamePhase.VIGNETTE_RAID -> raidEngine?.let { re ->
                        inputController.onRaidTouchDown(
                            pointer, wx, wy, re,
                            raidRetreatRect, raidGuardRect, raidAdvanceRect, raidSwipePadRect,
                            raidEscapeRect, raidChestRects, raidNobleRect,
                            onChestLooted = { _ ->
                                audio.playSfx("chest_unlock")
                                audio.haptic(HapticKind.GOLD_COIN)
                            },
                            onNobleRescued = {
                                audio.playSfx("diplomacy_seal")
                                audio.haptic(HapticKind.VICTORY)
                            },
                            onEscaped = { finishRaidIfEnded() },
                        )
                    }
                    GamePhase.VIGNETTE_SIEGE -> siegeEngine?.let { se ->
                        inputController.onSiegeTouchDown(
                            pointer, wx, wy, se,
                            siegeLooseRect, siegeAngleMinus, siegeAnglePlus, siegePowerMinus, siegePowerPlus, siegeAmmoRects,
                            onFirePressed = {
                                val gold = campaign?.activeHouse?.gold ?: 0
                                if (se.fire(gold)) {
                                    deductSiegeSpecialAmmoGold(se.selectedAmmo.goldCost)
                                    audio.playSfx("catapult_loose")
                                    audio.haptic(HapticKind.SIEGE_IMPACT)
                                } else {
                                    audio.playUiClick()
                                }
                            },
                            onAdjustClick = { audio.playSfx("catapult_creak", 0.7f, 80L) },
                        )
                    }
                    else -> Unit
                }
                return true
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (startupSplash.isActive || activeModal != ActiveModal.NONE) return true
                viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                val wx = touchWorld.x
                val wy = touchWorld.y
                when (phase) {
                    GamePhase.REALM_MAP -> campaign?.let { inputController.onMapTouchDragged(pointer, wx, wy, it) }
                    GamePhase.VIGNETTE_JOUST -> joustEngine?.let { inputController.onJoustTouchDragged(pointer, wx, wy, it) }
                    GamePhase.VIGNETTE_RAID -> raidEngine?.let { re ->
                        inputController.onRaidTouchDragged(pointer, wx, wy, re) { parried, attacked ->
                            if (parried) {
                                audio.playSfx("sword_parry_clang")
                                audio.haptic(HapticKind.SWORD_PARRY)
                                audio.addTrauma(0.28f)
                            } else if (attacked) {
                                audio.playSfx("sword_hit_flesh")
                                audio.haptic(HapticKind.SWORD_HIT)
                                audio.addTrauma(0.22f)
                            } else {
                                audio.playSfx("sword_swing")
                            }
                        }
                    }
                    GamePhase.VIGNETTE_SIEGE -> siegeEngine?.let { inputController.onSiegeTouchDragged(pointer, wx, wy, it) }
                    else -> Unit
                }
                return true
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (startupSplash.isActive) return true
                when (phase) {
                    GamePhase.REALM_MAP -> inputController.onMapTouchUp(pointer) { fromId, toId ->
                        requestMarchOrSiege(fromId, toId)
                    }
                    GamePhase.VIGNETTE_JOUST -> joustEngine?.let { je ->
                        inputController.onJoustTouchUp(pointer, je, settings.joustQuickStrike) {
                            triggerJoustStrike()
                        }
                    }
                    GamePhase.VIGNETTE_RAID -> raidEngine?.let { inputController.onRaidTouchUp(pointer, it) }
                    GamePhase.VIGNETTE_SIEGE -> inputController.onSiegeTouchUp(pointer)
                    else -> Unit
                }
                return true
            }

            override fun keyDown(keycode: Int): Boolean {
                if (startupSplash.isActive) {
                    if (keycode == Input.Keys.ENTER || keycode == Input.Keys.SPACE || keycode == Input.Keys.BACK) {
                        startupSplash.skip()
                    }
                    return true
                }
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    handleBackKey()
                    return true
                }
                return false
            }
        }
    }

    override fun resize(width: Int, height: Int) {
        if (::viewport.isInitialized) {
            viewport.update(width, height, true)
        }
    }

    override fun resume() {
        systemReducedMotion = bridge.systemReducedMotionProvider()
        if (::audio.isInitialized) {
            audio.reducedMotion = settings.reducedMotion || systemReducedMotion
        }
        if (::mapPixmapRenderer.isInitialized) {
            mapPixmapRenderer.invalidateTexture()
        }
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val dt = rawDt.coerceIn(0f, 0.05f)
        pulseTime += dt
        if (statusBannerTimer > 0f) {
            statusBannerTimer -= dt
            if (statusBannerTimer <= 0f) statusBanner = null
        }

        audio.reducedMotion = settings.reducedMotion || systemReducedMotion

        if (startupSplash.isActive) {
            startupSplash.step(dt, audio.reducedMotion)
        }

        if (!startupSplash.isActive && activeModal == ActiveModal.NONE && phase != GamePhase.PAUSED) {
            stepSimulation(dt)
        }

        val joustCharging = phase == GamePhase.VIGNETTE_JOUST && joustEngine?.subPhase == JoustSubPhase.CHARGE
        val raidActive = phase == GamePhase.VIGNETTE_RAID && (raidEngine?.stage == RaidStage.CORRIDOR_DUEL || raidEngine?.stage == RaidStage.VAULT_LOOTING)
        audio.syncMusicAndLoops(phase, activeModal != ActiveModal.NONE, startupSplash.isActive, joustCharging, raidActive)

        audio.updateShake(dt, shakeOffset)

        Gdx.gl.glClearColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        camera.position.set(WORLD_W * 0.5f + shakeOffset[0], WORLD_H * 0.5f + shakeOffset[1], 0f)
        camera.update()
        batch.projectionMatrix = camera.combined
        shapes.projectionMatrix = camera.combined

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val leftX = camera.position.x - worldW * 0.5f - shakeOffset[0]
        val bottomY = camera.position.y - worldH * 0.5f - shakeOffset[1]
        val safe = computeSafeWorldInsets(worldW, worldH)
        syncVignetteRects(leftX, bottomY, worldW, worldH, safe)

        if (!startupSplash.isActive || startupSplash.isRevealingUnderlying) {
            renderScene(dt, leftX, bottomY, worldW, worldH, safe)
        }

        if (startupSplash.isActive) {
            renderStartupSplash(leftX, bottomY, worldW, worldH)
        }

        if (!firstFrameNotified) {
            firstFrameNotified = true
            bridge.onFirstFrameRendered()
        }
    }

    private fun renderScene(dt: Float, leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets) {
        val state = campaign
        val displayPhase = GameFlowController.displayPhaseFor(phase, phaseBeforePause)
        val sceneDt = if (phase == GamePhase.PAUSED || activeModal != ActiveModal.NONE) 0f else dt
        when (displayPhase) {
            GamePhase.REALM_MAP, GamePhase.PASS_CURTAIN, GamePhase.TURN_SUMMARY, GamePhase.PAUSED -> {
                if (state != null) {
                    val origin = inputController.mapDragOriginShire
                    val target = inputController.mapDragTargetShire
                    val preview = if (origin != null && target != null) {
                        if (lastPreviewCampaign !== state || lastPreviewOrigin != origin || lastPreviewTarget != target) {
                            lastPreviewCampaign = state
                            lastPreviewOrigin = origin
                            lastPreviewTarget = target
                            cachedBattlePreview = CampaignEngine.computeBattlePreview(state, state.activeHouseId, origin, target)
                        }
                        cachedBattlePreview
                    } else {
                        null
                    }
                    mapRenderer.render(
                        batch, shapes, font, state, selectedShireId,
                        origin, target,
                        preview, settings.highContrastBorders, pulseTime,
                    )
                }
            }
            GamePhase.VIGNETTE_JOUST -> joustEngine?.let { je ->
                vignetteRenderers.renderJoust(batch, shapes, font, je, leftX, bottomY, worldW, worldH, joustSpurRect, joustStrikeRect, joustAimBox)
            }
            GamePhase.VIGNETTE_RAID -> raidEngine?.let { re ->
                vignetteRenderers.renderRaid(batch, shapes, font, re, leftX, bottomY, worldW, worldH, raidRetreatRect, raidGuardRect, raidAdvanceRect, raidSwipePadRect, raidEscapeRect, raidChestRects, raidNobleRect, audio.reducedMotion)
            }
            GamePhase.VIGNETTE_SIEGE -> siegeEngine?.let { se ->
                vignetteRenderers.renderSiege(batch, shapes, font, se, sceneDt, leftX, bottomY, worldW, worldH, siegeLooseRect, siegeAngleMinus, siegeAnglePlus, siegePowerMinus, siegePowerPlus, siegeAmmoRects)
            }
            else -> Unit
        }

        hud.render(
            batch = batch,
            shapes = shapes,
            font = font,
            phase = phase,
            modal = activeModal,
            state = state,
            hasSavedCampaign = hasSavedCampaign,
            setupConfig = setupConfig,
            passPlayCount = passPlayCount,
            selectedShireId = selectedShireId,
            settings = settings,
            hallOfFame = hallOfFame,
            pendingBattlePrompt = pendingBattlePrompt,
            lastBattleOutcome = lastBattleOutcome,
            vignetteRulesTitle = vignetteRulesTitle,
            vignetteRulesLines = vignetteRulesLines,
            vignetteResult = vignetteResult,
            statusBanner = statusBanner,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            safe = safe,
        )
    }

    private fun renderStartupSplash(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = splashScratchColor.set(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, startupSplash.backdropAlpha)
        shapes.rect(leftX, bottomY, worldW, worldH)
        val cAlpha = startupSplash.contentAlpha
        if (cAlpha > 0.01f) {
            shapes.color = splashScratchColor.set(0.16f, 0.22f, 0.36f, cAlpha)
            shapes.rect(330f, 126f, 300f, 8f)
            shapes.color = splashScratchColor.set(GameUiPalette.ROYAL_GOLD.r, GameUiPalette.ROYAL_GOLD.g, GameUiPalette.ROYAL_GOLD.b, cAlpha)
            shapes.rect(330f, 126f, 300f * startupSplash.progress, 8f)
        }
        shapes.end()

        if (cAlpha > 0.01f) {
            val scale = startupSplash.contentScale
            val logoSize = 112f * scale
            batch.begin()
            batch.color = splashScratchColor.set(1f, 1f, 1f, cAlpha)
            batch.draw(sprites.happyPuppyLogo, 480f - logoSize * 0.5f, 290f, logoSize, logoSize)
            GameUiPrimitives.drawCenteredText(
                batch, font, splashLayout, "HAPPY PUPPY APPS PRESENTS",
                480f, 256f, fontScaleFactor * UiTypography.BODY,
                splashScratchColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, cAlpha),
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, splashLayout, "CROWN & LANCE",
                480f, 206f, fontScaleFactor * UiTypography.HERO * scale,
                splashScratchColor.set(GameUiPalette.ROYAL_GOLD.r, GameUiPalette.ROYAL_GOLD.g, GameUiPalette.ROYAL_GOLD.b, cAlpha),
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, splashLayout, "TAP TO SKIP",
                480f, 92f, fontScaleFactor * UiTypography.BODY,
                splashScratchColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, cAlpha),
            )
            batch.color = Color.WHITE
            batch.end()
        }
    }

    private fun stepSimulation(dt: Float) {
        when (phase) {
            GamePhase.VIGNETTE_JOUST -> joustEngine?.let { je ->
                val prevSub = je.subPhase
                je.step(dt)
                if (je.subPhase != prevSub && je.subPhase == JoustSubPhase.AIM_IMPACT) {
                    audio.playSfx("lance_couch")
                }
                if (je.subPhase == JoustSubPhase.ROUND_RESULT) {
                    je.startNextRound()
                } else if (je.subPhase == JoustSubPhase.MATCH_OVER && !joustResultCommitted) {
                    finishJoust()
                }
            }
            GamePhase.VIGNETTE_RAID -> raidEngine?.let { re ->
                val prevStage = re.stage
                re.step(dt)
                if (prevStage == RaidStage.CORRIDOR_DUEL && re.stage == RaidStage.VAULT_LOOTING) {
                    audio.playSfx("guard_fall")
                }
                if ((re.stage == RaidStage.COMPLETE_CAUGHT || re.stage == RaidStage.COMPLETE_ESCAPED) && !raidResultCommitted) {
                    finishRaidIfEnded()
                }
            }
            GamePhase.VIGNETTE_SIEGE -> siegeEngine?.let { se ->
                val impacted = se.step(dt)
                if (impacted) {
                    audio.playSfx(if (se.isKeepBreached) "wall_collapse" else "boulder_wall_crash")
                    audio.addTrauma(if (se.isKeepBreached) 0.7f else 0.45f)
                    audio.haptic(HapticKind.SIEGE_IMPACT)
                }
                if (se.outcome != SiegeOutcome.IN_PROGRESS && !siegeResultCommitted) {
                    finishSiege()
                }
            }
            else -> Unit
        }
    }

    private fun triggerJoustStrike() {
        val je = joustEngine ?: return
        val summary = je.pressStrike() ?: return
        if (summary.unhorsedVictory || je.matchWon == true) {
            audio.playSfx("knight_unhorsed")
            audio.playSfx("crowd_cheer")
            audio.addTrauma(0.75f)
            audio.haptic(HapticKind.LANCE_IMPACT)
        } else {
            audio.playSfx("shield_shatter")
            audio.addTrauma(0.4f)
            audio.haptic(HapticKind.LANCE_IMPACT)
        }
        if (je.subPhase == JoustSubPhase.ROUND_RESULT) {
            je.startNextRound()
        } else if (je.subPhase == JoustSubPhase.MATCH_OVER && !joustResultCommitted) {
            finishJoust()
        }
    }

    private fun finishJoust() {
        val je = joustEngine ?: return
        val cur = campaign ?: return
        joustResultCommitted = true
        val won = je.matchWon == true
        val updated = CampaignEngine.applyJoustOutcome(
            state = cur,
            challenger = je.playerHouse,
            rival = je.rivalHouse,
            wager = je.wager,
            challengerWon = won,
            foulDisqualified = je.foulDisqualified,
        )
        updateCampaign(updated)
        vignetteResult = VignetteResultBanner(
            title = if (won) "TOURNAMENT VICTORY!" else if (je.foulDisqualified) "FOUL! DISQUALIFIED" else "UNHORSED IN THE LISTS",
            subtitle = je.lastRoundSummary?.message ?: "Tilt concluded.",
            accentSuccess = won,
        )
        activeModal = ActiveModal.VIGNETTE_RESULT
    }

    private fun finishRaidIfEnded() {
        val re = raidEngine ?: return
        val cur = campaign ?: return
        if (raidResultCommitted) return
        raidResultCommitted = true
        val caught = re.stage == RaidStage.COMPLETE_CAUGHT
        if (caught) audio.playSfx("alarm_bell") else audio.playSfx("victory_fanfare")
        val updated = CampaignEngine.applyRaidOutcome(
            state = cur,
            raider = re.raiderHouse,
            target = re.targetHouse,
            goldLooted = re.goldLooted,
            nobleRescued = re.captiveNobleRescued,
            caughtByAlarm = caught,
        )
        updateCampaign(updated)
        vignetteResult = VignetteResultBanner(
            title = if (caught) "CAUGHT BY THE GARRISON!" else "CASTLE VAULT PLUNDERED!",
            subtitle = if (caught) "Alarm bells rang out; escaped empty-handed (-1 turn wounded)." else "Looted ${re.goldLooted}g" + if (re.captiveNobleRescued) " + Freed Noble (+1 Favor)!" else "!",
            accentSuccess = !caught,
        )
        activeModal = ActiveModal.VIGNETTE_RESULT
    }

    private fun deductSiegeSpecialAmmoGold(cost: Int) {
        if (cost <= 0) return
        val cur = campaign ?: return
        val houses = cur.houses.toMutableMap()
        val active = cur.activeHouse
        houses[active.id] = active.copy(gold = (active.gold - cost).coerceAtLeast(0))
        updateCampaign(cur.copy(houses = houses))
    }

    private fun finishSiege() {
        val se = siegeEngine ?: return
        val cur = campaign ?: return
        if (siegeResultCommitted) return
        siegeResultCommitted = true
        val surrendered = se.outcome == SiegeOutcome.MORALE_SURRENDER
        val breached = se.isKeepBreached
        val res = CampaignEngine.marchAndResolve(
            state = cur,
            attackerHouse = cur.activeHouseId,
            fromShireId = siegeFromShireId,
            toShireId = siegeToShireId,
            rng = rng,
            keepBreached = breached,
            defenderMoraleSurrendered = surrendered,
        )
        updateCampaign(res.state)
        val won = res.battleOutcome?.attackerWon == true
        if (won) audio.playSfx("victory_fanfare")
        vignetteResult = VignetteResultBanner(
            title = when {
                surrendered -> "KEEP SURRENDERS!"
                breached && won -> "WALL BREACHED & SHIRE TAKEN!"
                won -> "SHIRE STORMED!"
                else -> "SIEGE REPULSED"
            },
            subtitle = res.battleOutcome?.summary ?: se.lastImpactMessage,
            accentSuccess = won,
        )
        activeModal = ActiveModal.VIGNETTE_RESULT
    }

    private fun handleHudAction(action: HudAction) {
        when (action) {
            HudAction.ResumeCampaign -> {
                CrownSaveCodec.decodeCampaign(savedCampaignSnapshot)?.let { loaded ->
                    campaign = loaded
                    victoryRecordedForCampaign = loaded.victory != null
                    selectedShireId = loaded.activeHouse.homeShireId
                    phase = if (loaded.victory != null) GamePhase.CORONATION else GamePhase.REALM_MAP
                    activeModal = ActiveModal.NONE
                }
            }
            HudAction.OpenNewSoloSetup -> {
                passPlayCount = 1
                setupConfig = setupConfig.copy(humanHouses = listOf(HouseId.ASHFORD))
                phase = GamePhase.CAMPAIGN_SETUP
                activeModal = ActiveModal.NONE
            }
            HudAction.OpenPassPlaySetup -> {
                passPlayCount = 2
                setupConfig = setupConfig.copy(humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP))
                phase = GamePhase.CAMPAIGN_SETUP
                activeModal = ActiveModal.NONE
            }
            HudAction.OpenHallOfFame -> activeModal = ActiveModal.HALL_OF_FAME
            HudAction.OpenSettings -> applyNav(NavigationResult(GameFlowController.openSettings(navState())))
            HudAction.OpenAbout -> applyNav(NavigationResult(GameFlowController.openAbout(navState())))
            HudAction.BackToTitle -> {
                applyNav(GameFlowController.saveAndQuitToTitle())
            }
            HudAction.ToggleScale -> {
                val next = if (setupConfig.scale == CampaignScale.QUICK_CROWN) CampaignScale.GRAND_REALM else CampaignScale.QUICK_CROWN
                setupConfig = setupConfig.copy(scale = next)
            }
            HudAction.CycleDifficulty -> {
                val vals = Difficulty.entries
                setupConfig = setupConfig.copy(difficulty = vals[(setupConfig.difficulty.ordinal + 1) % vals.size])
            }
            HudAction.CyclePlayerCount -> {
                passPlayCount = if (passPlayCount >= 4) 1 else passPlayCount + 1
                val houses = HouseId.PLAYABLE.take(passPlayCount)
                setupConfig = setupConfig.copy(humanHouses = houses)
            }
            is HudAction.CycleSlotHouse -> {
                val current = setupConfig.humanHouses.toMutableList()
                while (current.size <= action.slotIndex) current.add(HouseId.PLAYABLE[current.size % HouseId.PLAYABLE.size])
                val curHouse = current[action.slotIndex]
                var nextIdx = (HouseId.PLAYABLE.indexOf(curHouse) + 1) % HouseId.PLAYABLE.size
                repeat(HouseId.PLAYABLE.size) {
                    val candidate = HouseId.PLAYABLE[nextIdx]
                    if (candidate !in current || candidate == curHouse) {
                        current[action.slotIndex] = candidate
                        setupConfig = setupConfig.copy(humanHouses = current)
                        return
                    }
                    nextIdx = (nextIdx + 1) % HouseId.PLAYABLE.size
                }
            }
            HudAction.StartConfiguredCampaign -> {
                rng = SplitMix64(System.currentTimeMillis() xor 0x1149L)
                val fresh = CampaignEngine.newCampaign(setupConfig.copy(seed = rng.nextLong()))
                victoryRecordedForCampaign = false
                updateCampaign(fresh)
                selectedShireId = fresh.activeHouse.homeShireId
                phase = GamePhase.REALM_MAP
                activeModal = ActiveModal.NONE
                audio.playSfx("horn_rally")
            }
            HudAction.DismissPrivacyCurtain -> {
                campaign?.let { updateCampaign(CampaignEngine.dismissPrivacyCurtain(it)) }
            }
            is HudAction.OpenModal -> {
                applyNav(NavigationResult(GameFlowController.openModal(navState(), action.modal)))
            }
            HudAction.CloseModal -> {
                applyNav(GameFlowController.closeModal(navState(), campaign != null))
                pendingBattlePrompt = null
            }
            is HudAction.Recruit -> {
                val cur = campaign ?: return
                val targetShire = selectedShireId?.takeIf { cur.shires[it]?.owner == cur.activeHouseId } ?: cur.activeHouse.homeShireId
                val res = CampaignEngine.recruitUnits(cur, cur.activeHouseId, targetShire, action.footmen, action.knights, action.catapults)
                if (res.success) {
                    updateCampaign(res.state)
                    audio.playSfx("march_drums")
                }
                showBanner(res.message)
            }
            HudAction.BuildKeep -> {
                val cur = campaign ?: return
                val targetShire = selectedShireId?.takeIf { cur.shires[it]?.owner == cur.activeHouseId } ?: cur.activeHouse.homeShireId
                val res = CampaignEngine.buildStoneKeep(cur, cur.activeHouseId, targetShire)
                if (res.success) {
                    updateCampaign(res.state)
                    audio.playSfx("keep_built")
                }
                showBanner(res.message)
            }
            HudAction.HireScout -> {
                val cur = campaign ?: return
                val res = CampaignEngine.hireBriarwoodScout(cur, cur.activeHouseId)
                if (res.success) {
                    updateCampaign(res.state)
                    audio.playSfx("gold_coins")
                }
                showBanner(res.message)
            }
            is HudAction.SelectDiplomacyTarget -> hud.selectedDiplomacyTarget = action.target
            is HudAction.SelectJoustRival -> hud.selectedJoustRival = action.rival
            is HudAction.DiplomacyTruce -> {
                val cur = campaign ?: return
                val out = DiplomacySystem.proposeTruce(cur, cur.activeHouseId, action.target)
                updateCampaign(out.state)
                if (out.result == DiplomacyActionResultKind.ACCEPTED) audio.playSfx("diplomacy_seal")
                showBanner(out.message)
            }
            is HudAction.DiplomacyTribute -> {
                val cur = campaign ?: return
                val out = DiplomacySystem.demandTribute(cur, cur.activeHouseId, action.target)
                updateCampaign(out.state)
                if (out.result == DiplomacyActionResultKind.ACCEPTED) audio.playSfx("gold_coins")
                showBanner(out.message)
            }
            is HudAction.DiplomacyGift -> {
                val cur = campaign ?: return
                val out = DiplomacySystem.offerAllianceGift(cur, cur.activeHouseId, action.target)
                updateCampaign(out.state)
                audio.playSfx("diplomacy_seal")
                showBanner(out.message)
            }
            is HudAction.UseBriarwood -> {
                val cur = campaign ?: return
                val res = CampaignEngine.spendBriarwoodFavor(cur, cur.activeHouseId, action.power)
                if (res.success) {
                    updateCampaign(res.state)
                    audio.playSfx("horn_rally")
                }
                showBanner(res.message)
                activeModal = ActiveModal.NONE
            }
            is HudAction.StartJoust -> {
                val cur = campaign ?: return
                if (cur.actionTakenThisTurn) {
                    showBanner("Turn action already taken. Tap END TURN.")
                    activeModal = ActiveModal.NONE
                    return
                }
                joustEngine = JoustEngine(cur.activeHouseId, action.rival, action.wager, cur.season, rng.nextLong())
                joustWagerTarget = action.rival
                joustResultCommitted = false
                phase = GamePhase.VIGNETTE_JOUST
                if (!vignetteRulesShownForJoust) {
                    vignetteRulesShownForJoust = true
                    vignetteRulesTitle = "GRAND JOUST RULES"
                    vignetteRulesLines = listOf(
                        "1. Tap SPUR on the beat during the charge to build lance speed.",
                        "2. Drag the Lance Reticule onto the Rival's Helm Crest or Shield.",
                        "3. Tap STRIKE inside the Golden Impact Ring to unhorse your foe!",
                    )
                    activeModal = ActiveModal.VIGNETTE_RULES
                } else {
                    activeModal = ActiveModal.NONE
                }
            }
            is HudAction.StartRaid -> {
                val cur = campaign ?: return
                if (cur.actionTakenThisTurn) {
                    showBanner("Turn action already taken. Tap END TURN.")
                    activeModal = ActiveModal.NONE
                    return
                }
                if (cur.activeHouse.woundedTurns > 0) {
                    showBanner("Your champion is wounded and recovering this turn.")
                    activeModal = ActiveModal.NONE
                    return
                }
                val targetShire = cur.shires.values.firstOrNull { it.owner == action.rival && it.hasKeep }
                    ?: cur.shires.values.firstOrNull { it.owner == action.rival }
                val tHouse = cur.houses.getValue(action.rival)
                raidEngine = RaidEngine(
                    raiderHouse = cur.activeHouseId,
                    targetHouse = action.rival,
                    targetHasKeep = targetShire?.hasKeep == true,
                    targetTreasury = tHouse.gold,
                    season = cur.season,
                    hasScout = cur.activeHouse.scouts > 0,
                    vaultGuideActive = cur.activeHouse.vaultGuideArmed,
                    seed = rng.nextLong(),
                )
                raidResultCommitted = false
                phase = GamePhase.VIGNETTE_RAID
                if (!vignetteRulesShownForRaid) {
                    vignetteRulesShownForRaid = true
                    vignetteRulesTitle = "NIGHT CASTLE RAID"
                    vignetteRulesLines = listOf(
                        "1. Use RETREAT / GUARD / ADVANCE on the left; swipe on the right pad.",
                        "2. Match enemy High/Mid/Low telegraphs to Parry and open a Riposte!",
                        "3. Defeat guards, crack Treasury Chests, free captives, and tap ESCAPE.",
                    )
                    activeModal = ActiveModal.VIGNETTE_RULES
                } else {
                    activeModal = ActiveModal.NONE
                }
            }
            is HudAction.ConfirmMarch -> {
                val cur = campaign ?: return
                activeModal = ActiveModal.NONE
                pendingBattlePrompt = null
                val res = CampaignEngine.marchAndResolve(cur, cur.activeHouseId, action.fromShireId, action.toShireId, rng)
                updateCampaign(res.state)
                lastBattleOutcome = res.battleOutcome
                if (res.battleOutcome?.attackerWon == true) {
                    audio.playSfx("victory_fanfare")
                    audio.haptic(HapticKind.VICTORY)
                } else {
                    audio.playSfx("march_drums")
                }
                if (res.state.victory != null) {
                    phase = GamePhase.CORONATION
                } else if (res.battleOutcome != null) {
                    activeModal = ActiveModal.BATTLE_RESULT
                }
            }
            is HudAction.LaunchSiege -> launchSiegeVignette(action.fromShireId, action.toShireId)
            HudAction.EndTurn -> endCurrentTurnAndRunAi()
            HudAction.ResumeFromPause -> {
                applyNav(NavigationResult(GameFlowController.resumeFromPause(navState(), campaign != null)))
            }
            HudAction.SaveAndQuitToTitle -> {
                commitSaveSnapshot()
                applyNav(GameFlowController.saveAndQuitToTitle())
            }
            is HudAction.ToggleSetting -> toggleSetting(action.index)
            HudAction.RequestResetSave -> applyNav(NavigationResult(GameFlowController.requestResetSave(navState())))
            HudAction.ConfirmResetSave -> {
                campaign = null
                savedCampaignSnapshot = ""
                hasSavedCampaign = false
                store.putString(KEY_CAMPAIGN, "")
                store.flush()
                applyNav(GameFlowController.confirmResetSave(navState()))
                showBanner("Saved campaign cleared.")
            }
            HudAction.OpenPrivacyPolicy -> bridge.onOpenPrivacyPolicy()
            HudAction.RateApp -> bridge.onRateApp()
            HudAction.DismissVignetteRules -> activeModal = ActiveModal.NONE
            HudAction.DismissVignetteResult -> {
                applyNav(GameFlowController.dismissVignetteResult(campaign?.victory != null))
            }
            HudAction.RaidTapParryHigh -> raidEngine?.attemptDirectionalParry(DuelHeight.HIGH)
            HudAction.RaidTapParryMid -> raidEngine?.attemptDirectionalParry(DuelHeight.MID)
            HudAction.RaidTapParryLow -> raidEngine?.attemptDirectionalParry(DuelHeight.LOW)
        }
    }

    private fun requestMarchOrSiege(fromId: Int, toId: Int) {
        val cur = campaign ?: return
        val toShire = cur.shires.getValue(toId)
        if (toShire.owner == cur.activeHouseId) {
            val res = CampaignEngine.transferGarrison(cur, cur.activeHouseId, fromId, toId)
            if (res.success) {
                updateCampaign(res.state)
                audio.playSfx("march_drums")
            }
            showBanner(res.message)
            return
        }
        val fromShire = cur.shires.getValue(fromId)
        if (toShire.hasKeep && toShire.owner != null && fromShire.garrison.catapults > 0) {
            launchSiegeVignette(fromId, toId)
            return
        }
        val preview = CampaignEngine.computeBattlePreview(cur, cur.activeHouseId, fromId, toId)
        if (settings.confirmActions) {
            pendingBattlePrompt = PendingBattlePrompt(fromId, toId, preview)
            activeModal = ActiveModal.BATTLE_CONFIRM
        } else {
            handleHudAction(HudAction.ConfirmMarch(fromId, toId))
        }
    }

    private fun launchSiegeVignette(fromId: Int, toId: Int) {
        val cur = campaign ?: return
        val fromShire = cur.shires.getValue(fromId)
        val toShire = cur.shires.getValue(toId)
        siegeFromShireId = fromId
        siegeToShireId = toId
        siegeEngine = SiegeEngine(
            catapultCount = fromShire.garrison.catapults,
            season = cur.season,
            defenderGarrisonCount = toShire.garrison.totalUnits,
            seed = rng.nextLong(),
        )
        siegeResultCommitted = false
        phase = GamePhase.VIGNETTE_SIEGE
        if (!vignetteRulesShownForSiege) {
            vignetteRulesShownForSiege = true
            vignetteRulesTitle = "FORTRESS SIEGE"
            vignetteRulesLines = listOf(
                "1. Drag across open sky or tap -1/+1 Angle and -5/+5 Power steppers.",
                "2. Check Wind Banner & previous-shot ghost dot; pick Boulder, Fire Pot, or Morale.",
                "3. Tap LOOSE! to breach the Stone Keep or break Garrison Morale!",
            )
            activeModal = ActiveModal.VIGNETTE_RULES
        } else {
            activeModal = ActiveModal.NONE
        }
    }

    private fun endCurrentTurnAndRunAi() {
        var cur = campaign ?: return
        cur = CampaignEngine.endTurn(cur, rng)
        var safety = 0
        while (cur.victory == null && !cur.activeHouse.isHuman && safety < 24) {
            cur = LordAiSystem.executeAiTurn(cur, cur.activeHouseId, rng)
            cur = CampaignEngine.endTurn(cur, rng)
            safety++
        }
        if (cur.victory == null && !cur.activeHouse.isHuman) {
            cur = CampaignEngine.evaluateVictory(cur)
        }
        updateCampaign(cur)
        selectedShireId = cur.activeHouse.homeShireId
        if (cur.victory != null) {
            phase = GamePhase.CORONATION
            audio.playSfx("victory_fanfare")
        } else if (!cur.pendingPrivacyCurtain && !settings.autoFastForwardAi) {
            activeModal = ActiveModal.TURN_SUMMARY
        }
    }

    private fun updateCampaign(next: CampaignState) {
        campaign = next
        if (next.victory != null && !victoryRecordedForCampaign) {
            victoryRecordedForCampaign = true
            val v = next.victory!!
            val winnerHouse = next.houses.getValue(v.winner)
            if (winnerHouse.isHuman) {
                hallOfFame = (hallOfFame + HallOfFameEntry(
                    houseId = v.winner,
                    scale = next.scale,
                    difficulty = next.difficulty,
                    turns = next.turnNumber,
                    fame = winnerHouse.fame,
                    score = v.score,
                    reason = v.reason,
                )).sortedByDescending { it.score }.take(10)
                store.putString(KEY_HALL_OF_FAME, CrownSaveCodec.encodeHallOfFame(hallOfFame))
            }
        }
        commitSaveSnapshot()
    }

    private fun commitSaveSnapshot() {
        val cur = campaign ?: return
        val encoded = CrownSaveCodec.encodeCampaign(cur)
        savedCampaignSnapshot = encoded
        hasSavedCampaign = true
        store.putString(KEY_CAMPAIGN, encoded)
        store.flush()
    }

    private fun toggleSetting(index: Int) {
        settings = when (index) {
            0 -> settings.copy(musicEnabled = !settings.musicEnabled)
            1 -> settings.copy(soundEnabled = !settings.soundEnabled)
            2 -> settings.copy(hapticsEnabled = !settings.hapticsEnabled)
            3 -> settings.copy(confirmActions = !settings.confirmActions)
            4 -> settings.copy(autoFastForwardAi = !settings.autoFastForwardAi)
            5 -> settings.copy(joustQuickStrike = !settings.joustQuickStrike)
            6 -> settings.copy(raidTapAssist = !settings.raidTapAssist)
            7 -> settings.copy(reducedMotion = !settings.reducedMotion)
            else -> settings.copy(highContrastBorders = !settings.highContrastBorders)
        }
        audio.applySettings(settings, systemReducedMotion)
        store.putString(KEY_SETTINGS, CrownSaveCodec.encodeSettings(settings))
        store.flush()
    }

    private fun showBanner(msg: String) {
        statusBanner = msg
        statusBannerTimer = 3.2f
    }

    private fun navState(): NavigationState =
        NavigationState(phase, phaseBeforePause, activeModal, modalBeforePause)

    private fun applyNav(res: NavigationResult) {
        phase = res.state.phase
        phaseBeforePause = res.state.phaseBeforePause
        activeModal = res.state.activeModal
        modalBeforePause = res.state.modalBeforePause
        if (res.clearVignetteEngines) {
            vignetteResult = null
            joustEngine = null
            raidEngine = null
            siegeEngine = null
            pendingBattlePrompt = null
        }
        if (res.dismissVignetteResult) {
            val cur = campaign
            phase = if (cur?.victory != null) GamePhase.CORONATION else GamePhase.REALM_MAP
        }
        if (res.stopLoops) {
            audio.stopLoops()
        }
        if (res.exitApp) {
            Gdx.app.exit()
        }
    }

    private fun handleBackKey() {
        applyNav(GameFlowController.handleBackKey(navState(), campaign != null))
    }

    override fun pause() {
        audio.stopAll()
        inputController.clearAllPointers()
        commitSaveSnapshot()
        applyNav(NavigationResult(GameFlowController.onSystemPause(navState())))
    }

    override fun dispose() {
        commitSaveSnapshot()
        sprites.dispose()
        mapPixmapRenderer.dispose()
        audio.dispose()
        font.dispose()
        batch.dispose()
        shapes.dispose()
    }

    private fun computeSafeWorldInsets(worldW: Float, worldH: Float): SafeInsets {
        val raw = bridge.safeInsetsPxProvider()
        val gw = Gdx.graphics.width.coerceAtLeast(1)
        val gh = Gdx.graphics.height.coerceAtLeast(1)
        if (raw.left != lastRawSafeL ||
            raw.top != lastRawSafeT ||
            raw.right != lastRawSafeR ||
            raw.bottom != lastRawSafeB ||
            worldW != lastSafeWorldW ||
            worldH != lastSafeWorldH ||
            gw != lastSafeGfxW ||
            gh != lastSafeGfxH
        ) {
            lastRawSafeL = raw.left
            lastRawSafeT = raw.top
            lastRawSafeR = raw.right
            lastRawSafeB = raw.bottom
            lastSafeWorldW = worldW
            lastSafeWorldH = worldH
            lastSafeGfxW = gw
            lastSafeGfxH = gh
            cachedSafeWorldInsets = SafeInsets(
                left = (raw.left / gw.toFloat()) * worldW,
                top = (raw.top / gh.toFloat()) * worldH,
                right = (raw.right / gw.toFloat()) * worldW,
                bottom = (raw.bottom / gh.toFloat()) * worldH,
            )
        }
        return cachedSafeWorldInsets
    }

    private fun syncVignetteRects(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets) {
        if (leftX == lastLayoutLeft &&
            bottomY == lastLayoutBottom &&
            worldW == lastLayoutW &&
            worldH == lastLayoutH &&
            safe.left == lastLayoutSafeL &&
            safe.top == lastLayoutSafeT &&
            safe.right == lastLayoutSafeR &&
            safe.bottom == lastLayoutSafeB
        ) {
            return
        }
        lastLayoutLeft = leftX
        lastLayoutBottom = bottomY
        lastLayoutW = worldW
        lastLayoutH = worldH
        lastLayoutSafeL = safe.left
        lastLayoutSafeT = safe.top
        lastLayoutSafeR = safe.right
        lastLayoutSafeB = safe.bottom

        val jl = VignetteLayoutCalculator.computeJoust(leftX, bottomY, worldW, worldH, safe)
        joustSpurRect.set(jl.spur)
        joustStrikeRect.set(jl.strike)
        joustAimBox.set(jl.aimBox)

        val rl = VignetteLayoutCalculator.computeRaid(leftX, bottomY, worldW, worldH, safe)
        raidRetreatRect.set(rl.retreat)
        raidGuardRect.set(rl.guard)
        raidAdvanceRect.set(rl.advance)
        raidSwipePadRect.set(rl.swipePad)
        raidEscapeRect.set(rl.escape)
        for (i in 0 until raidChestRects.size) {
            raidChestRects[i].set(rl.chests[i])
        }
        raidNobleRect.set(rl.noble)

        val sl = VignetteLayoutCalculator.computeSiege(leftX, bottomY, worldW, worldH, safe)
        for (i in 0 until siegeAmmoRects.size) {
            siegeAmmoRects[i].set(sl.ammo[i])
        }
        siegeAngleMinus.set(sl.angleMinus)
        siegeAnglePlus.set(sl.anglePlus)
        siegePowerMinus.set(sl.powerMinus)
        siegePowerPlus.set(sl.powerPlus)
        siegeLooseRect.set(sl.loose)
    }

    companion object {
        const val WORLD_W = 960f
        const val WORLD_H = 540f
        private const val KEY_SETTINGS = "settings_v1"
        private const val KEY_CAMPAIGN = "campaign_v1"
        private const val KEY_HALL_OF_FAME = "hof_v1"
    }
}
