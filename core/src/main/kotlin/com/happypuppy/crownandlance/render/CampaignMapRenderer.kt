package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.crownandlance.sim.BattleOddsLabel
import com.happypuppy.crownandlance.sim.BattlePreview
import com.happypuppy.crownandlance.sim.CampaignEngine
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.EdgeKind
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.MinigameKind
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.Season
import com.happypuppy.crownandlance.ui.GameUiPalette
import com.happypuppy.crownandlance.ui.GameUiPrimitives
import com.happypuppy.crownandlance.ui.RealmMapLayout
import com.happypuppy.crownandlance.ui.UiTypography
import java.util.EnumMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Clean, uncluttered tactical island renderer.
 * - Shows exact garrison counts on every shire (zero hidden '?' fog-of-war).
 * - Non-overlapping heraldic medallion + top-right strength badge + bottom name pill.
 * - Highlights valid adjacent target shires with pulsing rings & minigame cues (SIEGE / BALLISTA / BATTLE)
 *   so tap-to-attack and drag-to-march are effortless to read at a glance.
 */
class CampaignMapRenderer(
    private val sprites: CrownSprites,
    private val mapPixmapRenderer: RealmMapPixmapRenderer,
    private val fontScaleFactor: Float,
) {
    private val layout = GlyphLayout()
    private val houseColors = EnumMap<HouseId, Color>(HouseId::class.java).apply {
        HouseId.entries.forEach { put(it, Color.valueOf(it.colorHex)) }
    }
    private val selectedGlowColor = Color(0.961f, 0.720f, 0.080f, 0.34f)
    private val attackRingColor = Color(0.984f, 0.443f, 0.522f, 0.42f)
    private val reinforceRingColor = Color(0.204f, 0.827f, 0.600f, 0.34f)
    private val medallionFill = Color(0.067f, 0.094f, 0.173f, 0.94f)
    private val neutralRing = Color(0.580f, 0.639f, 0.722f, 0.92f)
    private val oceanDeepColor = Color(0.039f, 0.082f, 0.165f, 1f)
    private val oceanWaveColor = Color(0.055f, 0.115f, 0.220f, 1f)
    private val targetNeighborFlags = BooleanArray(32)
    private val targetNeighborMinigame = arrayOfNulls<MinigameKind>(32)

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        state: CampaignState,
        selectedShireId: Int?,
        marchOriginShireId: Int?,
        marchTargetShireId: Int?,
        marchPreview: BattlePreview?,
        highContrastBorders: Boolean,
        pulseTime: Float,
        mapLayout: RealmMapLayout,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val mapTex = mapPixmapRenderer.getOrRebuildTexture(state, highContrastBorders, mapLayout)
        val topo = RealmMapCatalog.topology(state.scale)
        val isDense = state.scale == CampaignScale.GRAND_REALM
        val medallionR = if (isDense) 19f else 23f
        val pulse = sin(pulseTime * 4.5f) * 2.5f

        // Compute highlighted valid neighbors when player's shire is selected
        for (i in targetNeighborFlags.indices) {
            targetNeighborFlags[i] = false
            targetNeighborMinigame[i] = null
        }
        val activeId = state.activeHouseId
        val originForHighlights = marchOriginShireId ?: selectedShireId
        if (originForHighlights != null && !state.actionTakenThisTurn) {
            val originShire = state.shires[originForHighlights]
            if (originShire != null && originShire.owner == activeId && originShire.garrison.totalUnits > 1) {
                val isWinter = state.season == Season.WINTER
                for (i in topo.edges.indices) {
                    val e = topo.edges[i]
                    if (e.kind == EdgeKind.WINTER_ICE && !isWinter) continue
                    val nId = when {
                        e.a == originForHighlights -> e.b
                        e.b == originForHighlights -> e.a
                        else -> -1
                    }
                    if (nId in targetNeighborFlags.indices) {
                        targetNeighborFlags[nId] = true
                        val nShire = state.shires[nId]
                        if (nShire != null && nShire.owner != activeId) {
                            targetNeighborMinigame[nId] = CampaignEngine.attackMinigameFor(state, originForHighlights, nId)
                        }
                    }
                }
            }
        }

        // 0. Seamless full-viewport sapphire medieval ocean + nautical waves
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = oceanDeepColor
        shapes.rect(leftX, bottomY, worldW, worldH)
        shapes.color = oceanWaveColor
        val startY = (bottomY.toInt() / 28) * 28
        val endY = (bottomY + worldH).toInt()
        val startX = (leftX.toInt() / 88) * 88 - 88
        val endX = (leftX + worldW).toInt() + 24
        var wy = startY
        while (wy < endY) {
            val offset = ((wy * 17) and 63)
            var wx = startX + offset
            while (wx < endX) {
                shapes.rect(wx.toFloat(), wy.toFloat(), 22f, 2f)
                wx += 88
            }
            wy += 28
        }
        shapes.end()

        // 1. Unified sculpted island Pixmap composited cleanly into mapArea
        batch.begin()
        batch.color = Color.WHITE
        val area = mapLayout.mapArea
        batch.draw(mapTex, area.x, area.y, area.w, area.h)
        batch.end()

        // 2. Selection halos, valid neighbor rings, medallion backgrounds, and drag-to-march arrow
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        for (i in topo.nodes.indices) {
            val node = topo.nodes[i]
            val shire = state.shires.getValue(node.id)
            val cx = mapLayout.mapToWorldX(node.centerX)
            val cy = mapLayout.mapToWorldY(node.centerY)
            val owner = shire.owner
            val ownerCol = if (owner != null) (houseColors[owner] ?: neutralRing) else neutralRing

            if (node.id == selectedShireId) {
                shapes.color = selectedGlowColor
                shapes.circle(cx, cy, medallionR + 12f + pulse, 28)
            } else if (node.id in targetNeighborFlags.indices && targetNeighborFlags[node.id]) {
                shapes.color = if (owner == activeId) reinforceRingColor else attackRingColor
                shapes.circle(cx, cy, medallionR + 9f + pulse * 0.8f, 26)
            }

            // Crisp dark medallion with owner-colored rim
            shapes.color = if (node.id == selectedShireId) GameUiPalette.ROYAL_GOLD else ownerCol
            shapes.circle(cx, cy, medallionR + 2.6f, 26)
            shapes.color = medallionFill
            shapes.circle(cx, cy, medallionR, 26)
        }

        // Live Drag-to-March arrow
        if (marchOriginShireId != null && marchTargetShireId != null) {
            val from = topo.node(marchOriginShireId)
            val to = topo.node(marchTargetShireId)
            val fx = mapLayout.mapToWorldX(from.centerX)
            val fy = mapLayout.mapToWorldY(from.centerY)
            val tx = mapLayout.mapToWorldX(to.centerX)
            val ty = mapLayout.mapToWorldY(to.centerY)

            val arrowColor = when (marchPreview?.oddsLabel) {
                BattleOddsLabel.FAVORED -> GameUiPalette.ACCENT_SUCCESS
                BattleOddsLabel.EVEN -> GameUiPalette.ACCENT_WARN
                BattleOddsLabel.SIEGE_REQUIRED -> GameUiPalette.ROYAL_GOLD
                else -> GameUiPalette.ACCENT_DANGER
            }
            shapes.color = arrowColor
            shapes.rectLine(fx, fy, tx, ty, 6f)
            val angle = atan2(ty - fy, tx - fx)
            val headLen = 16f
            shapes.triangle(
                tx, ty,
                tx - cos(angle - 0.5f) * headLen, ty - sin(angle - 0.5f) * headLen,
                tx - cos(angle + 0.5f) * headLen, ty - sin(angle + 0.5f) * headLen,
            )
        }
        shapes.end()

        // 3. Crests & Fortified Stone Keep silhouettes (cleanly non-overlapping)
        batch.begin()
        val crestSize = if (isDense) 24f else 30f
        val keepSize = if (isDense) 20f else 24f
        for (i in topo.nodes.indices) {
            val node = topo.nodes[i]
            val shire = state.shires.getValue(node.id)
            val cx = mapLayout.mapToWorldX(node.centerX)
            val cy = mapLayout.mapToWorldY(node.centerY)
            val owner = shire.owner
            val bob = if (node.id == selectedShireId) sin(pulseTime * 4f) * 1.5f else 0f

            if (owner != null) {
                batch.color = Color.WHITE
                batch.draw(sprites.crestFor(owner), cx - crestSize * 0.5f, cy - crestSize * 0.5f + bob, crestSize, crestSize)
            } else {
                batch.color = neutralRing
                batch.draw(sprites.mapBannerArmy, cx - 10f, cy - 11f, 20f, 22f)
                batch.color = Color.WHITE
            }

            if (shire.hasKeep) {
                batch.color = Color.WHITE
                batch.draw(sprites.mapKeepStone, cx - medallionR - 9f, cy + 4f, keepSize, keepSize)
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // 4. Crisp Garrison Strength Badges, Shire Name Pills, and Minigame Cue Chips
        val nameScale = fontScaleFactor * (if (isDense) UiTypography.MAP_DENSE else UiTypography.COMPACT)
        val countScale = fontScaleFactor * (if (isDense) UiTypography.COMPACT else UiTypography.BODY)
        val cueScale = fontScaleFactor * UiTypography.MAP_DENSE
        val nameMaxW = if (isDense) 106f else 136f
        val nameOffsetY = if (isDense) -29f else -34f
        val badgeOffsetX = if (isDense) 18f else 22f
        val badgeOffsetY = if (isDense) 14f else 16f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in topo.nodes.indices) {
            val node = topo.nodes[i]
            val shire = state.shires.getValue(node.id)
            val cx = mapLayout.mapToWorldX(node.centerX)
            val cy = mapLayout.mapToWorldY(node.centerY)
            val owner = shire.owner

            // Name pill below medallion
            font.data.setScale(nameScale)
            layout.setText(font, node.name)
            val fittedNameScale = UiTypography.fitScale(nameScale, layout.width, nameMaxW)
            if (fittedNameScale != nameScale) {
                font.data.setScale(fittedNameScale)
                layout.setText(font, node.name)
            }
            val pillW = layout.width + 12f
            val pillH = layout.height + 7f
            GameUiPrimitives.drawRoundedRectFilled(
                shapes,
                cx - pillW * 0.5f,
                cy + nameOffsetY - pillH * 0.5f,
                pillW,
                pillH,
                6f,
                GameUiPalette.MAP_PILL_BG,
            )

            // Garrison count pill at top-right (always exact, zero '?' fog)
            val countStr = "${shire.garrison.totalUnits}"
            font.data.setScale(countScale)
            layout.setText(font, countStr)
            val badgeW = max(26f, layout.width + 10f)
            val badgeH = layout.height + 7f
            val bx = cx + badgeOffsetX - badgeW * 0.5f
            val by = cy + badgeOffsetY - badgeH * 0.5f
            val badgeBorder = if (owner == activeId) GameUiPalette.ROYAL_GOLD else if (owner != null) (houseColors[owner] ?: neutralRing) else neutralRing
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx - 1.5f, by - 1.5f, badgeW + 3f, badgeH + 3f, 8f, badgeBorder)
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, badgeW, badgeH, 7f, GameUiPalette.MAP_PILL_BG)

            // Minigame cue pill above valid enemy neighbors
            val cue = if (node.id in targetNeighborMinigame.indices) targetNeighborMinigame[node.id] else null
            if (cue != null) {
                val cueLabel = shortCueLabel(cue)
                font.data.setScale(cueScale)
                layout.setText(font, cueLabel)
                val cw = layout.width + 12f
                val ch = layout.height + 6f
                val cyCue = cy + medallionR + 14f
                val cueBorder = when (cue) {
                    MinigameKind.SIEGE -> GameUiPalette.ROYAL_GOLD
                    MinigameKind.BALLISTA -> GameUiPalette.ACCENT_PRIMARY
                    else -> GameUiPalette.ACCENT_DANGER
                }
                GameUiPrimitives.drawRoundedRectFilled(shapes, cx - cw * 0.5f - 1.2f, cyCue - ch * 0.5f - 1.2f, cw + 2.4f, ch + 2.4f, 6f, cueBorder)
                GameUiPrimitives.drawRoundedRectFilled(shapes, cx - cw * 0.5f, cyCue - ch * 0.5f, cw, ch, 5f, GameUiPalette.SURFACE_HUD)
            }
        }
        shapes.end()

        // 5. Render text labels on top of pills
        batch.begin()
        for (i in topo.nodes.indices) {
            val node = topo.nodes[i]
            val shire = state.shires.getValue(node.id)
            val cx = mapLayout.mapToWorldX(node.centerX)
            val cy = mapLayout.mapToWorldY(node.centerY)
            val countStr = "${shire.garrison.totalUnits}"

            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                node.name,
                cx,
                cy + nameOffsetY,
                scale = nameScale,
                color = GameUiPalette.TEXT_PRIMARY,
                maxWidth = nameMaxW,
            )
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                countStr,
                cx + badgeOffsetX,
                cy + badgeOffsetY,
                scale = countScale,
                color = if (shire.owner == activeId) GameUiPalette.ROYAL_GOLD else GameUiPalette.TEXT_PRIMARY,
            )

            val cue = if (node.id in targetNeighborMinigame.indices) targetNeighborMinigame[node.id] else null
            if (cue != null) {
                val cueColor = when (cue) {
                    MinigameKind.SIEGE -> GameUiPalette.ROYAL_GOLD
                    MinigameKind.BALLISTA -> GameUiPalette.ACCENT_PRIMARY
                    else -> GameUiPalette.ACCENT_DANGER
                }
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    shortCueLabel(cue),
                    cx,
                    cy + medallionR + 14f,
                    scale = cueScale,
                    color = cueColor,
                )
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // 6. Live Drag-to-March preview pill
        if (marchOriginShireId != null && marchTargetShireId != null && marchPreview != null) {
            val to = topo.node(marchTargetShireId)
            val minPillX = area.x + 146f
            val maxPillX = (area.right - 146f).coerceAtLeast(minPillX)
            val minPillY = area.y + 24f
            val maxPillY = (area.top - 24f).coerceAtLeast(minPillY)
            val tx = mapLayout.mapToWorldX(to.centerX).coerceIn(minPillX, maxPillX)
            val ty = (mapLayout.mapToWorldY(to.centerY) + 52f).coerceIn(minPillY, maxPillY)
            val cue = CampaignEngine.attackMinigameFor(state, marchOriginShireId, marchTargetShireId)
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            drawCardBox(
                shapes,
                tx - 142f,
                ty - 20f,
                284f,
                40f,
                fill = GameUiPalette.SURFACE_CARD,
                border = GameUiPalette.ROYAL_GOLD,
                radius = 10f,
            )
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                "${shortCueLabel(cue)}: ${marchPreview.oddsLabel.label} (${marchPreview.attackScore.toInt()} vs ${marchPreview.defenseScore.toInt()})",
                tx,
                ty,
                scale = fontScaleFactor * UiTypography.BODY,
                color = GameUiPalette.TEXT_PRIMARY,
                maxWidth = 266f,
            )
            batch.end()
        }
    }

    private fun shortCueLabel(kind: MinigameKind): String = when (kind) {
        MinigameKind.SIEGE -> "SIEGE"
        MinigameKind.BALLISTA -> "BALLISTA"
        MinigameKind.BATTLE -> "BATTLE"
        MinigameKind.JOUST -> "JOUST"
        MinigameKind.RAID -> "RAID"
        MinigameKind.ARCHERY -> "ARCHERY"
    }

    private fun drawCardBox(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fill: Color,
        border: Color,
        radius: Float,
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
}
