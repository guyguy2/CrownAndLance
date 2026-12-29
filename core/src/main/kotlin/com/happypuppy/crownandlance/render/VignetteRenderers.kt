package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.crownandlance.sim.ArcheryEngine
import com.happypuppy.crownandlance.sim.ArcheryHitRing
import com.happypuppy.crownandlance.sim.BallistaBoltKind
import com.happypuppy.crownandlance.sim.BallistaEnemyKind
import com.happypuppy.crownandlance.sim.BallistaEngine
import com.happypuppy.crownandlance.sim.BattleOrder
import com.happypuppy.crownandlance.sim.DuelHeight
import com.happypuppy.crownandlance.sim.EnemyBehavior
import com.happypuppy.crownandlance.sim.FieldBattleEngine
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.JoustEngine
import com.happypuppy.crownandlance.sim.JoustHitZone
import com.happypuppy.crownandlance.sim.JoustSubPhase
import com.happypuppy.crownandlance.sim.RaidEngine
import com.happypuppy.crownandlance.sim.RaidStage
import com.happypuppy.crownandlance.sim.RaidWalkKinematics
import com.happypuppy.crownandlance.sim.SiegeAmmoType
import com.happypuppy.crownandlance.sim.SiegeEngine
import com.happypuppy.crownandlance.sim.WalkPose
import com.happypuppy.crownandlance.ui.CrownUiIcons
import com.happypuppy.crownandlance.ui.GameUiPalette
import com.happypuppy.crownandlance.ui.GameUiPrimitives
import com.happypuppy.crownandlance.ui.HitRect
import com.happypuppy.crownandlance.ui.UiTypography
import java.util.EnumMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class VignetteRenderers(
    private val sprites: CrownSprites,
    private val fontScaleFactor: Float,
) {
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val hudSb = StringBuilder(64)
    private val sulfurColor = Color(0.95f, 0.85f, 0.25f, 1f)
    private val joustGroundColor = Color(0.04f, 0.06f, 0.11f, 0.72f)
    private val impactGlowColor = Color(0.961f, 0.620f, 0.043f, 0.35f)
    private val impactInnerColor = Color(0.067f, 0.094f, 0.173f, 0.72f)
    private val aimBackdropColor = Color(0.067f, 0.094f, 0.173f, 0.55f)
    private val riposteHaloColor = Color(0.133f, 0.827f, 0.933f, 0.35f)
    private val siegeGroundColor = Color(0.06f, 0.09f, 0.14f, 0.78f)
    private val aimStubColor = Color(0.133f, 0.827f, 0.933f, 0.78f)
    private val ghostDotColor = Color(0.961f, 0.620f, 0.043f, 0.72f)
    private val knightShadowColor = Color(0.03f, 0.04f, 0.07f, 0.52f)
    private val boltShaftColor = Color(0.86f, 0.80f, 0.66f, 1f)
    private val boltIronColor = Color(0.88f, 0.94f, 0.99f, 1f)
    private val boltPierceGlow = Color(0.133f, 0.827f, 0.933f, 0.85f)
    private val flashTintColor = Color(1f, 0.45f, 0.45f, 1f)
    private val houseColors = EnumMap<HouseId, Color>(HouseId::class.java).apply {
        HouseId.entries.forEach { put(it, Color.valueOf(it.colorHex)) }
    }
    private val heroWalkPose = WalkPose()
    private val enemyWalkPose = WalkPose()

    // Pooled trail particles (zero per-frame allocation)
    private val trailX = FloatArray(MAX_TRAIL)
    private val trailY = FloatArray(MAX_TRAIL)
    private val trailAlpha = FloatArray(MAX_TRAIL)
    private var trailHead = 0

    fun drawCoverBackdrop(
        batch: SpriteBatch,
        tex: Texture,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        tint: Float = 0.90f,
    ) {
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        batch.color = scratchColor.set(tint, tint, tint, 1f)
        batch.draw(
            tex,
            leftX + (worldW - drawW) * 0.5f,
            bottomY + (worldH - drawH) * 0.5f,
            drawW,
            drawH,
        )
        batch.color = Color.WHITE
    }

    fun renderJoust(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: JoustEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        spurRect: HitRect,
        strikeRect: HitRect,
        aimBox: HitRect,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgJoustLists, leftX, bottomY, worldW, worldH, 0.88f)
        batch.end()

        // Ground shadow strip & tilt barrier highlight
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = joustGroundColor
        shapes.rect(leftX, bottomY, worldW, 144f)

        if (engine.subPhase == JoustSubPhase.CHARGE) {
            // Draw charging knights converging
            shapes.end()
            val close = 1f - engine.distanceNormalized
            val playerX = 110f + close * 230f
            val rivalX = 720f - close * 230f
            val bounce = sin(engine.roundElapsed * 18f) * 4f
            batch.begin()
            batch.draw(sprites.joustKnightPlayer, playerX, 175f + bounce, 148f, 148f)
            batch.draw(sprites.joustKnightRival, rivalX, 175f - bounce, 148f, 148f)
            batch.end()
        } else {
            // Aiming / Impact close-up target silhouette on right/center arena
            val cx = aimBox.x + aimBox.w * 0.5f
            val cy = aimBox.y + aimBox.h * 0.5f
            // Impact timing ring
            if (engine.impactRingActive) {
                shapes.color = impactGlowColor
                shapes.circle(cx, cy, 118f)
                shapes.color = GameUiPalette.ROYAL_GOLD
                shapes.circle(cx, cy, 98f)
                shapes.color = impactInnerColor
                shapes.circle(cx, cy, 90f)
            } else {
                shapes.color = aimBackdropColor
                shapes.circle(cx, cy, 102f)
            }
            shapes.end()

            val scaleTarget = 1.0f + (1f - engine.distanceNormalized) * 0.25f
            batch.begin()
            batch.draw(
                sprites.joustTargetShield,
                cx + JoustEngine.SHIELD_CENTER_X * 1.1f - 52f * scaleTarget,
                cy + JoustEngine.SHIELD_CENTER_Y * 1.1f - 52f * scaleTarget,
                104f * scaleTarget,
                104f * scaleTarget,
            )
            batch.draw(
                sprites.joustTargetHelm,
                cx + JoustEngine.HELM_CENTER_X * 1.1f - 38f * scaleTarget,
                cy + JoustEngine.HELM_CENTER_Y * 1.1f - 36f * scaleTarget,
                76f * scaleTarget,
                76f * scaleTarget,
            )

            val rx = cx + engine.effectiveX * 1.1f
            val ry = cy + engine.effectiveY * 1.1f
            batch.draw(sprites.joustLanceFirstPerson, rx - 95f, ry - 95f, 106f, 106f)
            if (engine.lastRoundSummary?.playerZone == JoustHitZone.SHIELD_BOSS ||
                engine.lastRoundSummary?.unhorsedVictory == true
            ) {
                batch.draw(sprites.joustShatterSplinters, cx - 44f, cy - 32f, 88f, 88f)
            }
            batch.end()

            // Crisp reticule crosshair
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            val rx2 = cx + engine.effectiveX * 1.1f
            val ry2 = cy + engine.effectiveY * 1.1f
            shapes.color = if (engine.impactRingActive) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
            shapes.rectLine(rx2 - 14f, ry2, rx2 + 14f, ry2, 3f)
            shapes.rectLine(rx2, ry2 - 14f, rx2, ry2 + 14f, 3f)
            shapes.circle(rx2, ry2, 5f)
            shapes.end()
        }

        // Joust Bottom Controls (SPUR + STRIKE + Momentum Bar)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val spurFill = if (engine.spurPulseActive) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_ELEVATED
        val spurBorder = if (engine.spurPulseActive) GameUiPalette.ROYAL_GOLD else GameUiPalette.BORDER_SUBTLE
        GameUiPrimitives.drawButton(shapes, spurRect, spurFill, spurBorder, 16f)

        val strikeActive = engine.subPhase == JoustSubPhase.AIM_IMPACT
        val strikeFill = when {
            strikeActive && engine.impactRingActive -> GameUiPalette.ROYAL_GOLD
            strikeActive -> GameUiPalette.ACCENT_PRIMARY
            else -> GameUiPalette.SURFACE_CARD
        }
        val strikeContentColor = if (strikeActive) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawButton(shapes, strikeRect, strikeFill, GameUiPalette.BORDER_SUBTLE, 14f)
        CrownUiIcons.drawReticleIcon(
            shapes,
            strikeRect.x + 28f,
            strikeRect.y + strikeRect.h * 0.5f,
            strikeContentColor,
            strikeFill,
            scale = 0.88f,
        )

        // Momentum meter (cleanly positioned between SPUR/STRIKE and clear of bottom safe inset)
        val meterX = spurRect.x + spurRect.w + 20f
        val meterW = (strikeRect.x - 20f - meterX).coerceAtLeast(240f)
        val meterY = spurRect.y + 34f
        drawCardBox(shapes, meterX, meterY, meterW, 28f, radius = 10f)
        val fillRatio = ((engine.chargeMomentum - 1f) / (JoustEngine.MAX_MOMENTUM - 1f)).coerceIn(0f, 1f)
        shapes.color = if (engine.spurPulseActive) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
        shapes.rect(meterX + 8f, meterY + 6f, (meterW - 16f) * (0.15f + fillRatio * 0.85f), 16f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.joustSpurEmblem, spurRect.x + (spurRect.w - 44f) * 0.5f, spurRect.y + 40f, 44f, 44f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SPUR",
            spurRect.x + spurRect.w * 0.5f, spurRect.y + 22f,
            fontScaleFactor * UiTypography.BUTTON,
            if (engine.spurPulseActive) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
            maxWidth = spurRect.w - 12f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            if (engine.impactRingActive) "STRIKE!" else "STRIKE",
            strikeRect.x + 48f + (strikeRect.w - 56f) * 0.5f, strikeRect.y + strikeRect.h * 0.5f,
            fontScaleFactor * UiTypography.CTA,
            strikeContentColor,
            maxWidth = strikeRect.w - 56f,
        )
        val centerHudX = meterX + meterW * 0.5f
        hudSb.setLength(0)
        hudSb.append("TILT ").append(engine.roundNumber)
            .append("/3  |  SCORE ").append(engine.playerScore)
            .append(" - ").append(engine.rivalScore)
            .append("  |  SPEED ")
        val m100 = (engine.chargeMomentum * 100f + 0.5f).toInt()
        hudSb.append(m100 / 100).append('.')
            .append((m100 / 10) % 10)
            .append(m100 % 10).append('x')
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            hudSb.toString(),
            centerHudX, spurRect.y + 82f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            maxWidth = meterW + 24f,
            shadow = true,
        )
        val hintText = when (engine.subPhase) {
            JoustSubPhase.CHARGE -> if (engine.spurPulseActive) "TAP SPUR NOW!" else "Match the beat to build lance speed"
            JoustSubPhase.AIM_IMPACT -> if (engine.impactRingActive) "GOLDEN RING - TAP STRIKE!" else "Drag reticule onto Helm or Shield"
            else -> engine.lastRoundSummary?.message ?: ""
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, hintText,
            centerHudX, spurRect.y + 12f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_WARN,
            maxWidth = meterW + 24f,
            shadow = true,
        )
        batch.end()
    }

    fun renderRaid(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: RaidEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        retreatRect: HitRect,
        guardRect: HitRect,
        advanceRect: HitRect,
        swipePadRect: HitRect,
        escapeRect: HitRect,
        chestRects: List<HitRect>,
        nobleRect: HitRect,
        reducedMotion: Boolean = false,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgRaidHall, leftX, bottomY, worldW, worldH, 0.86f)
        batch.end()

        val floorY = 148f
        fun simToWorldX(sx: Float): Float = 140f + (sx / RaidEngine.CORRIDOR_WIDTH) * 680f

        if (engine.stage == RaidStage.CORRIDOR_DUEL) {
            val heroWx = simToWorldX(engine.heroX)
            val enemy = engine.currentEnemy
            val enemyWx = if (enemy != null) simToWorldX(enemy.x) else 650f

            val heroRig = if (engine.isGuarding) sprites.raidHeroParryRig else sprites.raidHeroIdleRig
            RaidWalkKinematics.computePose(
                walkPhase = engine.heroWalkPhase,
                walkBlend = engine.heroWalkBlend,
                velocityX = engine.heroVelocityX,
                facingSign = heroRig.facingSign,
                neutralBackThighDeg = heroRig.neutralBackThighDeg,
                neutralBackShinDeg = heroRig.neutralBackShinDeg,
                neutralFrontThighDeg = heroRig.neutralFrontThighDeg,
                neutralFrontShinDeg = heroRig.neutralFrontShinDeg,
                reducedMotion = reducedMotion,
                out = heroWalkPose,
            )

            val enemyRig = if (enemy?.isBaronChampion == true) sprites.raidBaronRig else sprites.raidGuardRig
            if (enemy != null) {
                RaidWalkKinematics.computePose(
                    walkPhase = enemy.walkPhase,
                    walkBlend = enemy.walkBlend,
                    velocityX = enemy.velocityX,
                    facingSign = enemyRig.facingSign,
                    neutralBackThighDeg = enemyRig.neutralBackThighDeg,
                    neutralBackShinDeg = enemyRig.neutralBackShinDeg,
                    neutralFrontThighDeg = enemyRig.neutralFrontThighDeg,
                    neutralFrontShinDeg = enemyRig.neutralFrontShinDeg,
                    reducedMotion = reducedMotion,
                    out = enemyWalkPose,
                )
            }

            // Ground shadows, Telegraph & Riposte halo
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.color = knightShadowColor
            val heroShadowHalfW = 36f * heroWalkPose.shadowScaleX
            shapes.ellipse(heroWx - heroShadowHalfW, floorY - 5f, heroShadowHalfW * 2f, 11f, 20)
            if (enemy != null) {
                val enemyShadowHalfW = (if (enemy.isBaronChampion) 40f else 34f) * enemyWalkPose.shadowScaleX
                shapes.ellipse(enemyWx - enemyShadowHalfW, floorY - 5f, enemyShadowHalfW * 2f, 11f, 20)
            }
            if (engine.riposteWindowTimer > 0f) {
                shapes.color = riposteHaloColor
                shapes.circle(heroWx + 55f, floorY + 75f, 56f)
            }
            if (enemy != null && enemy.behavior == EnemyBehavior.TELEGRAPH) {
                val teleY = when (enemy.telegraphHeight) {
                    DuelHeight.HIGH -> floorY + 120f
                    DuelHeight.MID -> floorY + 75f
                    DuelHeight.LOW -> floorY + 34f
                }
                shapes.color = GameUiPalette.ACCENT_DANGER
                shapes.circle(enemyWx - 20f, teleY, 20f)
                shapes.color = GameUiPalette.ROYAL_GOLD
                shapes.circle(enemyWx - 20f, teleY, 10f)
            }
            shapes.end()

            batch.begin()
            if (engine.heroSlashTimer > 0f) {
                batch.draw(sprites.raidHeroSlash, heroWx - 64f, floorY + heroWalkPose.bodyBobY * 0.5f, 169f, 144f)
            } else {
                drawAnimatedKnight(batch, heroRig, heroWx, floorY, heroWalkPose)
            }
            if (enemy != null) {
                drawAnimatedKnight(batch, enemyRig, enemyWx, floorY, enemyWalkPose)
                if (enemy.behavior == EnemyBehavior.TELEGRAPH) {
                    GameUiPrimitives.drawCenteredText(
                        batch, font, layout,
                        "PARRY ${enemy.telegraphHeight.name}!",
                        enemyWx, floorY + 168f, fontScaleFactor * UiTypography.TITLE, GameUiPalette.ACCENT_DANGER,
                        shadow = true,
                    )
                }
            }
            batch.end()
        } else if (engine.stage == RaidStage.VAULT_LOOTING) {
            batch.begin()
            engine.chests.forEachIndexed { idx, chest ->
                val rect = chestRects[idx]
                val tex = if (chest.opened) sprites.raidChestOpen else sprites.raidChestClosed
                batch.draw(tex, rect.x, rect.y, rect.w, rect.h)
            }
            if (!engine.captiveNobleRescued) {
                batch.draw(sprites.raidCaptiveNoble, nobleRect.x, nobleRect.y, nobleRect.w, nobleRect.h)
            }
            batch.end()
        }

        // HUD Meters + Touch Deck
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Hero HP & Stamina
        drawCardBox(shapes, 20f, 404f, 248f, 70f, radius = 10f)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.rect(32f, 430f, 224f * (engine.heroHp / 100f), 12f)
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.rect(32f, 412f, 224f * (engine.heroStamina / 100f), 10f)

        // Alarm Bell Progress
        drawCardBox(shapes, 298f, 410f, 364f, 60f, radius = 10f)
        shapes.color = if (engine.alarmProgress > 0.75f) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
        shapes.rect(312f, 420f, 336f * engine.alarmProgress, 14f)

        // Enemy HP (positioned below the 64u top-right Pause button)
        val enemy = engine.currentEnemy
        if (enemy != null) {
            drawCardBox(shapes, 688f, 392f, 250f, 68f, radius = 10f)
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.rect(700f, 408f, 226f * (enemy.hp.toFloat() / enemy.maxHp), 14f)
        }

        // Bottom controls (icon-only retreat, shield guard, advance)
        GameUiPrimitives.drawButton(shapes, retreatRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        CrownUiIcons.drawBackArrowIcon(shapes, retreatRect.x + retreatRect.w * 0.5f, retreatRect.y + retreatRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 1.25f)
        val guardFill = if (engine.isGuarding) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val guardIconColor = if (engine.isGuarding) GameUiPalette.BG_CANVAS else GameUiPalette.ACCENT_PRIMARY
        GameUiPrimitives.drawButton(shapes, guardRect, guardFill, if (engine.isGuarding) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ACCENT_PRIMARY)
        CrownUiIcons.drawShieldIcon(shapes, guardRect.x + guardRect.w * 0.5f, guardRect.y + guardRect.h * 0.5f, guardIconColor, guardFill, scale = 1.25f)
        GameUiPrimitives.drawButton(shapes, advanceRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        CrownUiIcons.drawForwardArrowIcon(shapes, advanceRect.x + advanceRect.w * 0.5f, advanceRect.y + advanceRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 1.25f)

        if (engine.stage == RaidStage.CORRIDOR_DUEL) {
            GameUiPrimitives.drawCard(shapes, swipePadRect, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_PRIMARY, 16f)
        } else if (engine.stage == RaidStage.VAULT_LOOTING) {
            GameUiPrimitives.drawButton(shapes, escapeRect, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY)
            CrownUiIcons.drawEscapeGateIcon(
                shapes,
                escapeRect.x + 28f,
                escapeRect.y + escapeRect.h * 0.5f,
                GameUiPalette.BG_CANVAS,
                GameUiPalette.ACCENT_SUCCESS,
                scale = 0.90f,
            )
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, layout, "HP ${engine.heroHp}", 32f, 458f, fontScaleFactor * UiTypography.BODY, maxWidth = 224f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "BELL ALARM: ${(engine.alarmLimitSeconds - engine.alarmElapsed).toInt().coerceAtLeast(0)}s  |  LOOT: ${engine.goldLooted}g",
            480f, 452f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            maxWidth = 340f,
        )
        if (enemy != null) {
            GameUiPrimitives.drawLeftText(batch, font, layout, "${enemy.name}: ${enemy.hp}", 700f, 444f, fontScaleFactor * UiTypography.BODY, maxWidth = 226f)
        }
        if (engine.stage == RaidStage.CORRIDOR_DUEL) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout,
                "SWIPE HIGH / MID / LOW\nto Slash or Parry",
                swipePadRect.x + swipePadRect.w * 0.5f,
                swipePadRect.y + swipePadRect.h * 0.5f,
                fontScaleFactor * UiTypography.BUTTON,
                GameUiPalette.ACCENT_PRIMARY,
                maxWidth = swipePadRect.w - 24f,
            )
        } else if (engine.stage == RaidStage.VAULT_LOOTING) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout,
                "ESCAPE GATE",
                escapeRect.x + 48f + (escapeRect.w - 56f) * 0.5f,
                escapeRect.y + escapeRect.h * 0.5f,
                fontScaleFactor * UiTypography.CTA,
                GameUiPalette.BG_CANVAS,
                maxWidth = escapeRect.w - 56f,
            )
            if (!engine.captiveNobleRescued) {
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout, "TAP TO FREE",
                    nobleRect.x + nobleRect.w * 0.5f, nobleRect.y - 12f,
                    fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_SUCCESS,
                    shadow = true,
                )
            }
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, engine.lastCombatFeedback,
            480f, 384f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD,
            maxWidth = 760f,
            shadow = true,
        )
        batch.end()
    }

    fun renderSiege(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: SiegeEngine,
        dt: Float,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        looseRect: HitRect,
        angleMinus: HitRect,
        anglePlus: HitRect,
        powerMinus: HitRect,
        powerPlus: HitRect,
        ammoRects: List<HitRect>,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgSiegeField, leftX, bottomY, worldW, worldH, 0.88f)
        batch.end()

        // Ground strip + Short aiming stub + Ghost dot + Trail
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = siegeGroundColor
        shapes.rect(leftX, bottomY, worldW, SiegeEngine.GROUND_Y - bottomY + 14f)

        // Short 0.45s aiming stub (never gives away full target path)
        val rad = Math.toRadians(engine.aimAngleDeg.toDouble()).toFloat()
        val spd = 290f + engine.aimPower * 4.2f
        val vx0 = cos(rad) * spd
        val vy0 = sin(rad) * spd
        shapes.color = aimStubColor
        for (i in 1..6) {
            val t = i * 0.065f
            val sx = SiegeEngine.CATAPULT_X + vx0 * t
            val sy = SiegeEngine.CATAPULT_Y + vy0 * t - 0.5f * SiegeEngine.GRAVITY * t * t
            shapes.circle(sx, sy, 3.5f)
        }

        // Previous shot ghost dot
        val gx = engine.lastShotGhostX
        val gy = engine.lastShotGhostY
        if (gx != null && gy != null) {
            shapes.color = ghostDotColor
            shapes.circle(gx, gy, 7f)
        }

        // Active projectile trail update
        val p = engine.projectile
        if (p != null && p.active) {
            trailX[trailHead] = p.x
            trailY[trailHead] = p.y
            trailAlpha[trailHead] = 0.85f
            trailHead = (trailHead + 1) % MAX_TRAIL
        }
        for (i in 0 until MAX_TRAIL) {
            if (trailAlpha[i] > 0.02f) {
                scratchColor.set(0.95f, 0.75f, 0.35f, trailAlpha[i])
                shapes.color = scratchColor
                shapes.circle(trailX[i], trailY[i], 4f * trailAlpha[i])
                trailAlpha[i] = (trailAlpha[i] - dt * 1.4f).coerceAtLeast(0f)
            }
        }
        shapes.end()

        // Catapult + Keep + Projectile sprites
        batch.begin()
        val armAngle = (engine.aimAngleDeg - 45f) * 0.5f
        batch.draw(
            sprites.siegeCatapultArm,
            SiegeEngine.CATAPULT_X - 42f, SiegeEngine.GROUND_Y + 24f,
            42f, 20f, 84f, 84f, 1f, 1f, armAngle,
            0, 0, sprites.siegeCatapultArm.width, sprites.siegeCatapultArm.height,
            false, false,
        )
        batch.draw(sprites.siegeCatapultFrame, SiegeEngine.CATAPULT_X - 64f, SiegeEngine.GROUND_Y, 128f, 118f)

        val keepTex = if (engine.isKeepBreached) sprites.siegeKeepBreached else sprites.siegeKeepIntact
        batch.draw(keepTex, SiegeEngine.CASTLE_OUTER_WALL_X, SiegeEngine.GROUND_Y, 224f, 220f)

        if (p != null && p.active) {
            val pTex = if (p.ammoType == SiegeAmmoType.FIRE_POT) sprites.projFirepot else sprites.projBoulder
            batch.color = if (p.ammoType == SiegeAmmoType.MORALE_VOLLEY) sulfurColor else Color.WHITE
            batch.draw(pTex, p.x - 14f, p.y - 14f, 28f, 28f)
            batch.color = Color.WHITE
        }
        batch.end()

        // Castle HP Bars + Wind Banner + Bottom Siege Controls
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top Castle integrity card (positioned cleanly below the 64u top-right Pause button)
        drawCardBox(shapes, 566f, 362f, 372f, 98f, radius = 12f)
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.rect(582f, 424f, 162f * (engine.outerWallHp / 100f), 11f)
        shapes.color = GameUiPalette.ACCENT_WARN
        shapes.rect(762f, 424f, 162f * (engine.gatehouseHp / 100f), 11f)
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.rect(582f, 376f, 162f * (engine.battlementHp / 80f), 11f)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.rect(762f, 376f, 162f * (engine.garrisonMorale / 100f), 11f)

        // Wind Banner
        drawCardBox(shapes, 256f, 430f, 286f, 48f, radius = 10f)
        if (engine.wind > 0.5f) {
            CrownUiIcons.drawForwardArrowIcon(shapes, 279f, 454f, GameUiPalette.ACCENT_PRIMARY, scale = 0.78f)
        } else if (engine.wind < -0.5f) {
            CrownUiIcons.drawBackArrowIcon(shapes, 279f, 454f, GameUiPalette.ACCENT_PRIMARY, scale = 0.78f)
        }

        // Bottom Controls
        SiegeAmmoType.entries.forEachIndexed { idx, ammo ->
            val selected = engine.selectedAmmo == ammo
            GameUiPrimitives.drawButton(
                shapes,
                ammoRects[idx],
                if (selected) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_CARD,
                if (selected) GameUiPalette.ROYAL_GOLD else GameUiPalette.BORDER_SUBTLE,
                10f,
            )
        }
        GameUiPrimitives.drawButton(shapes, angleMinus, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, 10f)
        CrownUiIcons.drawMinusIcon(shapes, angleMinus.x + angleMinus.w * 0.5f, angleMinus.y + angleMinus.h * 0.5f, GameUiPalette.ACCENT_PRIMARY, scale = 1.12f)
        GameUiPrimitives.drawButton(shapes, anglePlus, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, 10f)
        CrownUiIcons.drawPlusIcon(shapes, anglePlus.x + anglePlus.w * 0.5f, anglePlus.y + anglePlus.h * 0.5f, GameUiPalette.ACCENT_PRIMARY, scale = 1.12f)
        GameUiPrimitives.drawButton(shapes, powerMinus, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 10f)
        CrownUiIcons.drawMinusIcon(shapes, powerMinus.x + powerMinus.w * 0.5f, powerMinus.y + powerMinus.h * 0.5f, GameUiPalette.ACCENT_WARN, scale = 1.12f)
        GameUiPrimitives.drawButton(shapes, powerPlus, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 10f)
        CrownUiIcons.drawPlusIcon(shapes, powerPlus.x + powerPlus.w * 0.5f, powerPlus.y + powerPlus.h * 0.5f, GameUiPalette.ACCENT_WARN, scale = 1.12f)

        val canFire = engine.projectile?.active != true && engine.ammoRemaining > 0
        val looseFill = if (canFire) GameUiPalette.ROYAL_GOLD else GameUiPalette.SURFACE_CARD
        val looseContentColor = if (canFire) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawButton(
            shapes,
            looseRect,
            looseFill,
            GameUiPalette.TEXT_PRIMARY,
            12f,
        )
        CrownUiIcons.drawCatapultFireIcon(
            shapes,
            looseRect.x + 26f,
            looseRect.y + looseRect.h * 0.5f,
            looseContentColor,
            looseFill,
            scale = 0.88f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, layout, "WALL ${engine.outerWallHp}%", 582f, 446f, fontScaleFactor * UiTypography.COMPACT, maxWidth = 162f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "GATE ${engine.gatehouseHp}%", 762f, 446f, fontScaleFactor * UiTypography.COMPACT, maxWidth = 162f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "TOWER ${engine.battlementHp}", 582f, 398f, fontScaleFactor * UiTypography.COMPACT, maxWidth = 162f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "MORALE ${engine.garrisonMorale}%", 762f, 398f, fontScaleFactor * UiTypography.COMPACT, maxWidth = 162f)

        val windActive = engine.wind > 0.5f || engine.wind < -0.5f
        val windDir = when {
            engine.wind > 0.5f -> "WIND +${engine.wind.toInt()}"
            engine.wind < -0.5f -> "WIND ${engine.wind.toInt()}"
            else -> "WIND: CALM"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "$windDir  |  AMMO ${engine.ammoRemaining}",
            if (windActive) 412f else 399f, 454f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_PRIMARY,
            maxWidth = if (windActive) 236f else 264f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, engine.lastImpactMessage,
            290f, 398f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD,
            maxWidth = 510f,
            shadow = true,
        )

        SiegeAmmoType.entries.forEachIndexed { idx, ammo ->
            val r = ammoRects[idx]
            val iconSize = 26f
            val iconY = r.y + (r.h - iconSize) * 0.5f
            val tex = if (ammo == SiegeAmmoType.FIRE_POT) sprites.projFirepot else sprites.projBoulder
            batch.color = if (ammo == SiegeAmmoType.MORALE_VOLLEY) sulfurColor else Color.WHITE
            batch.draw(tex, r.x + 10f, iconY, iconSize, iconSize)
            batch.color = Color.WHITE

            val shortName = when (ammo) {
                SiegeAmmoType.BOULDER -> "BOULDER"
                SiegeAmmoType.FIRE_POT -> "FIRE ${ammo.goldCost}g"
                SiegeAmmoType.MORALE_VOLLEY -> "MORALE ${ammo.goldCost}g"
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, shortName,
                r.x + 40f + (r.w - 48f) * 0.5f, r.y + r.h * 0.5f,
                fontScaleFactor * UiTypography.BODY,
                maxWidth = r.w - 48f,
            )
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ANG ${engine.aimAngleDeg.toInt()}",
            (angleMinus.x + anglePlus.x + anglePlus.w) * 0.5f, angleMinus.y + angleMinus.h + 16f,
            fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            shadow = true,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PWR ${engine.aimPower.toInt()}",
            (powerMinus.x + powerPlus.x + powerPlus.w) * 0.5f, powerMinus.y + powerMinus.h + 16f,
            fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY,
            shadow = true,
        )

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "LOOSE!",
            looseRect.x + 44f + (looseRect.w - 52f) * 0.5f, looseRect.y + looseRect.h * 0.5f,
            fontScaleFactor * UiTypography.CTA,
            looseContentColor,
            maxWidth = looseRect.w - 52f,
        )
        batch.end()
    }

    fun renderBallista(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: BallistaEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        aimDownRect: HitRect,
        aimUpRect: HitRect,
        pierceRect: HitRect,
        fireRect: HitRect,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgBallistaRampart, leftX, bottomY, worldW, worldH, 0.88f)
        batch.end()

        // Bottom control deck strip + short taut aiming line + active bolts
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = siegeGroundColor
        shapes.rect(leftX, bottomY, worldW, 92f - bottomY)

        // Short crisp aiming guide from ballista tip (taut low-arc sightline)
        val rad = Math.toRadians(engine.aimAngleDeg.toDouble()).toFloat()
        val spd = engine.selectedBolt.speed * (0.72f + 0.28f * engine.tension)
        val vx0 = cos(rad) * spd
        val vy0 = sin(rad) * spd
        shapes.color = if (engine.selectedBolt == BallistaBoltKind.PIERCING) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ROYAL_GOLD
        for (i in 1..7) {
            val t = i * 0.035f
            val sx = BallistaEngine.BALLISTA_X + 34f + vx0 * t
            val sy = BallistaEngine.BALLISTA_Y + 6f + vy0 * t - 0.5f * BallistaEngine.GRAVITY * t * t
            shapes.circle(sx, sy, if (i <= 3) 3.4f else 2.6f)
        }

        // Ground shadows under enemies
        shapes.color = knightShadowColor
        for (i in engine.targets.indices) {
            val t = engine.targets[i]
            if (!t.active) continue
            shapes.ellipse(t.x - t.kind.radiusX * 0.85f, BallistaEngine.GROUND_Y - 4f, t.kind.radiusX * 1.7f, 10f, 16)
        }
        shapes.end()

        // Ballista weapon sprite + advancing enemy sprites
        batch.begin()
        val bW = 124f
        val bH = 98f
        batch.draw(
            sprites.ballistaWeapon,
            BallistaEngine.BALLISTA_X - bW * 0.5f,
            BallistaEngine.BALLISTA_Y - bH * 0.48f,
            bW * 0.5f,
            bH * 0.48f,
            bW,
            bH,
            1f,
            1f,
            engine.aimAngleDeg * 0.65f,
            0,
            0,
            sprites.ballistaWeapon.width,
            sprites.ballistaWeapon.height,
            false,
            false,
        )

        for (i in engine.targets.indices) {
            val t = engine.targets[i]
            if (!t.active) continue
            batch.color = if (t.hitFlashTimer > 0f) flashTintColor else Color.WHITE
            when (t.kind) {
                BallistaEnemyKind.SHIELDMAN -> {
                    val w = 74f
                    val h = 92f
                    batch.draw(sprites.raidGuardStance, t.x - w * 0.5f, BallistaEngine.GROUND_Y, w, h)
                }
                BallistaEnemyKind.BATTERING_RAM -> {
                    val w = 112f
                    val h = 84f
                    batch.draw(sprites.ballistaRam, t.x - w * 0.5f, BallistaEngine.GROUND_Y, w, h)
                }
                BallistaEnemyKind.SIEGE_TOWER -> {
                    val w = 96f
                    val h = 148f
                    batch.draw(sprites.ballistaTower, t.x - w * 0.5f, BallistaEngine.GROUND_Y, w, h)
                }
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // Heavy flying bolts + Target HP bars + Top HUD + Bottom controls
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Draw flying bolts cleanly oriented along velocity vector
        for (i in engine.activeBolts.indices) {
            val b = engine.activeBolts[i]
            if (!b.active) continue
            val ang = atan2(b.vy, b.vx)
            val dx = cos(ang) * 26f
            val dy = sin(ang) * 26f
            if (b.kind == BallistaBoltKind.PIERCING) {
                shapes.color = boltPierceGlow
                shapes.rectLine(b.x - dx * 1.2f, b.y - dy * 1.2f, b.x + dx * 0.6f, b.y + dy * 0.6f, 8f)
            }
            shapes.color = boltShaftColor
            shapes.rectLine(b.x - dx, b.y - dy, b.x + dx * 0.5f, b.y + dy * 0.5f, 4.2f)
            shapes.color = boltIronColor
            val tipX = b.x + dx * 0.85f
            val tipY = b.y + dy * 0.85f
            val px = -sin(ang) * 5.2f
            val py = cos(ang) * 5.2f
            shapes.triangle(
                tipX, tipY,
                b.x + dx * 0.35f + px, b.y + dy * 0.35f + py,
                b.x + dx * 0.35f - px, b.y + dy * 0.35f - py,
            )
        }

        // Enemy HP bars above multi-HP targets
        for (i in engine.targets.indices) {
            val t = engine.targets[i]
            if (!t.active) continue
            val barW = 46f
            val barY = t.y + t.kind.radiusY + 12f
            shapes.color = GameUiPalette.SURFACE_HUD
            shapes.rect(t.x - barW * 0.5f - 1f, barY - 1f, barW + 2f, 8f)
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.rect(t.x - barW * 0.5f, barY, barW * (t.hp.toFloat() / t.maxHp), 6f)
        }

        // Top HUD: Gate Integrity (left) + Wave & Wind (center) + Score (right before Pause)
        drawCardBox(shapes, 20f, 456f, 224f, 64f, radius = 10f)
        shapes.color = if (engine.gateHp > 35) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        shapes.rect(32f, 468f, 200f * (engine.gateHp / 100f), 12f)

        drawCardBox(shapes, 260f, 456f, 344f, 64f, radius = 10f)
        if (engine.wind > 0.5f) {
            CrownUiIcons.drawForwardArrowIcon(shapes, 282f, 476f, GameUiPalette.ACCENT_PRIMARY, scale = 0.72f)
        } else if (engine.wind < -0.5f) {
            CrownUiIcons.drawBackArrowIcon(shapes, 282f, 476f, GameUiPalette.ACCENT_PRIMARY, scale = 0.72f)
        }

        drawCardBox(shapes, 620f, 456f, 240f, 64f, radius = 10f)

        // Bottom Controls
        GameUiPrimitives.drawButton(shapes, aimDownRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, 10f)
        CrownUiIcons.drawDownChevronIcon(shapes, aimDownRect.x + aimDownRect.w * 0.5f, aimDownRect.y + aimDownRect.h * 0.5f, GameUiPalette.ACCENT_PRIMARY, scale = 1.15f)
        GameUiPrimitives.drawButton(shapes, aimUpRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, 10f)
        CrownUiIcons.drawUpChevronIcon(shapes, aimUpRect.x + aimUpRect.w * 0.5f, aimUpRect.y + aimUpRect.h * 0.5f, GameUiPalette.ACCENT_PRIMARY, scale = 1.15f)

        val pierceSelected = engine.selectedBolt == BallistaBoltKind.PIERCING
        val pierceFill = when {
            pierceSelected -> GameUiPalette.ACCENT_PRIMARY
            engine.piercingReady -> GameUiPalette.SURFACE_ELEVATED
            else -> GameUiPalette.SURFACE_HUD
        }
        val pierceBorder = if (engine.piercingReady || pierceSelected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE
        val pierceInk = if (pierceSelected) GameUiPalette.BG_CANVAS else if (engine.piercingReady) GameUiPalette.TEXT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawButton(shapes, pierceRect, pierceFill, pierceBorder, 10f)
        CrownUiIcons.drawBallistaIcon(shapes, pierceRect.x + 26f, pierceRect.y + pierceRect.h * 0.5f, pierceInk, scale = 0.88f)

        // Reload bar between pierce toggle & fire button
        val barX = pierceRect.x + pierceRect.w + 14f
        val barW = (fireRect.x - 14f - barX).coerceAtLeast(120f)
        val barY = pierceRect.y + 18f
        drawCardBox(shapes, barX, barY, barW, 28f, radius = 8f)
        shapes.color = if (engine.canFire) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
        shapes.rect(barX + 6f, barY + 6f, (barW - 12f) * engine.reloadProgress, 16f)

        val fireFill = if (engine.canFire) GameUiPalette.ROYAL_GOLD else GameUiPalette.SURFACE_CARD
        val fireInk = if (engine.canFire) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawButton(shapes, fireRect, fireFill, GameUiPalette.TEXT_PRIMARY, 12f)
        CrownUiIcons.drawBallistaIcon(shapes, fireRect.x + 28f, fireRect.y + fireRect.h * 0.5f, fireInk, scale = 0.94f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, layout, "GATE ${engine.gateHp}%", 32f, 502f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = 200f)
        hudSb.setLength(0)
        hudSb.append("WAVE ").append(engine.waveNumber).append('/').append(engine.totalWaves)
            .append("  |  LEFT ").append((engine.totalTargetsToClear - engine.targetsDefeated).coerceAtLeast(0))
        GameUiPrimitives.drawCenteredText(batch, font, layout, hudSb.toString(), 432f, 504f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ROYAL_GOLD, maxWidth = 324f)
        val windTxt = when {
            engine.wind > 0.5f -> "WIND +${engine.wind.toInt()}  |  ANG ${engine.aimAngleDeg.toInt()}"
            engine.wind < -0.5f -> "WIND ${engine.wind.toInt()}  |  ANG ${engine.aimAngleDeg.toInt()}"
            else -> "WIND CALM  |  ANG ${engine.aimAngleDeg.toInt()}"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, windTxt, 438f, 476f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.ACCENT_PRIMARY, maxWidth = 296f)

        hudSb.setLength(0)
        hudSb.append("SCORE ").append(engine.score)
        GameUiPrimitives.drawCenteredText(batch, font, layout, hudSb.toString(), 740f, 502f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY, maxWidth = 224f)
        hudSb.setLength(0)
        hudSb.append("STREAK x").append(engine.comboStreak).append("  |  ACC ").append(engine.accuracyPercent).append('%')
        GameUiPrimitives.drawCenteredText(batch, font, layout, hudSb.toString(), 740f, 474f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_SECONDARY, maxWidth = 224f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.lastFeedback, 480f, 432f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = 760f, shadow = true)

        val pierceLabel = when {
            pierceSelected -> "PIERCE ARMED"
            engine.piercingReady -> "IRON PIERCE"
            else -> "CD ${(engine.piercingCooldown + 0.9f).toInt()}s"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, pierceLabel,
            pierceRect.x + 46f + (pierceRect.w - 52f) * 0.5f, pierceRect.y + pierceRect.h * 0.5f,
            fontScaleFactor * UiTypography.BODY, pierceInk, maxWidth = pierceRect.w - 54f,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (engine.canFire) "BOLT READY" else "CRANKING...",
            barX + barW * 0.5f, barY + 42f, fontScaleFactor * UiTypography.COMPACT, GameUiPalette.TEXT_PRIMARY, maxWidth = barW, shadow = true,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "FIRE!",
            fireRect.x + 48f + (fireRect.w - 56f) * 0.5f, fireRect.y + fireRect.h * 0.5f,
            fontScaleFactor * UiTypography.CTA, fireInk, maxWidth = fireRect.w - 56f,
        )
        batch.end()
    }

    fun renderFieldBattle(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: FieldBattleEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        orderRects: List<HitRect>,
        rallyRect: HitRect,
        retreatRect: HitRect,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgFieldBattle, leftX, bottomY, worldW, worldH, 0.88f)
        batch.end()

        val clashX = 480f + engine.frontlinePush * 165f
        val groundY = 148f
        val bob = sin(engine.elapsed * 14f) * 4f

        // Shadows, clash sparks & ground bar
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = siegeGroundColor
        shapes.rect(leftX, bottomY, worldW, 96f - bottomY)

        if (engine.rallyBurstTimer > 0f) {
            shapes.color = impactGlowColor
            shapes.circle(clashX, groundY + 64f, 82f)
        }
        shapes.color = knightShadowColor
        shapes.ellipse(clashX - 180f, groundY - 4f, 150f, 14f, 20)
        shapes.ellipse(clashX + 30f, groundY - 4f, 150f, 14f, 20)
        shapes.end()

        // Draw opposing clashing knights & footmen lines
        batch.begin()
        val atkCount = (engine.attackerTroops / engine.attackerMaxTroops.coerceAtLeast(1f) * 4f).toInt().coerceIn(1, 4)
        val defCount = (engine.defenderTroops / engine.defenderMaxTroops.coerceAtLeast(1f) * 4f).toInt().coerceIn(1, 4)
        for (i in 0 until atkCount) {
            val offset = i * 44f
            val yOff = if (i % 2 == 0) 0f else 18f
            val tex = if (i == 0) sprites.joustKnightPlayer else sprites.raidHeroIdle
            val w = if (i == 0) 118f else 78f
            val h = if (i == 0) 118f else 100f
            batch.draw(tex, clashX - 126f - offset, groundY + yOff + (if (i % 2 == 0) bob else -bob), w, h)
        }
        for (i in 0 until defCount) {
            val offset = i * 44f
            val yOff = if (i % 2 == 0) 0f else 18f
            val tex = if (i == 0) sprites.joustKnightRival else sprites.raidGuardStance
            val w = if (i == 0) 118f else 78f
            val h = if (i == 0) 118f else 100f
            batch.draw(tex, clashX + 12f + offset, groundY + yOff + (if (i % 2 == 0) -bob else bob), w, h)
        }
        batch.end()

        // HUD Cards & Tactical Order Deck
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val atkCol = houseColors[engine.attackerHouse] ?: GameUiPalette.ACCENT_PRIMARY
        val defCol = if (engine.defenderHouse != null) (houseColors[engine.defenderHouse] ?: GameUiPalette.ACCENT_DANGER) else GameUiPalette.ACCENT_DANGER

        // Player Army Card (left)
        drawCardBox(shapes, 20f, 444f, 290f, 76f, border = atkCol, radius = 12f)
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.rect(76f, 470f, 220f * (engine.attackerTroops / engine.attackerMaxTroops.coerceAtLeast(1f)), 11f)
        shapes.color = GameUiPalette.ROYAL_GOLD
        shapes.rect(76f, 454f, 220f * (engine.attackerMorale / 100f), 9f)

        // Center Matchup Banner (Enemy Order + Counter indicator)
        val advColor = when {
            FieldBattleEngine.counters(engine.playerOrder, engine.enemyOrder) -> GameUiPalette.ACCENT_SUCCESS
            FieldBattleEngine.counters(engine.enemyOrder, engine.playerOrder) -> GameUiPalette.ACCENT_DANGER
            else -> GameUiPalette.ACCENT_WARN
        }
        drawCardBox(shapes, 324f, 444f, 240f, 76f, border = advColor, radius = 12f)

        // Enemy Army Card (right, clear of top-right Pause button)
        drawCardBox(shapes, 578f, 444f, 286f, 76f, border = defCol, radius = 12f)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.rect(590f, 470f, 220f * (engine.defenderTroops / engine.defenderMaxTroops.coerceAtLeast(1f)), 11f)
        shapes.color = GameUiPalette.ACCENT_WARN
        shapes.rect(590f, 454f, 220f * (engine.defenderMorale / 100f), 9f)

        // Retreat button (Tier 1 icon-only)
        GameUiPrimitives.drawButton(shapes, retreatRect, GameUiPalette.SURFACE_HUD, GameUiPalette.ACCENT_DANGER, 10f)
        CrownUiIcons.drawBackArrowIcon(shapes, retreatRect.x + retreatRect.w * 0.5f, retreatRect.y + retreatRect.h * 0.5f, GameUiPalette.ACCENT_DANGER, scale = 1.15f)

        // 4 Tactical Orders
        BattleOrder.entries.forEachIndexed { idx, order ->
            val r = orderRects[idx]
            val selected = engine.playerOrder == order
            val countersEnemy = FieldBattleEngine.counters(order, engine.enemyOrder)
            val fill = if (selected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
            val border = when {
                countersEnemy -> GameUiPalette.ACCENT_SUCCESS
                selected -> GameUiPalette.TEXT_PRIMARY
                else -> GameUiPalette.BORDER_SUBTLE
            }
            val iconInk = if (selected) GameUiPalette.BG_CANVAS else if (countersEnemy) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_PRIMARY
            GameUiPrimitives.drawButton(shapes, r, fill, border, 10f)
            val icx = r.x + 22f
            val icy = r.y + r.h * 0.5f
            when (order) {
                BattleOrder.CHARGE -> CrownUiIcons.drawLanceIcon(shapes, icx, icy, iconInk, scale = 0.80f)
                BattleOrder.SHIELD -> CrownUiIcons.drawShieldIcon(shapes, icx, icy, iconInk, fill, scale = 0.80f)
                BattleOrder.VOLLEY -> CrownUiIcons.drawLongbowIcon(shapes, icx, icy, iconInk, scale = 0.80f)
                BattleOrder.FLANK -> CrownUiIcons.drawDaggerIcon(shapes, icx, icy, iconInk, scale = 0.80f)
            }
        }

        // Rally Horn CTA with charge fill
        val rallyFill = if (engine.rallyReady) GameUiPalette.ROYAL_GOLD else GameUiPalette.SURFACE_CARD
        val rallyInk = if (engine.rallyReady) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawButton(shapes, rallyRect, rallyFill, if (engine.rallyReady) GameUiPalette.TEXT_PRIMARY else GameUiPalette.BORDER_SUBTLE, 12f)
        if (!engine.rallyReady) {
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.rect(rallyRect.x + 6f, rallyRect.y + 5f, (rallyRect.w - 12f) * engine.rallyCharge, 6f)
        }
        CrownUiIcons.drawRallyHornIcon(shapes, rallyRect.x + 26f, rallyRect.y + rallyRect.h * 0.5f, rallyInk, scale = 0.90f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.crestFor(engine.attackerHouse), 28f, 458f, 40f, 40f)
        if (engine.defenderHouse != null) {
            batch.draw(sprites.crestFor(engine.defenderHouse), 818f, 458f, 40f, 40f)
        }
        GameUiPrimitives.drawLeftText(batch, font, layout, "${engine.attackerHouse.displayName.removePrefix("House ")}: ${engine.attackerTroops.toInt()}", 76f, 500f, fontScaleFactor * UiTypography.BODY, atkCol, maxWidth = 220f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "${engine.defenderHouse?.displayName?.removePrefix("House ") ?: "Garrison"}: ${engine.defenderTroops.toInt()}", 590f, 500f, fontScaleFactor * UiTypography.BODY, defCol, maxWidth = 220f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "FOE: ${engine.enemyOrder.label}", 444f, 498f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.TEXT_PRIMARY, maxWidth = 224f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.advantageLabel, 444f, 468f, fontScaleFactor * UiTypography.BODY, advColor, maxWidth = 224f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.lastFeedback, 480f, 418f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = 760f, shadow = true)

        BattleOrder.entries.forEachIndexed { idx, order ->
            val r = orderRects[idx]
            val selected = engine.playerOrder == order
            val ink = if (selected) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, order.label,
                r.x + 36f + (r.w - 42f) * 0.5f, r.y + r.h * 0.5f,
                fontScaleFactor * UiTypography.BODY, ink, maxWidth = r.w - 42f,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (engine.rallyReady) "RALLY!" else "RALLY ${(engine.rallyCharge * 100).toInt()}%",
            rallyRect.x + 44f + (rallyRect.w - 50f) * 0.5f, rallyRect.y + rallyRect.h * 0.5f,
            fontScaleFactor * UiTypography.BUTTON, rallyInk, maxWidth = rallyRect.w - 50f,
        )
        batch.end()
    }

    fun renderArchery(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: ArcheryEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        drawFireRect: HitRect,
        aimBox: HitRect,
    ) {
        batch.begin()
        drawCoverBackdrop(batch, sprites.bgArcheryGlade, leftX, bottomY, worldW, worldH, 0.90f)
        batch.end()

        val cx = aimBox.x + aimBox.w * 0.5f
        val cy = aimBox.y + aimBox.h * 0.5f + 16f
        val targetX = cx + engine.targetOffsetX
        val targetY = cy + engine.targetOffsetY
        val targetSize = 186f * engine.targetRadiusScale

        // Target sprite on meadow
        batch.begin()
        batch.draw(sprites.archeryTarget, targetX - targetSize * 0.5f, targetY - targetSize * 0.56f, targetSize, targetSize)
        batch.end()

        // Stuck arrows, flying arrow, reticule, tension bar & HUD
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Stuck arrows on target face
        for (i in engine.stuckArrows.indices) {
            val st = engine.stuckArrows[i]
            val sx = targetX + st.offsetX
            val sy = targetY + st.offsetY
            shapes.color = GameUiPalette.BG_CANVAS
            shapes.circle(sx, sy, 4.5f)
            shapes.color = if (st.ring == ArcheryHitRing.BULLSEYE) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
            shapes.circle(sx, sy, 2.8f)
        }

        // Flying arrow 2.5D perspective line
        val arrow = engine.activeArrow
        if (arrow != null && arrow.active) {
            val p = arrow.progress
            val ax = cx + arrow.startX + (arrow.endX - arrow.startX) * p
            val ay = cy + arrow.startY + (arrow.endY - arrow.startY) * p + sin(p * Math.PI).toFloat() * 44f
            val sz = (1f - p * 0.55f) * 28f
            shapes.color = boltShaftColor
            shapes.rectLine(ax, ay - sz, ax, ay + sz * 0.5f, 3.5f * (1f - p * 0.4f))
            shapes.color = GameUiPalette.ROYAL_GOLD
            shapes.circle(ax, ay + sz * 0.5f, 3.2f)
        }

        // Crisp aiming crosshair
        val rx = cx + engine.effectiveAimX
        val ry = cy + engine.effectiveAimY
        val retColor = if (engine.isDrawing && engine.drawTension >= 0.72f) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
        shapes.color = retColor
        shapes.rectLine(rx - 16f, ry, rx + 16f, ry, 2.8f)
        shapes.rectLine(rx, ry - 16f, rx, ry + 16f, 2.8f)
        shapes.circle(rx, ry, if (engine.isDrawing) (14f - engine.drawTension * 9f).coerceAtLeast(4f) else 6f)

        // Bottom HUD strip
        shapes.color = joustGroundColor
        shapes.rect(leftX, bottomY, worldW, 96f - bottomY)

        // Top HUD: Round & Arrows (left) + Wind Banner (center) + Score (right before Pause)
        drawCardBox(shapes, 20f, 456f, 250f, 64f, radius = 10f)
        drawCardBox(shapes, 286f, 456f, 286f, 64f, radius = 10f)
        if (engine.windX > 1f) {
            CrownUiIcons.drawForwardArrowIcon(shapes, 314f, 488f, GameUiPalette.ACCENT_PRIMARY, scale = 0.85f)
        } else if (engine.windX < -1f) {
            CrownUiIcons.drawBackArrowIcon(shapes, 314f, 488f, GameUiPalette.ACCENT_PRIMARY, scale = 0.85f)
        }
        drawCardBox(shapes, 588f, 456f, 276f, 64f, radius = 10f)

        // Draw Tension Meter on bottom-left (aligned cleanly inside safe area)
        val meterX = max(leftX + 64f, 20f)
        val meterW = (drawFireRect.x - 24f - meterX).coerceAtLeast(220f)
        val meterY = drawFireRect.y + 16f
        drawCardBox(shapes, meterX, meterY, meterW, 34f, radius = 10f)
        // Sweet spot highlight band (72%..95%)
        shapes.color = impactGlowColor
        shapes.rect(meterX + 8f + (meterW - 16f) * 0.72f, meterY + 5f, (meterW - 16f) * 0.23f, 24f)
        shapes.color = if (engine.drawTension >= 0.72f) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
        shapes.rect(meterX + 8f, meterY + 8f, (meterW - 16f) * engine.drawTension, 18f)

        // DRAW / LOOSE Button
        val btnFill = if (engine.isDrawing) GameUiPalette.ROYAL_GOLD else GameUiPalette.ACCENT_PRIMARY
        GameUiPrimitives.drawButton(shapes, drawFireRect, btnFill, GameUiPalette.TEXT_PRIMARY, 14f)
        CrownUiIcons.drawLongbowIcon(shapes, drawFireRect.x + 30f, drawFireRect.y + drawFireRect.h * 0.5f, GameUiPalette.BG_CANVAS, scale = 1.0f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROUND ${engine.roundNumber}/3  |  ARROWS ${engine.arrowsRemaining}", 145f, 488f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = 232f)
        val windLabel = when {
            engine.windX > 1f -> "WIND RIGHT +${engine.windX.toInt()}"
            engine.windX < -1f -> "WIND LEFT ${engine.windX.toInt()}"
            else -> "WIND: CALM"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, windLabel, 444f, 488f, fontScaleFactor * UiTypography.BODY, GameUiPalette.ACCENT_PRIMARY, maxWidth = 230f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE ${engine.totalScore} / ${engine.targetWinScore}", 726f, 488f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = 256f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.lastFeedback, 480f, 428f, fontScaleFactor * UiTypography.BUTTON, GameUiPalette.ROYAL_GOLD, maxWidth = 760f, shadow = true)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            if (engine.isDrawing) "RELEASE TO LOOSE!" else "DRAG TARGET TO AIM  |  HOLD DRAW",
            meterX + meterW * 0.5f, meterY + 50f, fontScaleFactor * UiTypography.BODY, GameUiPalette.TEXT_PRIMARY, maxWidth = meterW, shadow = true,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            if (engine.isDrawing) "LOOSE!" else "HOLD DRAW",
            drawFireRect.x + 50f + (drawFireRect.w - 58f) * 0.5f, drawFireRect.y + drawFireRect.h * 0.5f,
            fontScaleFactor * UiTypography.CTA, GameUiPalette.BG_CANVAS, maxWidth = drawFireRect.w - 58f,
        )
        batch.end()
    }

    private fun drawAnimatedKnight(
        batch: SpriteBatch,
        rig: KnightWalkRig,
        centerX: Float,
        floorY: Float,
        pose: WalkPose,
    ) {
        val originX = centerX - rig.bodyCenterX
        val bob = pose.bodyBobY

        // 1. Back cape (behind legs)
        if (rig.hasBackCape) {
            batch.draw(
                rig.backCape,
                originX,
                floorY + bob,
                rig.bodyCenterX,
                rig.pelvisYup,
                rig.baseWidth,
                rig.baseHeight,
                1f,
                1f,
                pose.torsoLeanDeg,
            )
        }

        // 2. Back leg (thigh + articulated shin/boot)
        val backHipX = originX + rig.backHipX
        val backHipY = floorY + rig.backHipYup + pose.backHipLiftY + bob
        val backThighRad = pose.backThighDeg * DEG_TO_RAD
        val backKneeX = backHipX + rig.backThighLen * sin(backThighRad)
        val backKneeY = backHipY - rig.backThighLen * cos(backThighRad)
        drawLimb(batch, rig.backThigh, backHipX, backHipY, pose.backThighDeg)
        drawLimb(batch, rig.backShin, backKneeX, backKneeY, pose.backShinDeg)

        // 3. Front leg (thigh + articulated shin/boot)
        val frontHipX = originX + rig.frontHipX
        val frontHipY = floorY + rig.frontHipYup + pose.frontHipLiftY + bob
        val frontThighRad = pose.frontThighDeg * DEG_TO_RAD
        val frontKneeX = frontHipX + rig.frontThighLen * sin(frontThighRad)
        val frontKneeY = frontHipY - rig.frontThighLen * cos(frontThighRad)
        drawLimb(batch, rig.frontThigh, frontHipX, frontHipY, pose.frontThighDeg)
        drawLimb(batch, rig.frontShin, frontKneeX, frontKneeY, pose.frontShinDeg)

        // 4. Foreground torso (overlaps hips and tabard/sword stay in front of legs)
        batch.draw(
            rig.torso,
            originX,
            floorY + bob,
            rig.bodyCenterX,
            rig.pelvisYup,
            rig.baseWidth,
            rig.baseHeight,
            1f,
            1f,
            pose.torsoLeanDeg,
        )
    }

    private fun drawLimb(
        batch: SpriteBatch,
        region: com.badlogic.gdx.graphics.g2d.TextureRegion,
        pivotX: Float,
        pivotY: Float,
        rotationDeg: Float,
    ) {
        batch.draw(
            region,
            pivotX - KnightWalkRig.LIMB_ORIGIN_X,
            pivotY - KnightWalkRig.LIMB_ORIGIN_Y,
            KnightWalkRig.LIMB_ORIGIN_X,
            KnightWalkRig.LIMB_ORIGIN_Y,
            KnightWalkRig.LIMB_CELL_W.toFloat(),
            KnightWalkRig.LIMB_CELL_H.toFloat(),
            1f,
            1f,
            rotationDeg,
        )
    }

    private fun drawCardBox(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fill: Color = GameUiPalette.SURFACE_CARD,
        border: Color = GameUiPalette.BORDER_SUBTLE,
        radius: Float = 10f,
        borderWidth: Float = 2f,
    ) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            x - borderWidth,
            y - borderWidth,
            w + borderWidth * 2f,
            h + borderWidth * 2f,
            radius + borderWidth,
            border,
        )
        GameUiPrimitives.drawRoundedRectFilled(shapes, x, y, w, h, radius, fill)
    }

    companion object {
        private const val MAX_TRAIL = 24
        private const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()
    }
}
