package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.crownandlance.sim.BattlePreview
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.EdgeKind
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.RealmTopology
import com.happypuppy.crownandlance.sim.Season
import com.happypuppy.crownandlance.sim.UnitCosts
import com.happypuppy.crownandlance.ui.GameUiPalette
import com.happypuppy.crownandlance.ui.GameUiPrimitives
import com.happypuppy.crownandlance.ui.UiTypography
import java.util.EnumMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class CampaignMapRenderer(
    private val sprites: CrownSprites,
    private val mapPixmapRenderer: RealmMapPixmapRenderer,
    private val fontScaleFactor: Float,
) {
    private val layout = GlyphLayout()
    private val houseColors = EnumMap<HouseId, Color>(HouseId::class.java).apply {
        HouseId.entries.forEach { put(it, Color.valueOf(it.colorHex)) }
    }
    private val selectedHighlightColor = Color(0.133f, 0.827f, 0.933f, 0.24f)
    private val scoutedShireFlags = BooleanArray(32)
    private var lastScoutedStateRef: CampaignState? = null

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
    ) {
        val mapTex = mapPixmapRenderer.getOrRebuildTexture(state, highContrastBorders)
        val topo = RealmMapCatalog.topology(state.scale)

        // 1. Procedural Pixmap island backdrop
        batch.begin()
        batch.color = Color.WHITE
        batch.draw(mapTex, 0f, 0f, RealmMapPixmapRenderer.WIDTH.toFloat(), RealmMapPixmapRenderer.HEIGHT.toFloat())
        batch.end()

        // 2. Selection marker and Drag-to-March arrow
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        if (selectedShireId != null) {
            val selNode = topo.node(selectedShireId)
            val sx = RealmMapPixmapRenderer.mapToWorldX(selNode.centerX)
            val sy = RealmMapPixmapRenderer.mapToWorldY(selNode.centerY)
            shapes.color = selectedHighlightColor
            shapes.circle(sx, sy, 38f)
        }

        if (marchOriginShireId != null && marchTargetShireId != null) {
            val from = topo.node(marchOriginShireId)
            val to = topo.node(marchTargetShireId)
            val fx = RealmMapPixmapRenderer.mapToWorldX(from.centerX)
            val fy = RealmMapPixmapRenderer.mapToWorldY(from.centerY)
            val tx = RealmMapPixmapRenderer.mapToWorldX(to.centerX)
            val ty = RealmMapPixmapRenderer.mapToWorldY(to.centerY)

            val arrowColor = when (marchPreview?.oddsLabel) {
                com.happypuppy.crownandlance.sim.BattleOddsLabel.FAVORED -> GameUiPalette.ACCENT_SUCCESS
                com.happypuppy.crownandlance.sim.BattleOddsLabel.EVEN -> GameUiPalette.ACCENT_WARN
                com.happypuppy.crownandlance.sim.BattleOddsLabel.SIEGE_REQUIRED -> GameUiPalette.ACCENT_PRIMARY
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

        // 3. Keeps, Heraldic Crests & Army Banners
        val activeHouse = state.activeHouse
        updateScoutedFlags(state, topo)

        batch.begin()
        for (node in topo.nodes) {
            val shire = state.shires.getValue(node.id)
            val cx = RealmMapPixmapRenderer.mapToWorldX(node.centerX)
            val cy = RealmMapPixmapRenderer.mapToWorldY(node.centerY)

            if (shire.hasKeep) {
                batch.color = Color.WHITE
                batch.draw(sprites.mapKeepStone, cx - 22f, cy - 8f, 32f, 32f)
            }

            val owner = shire.owner
            if (owner != null) {
                batch.color = Color.WHITE
                val bob = if (node.id == selectedShireId) sin(pulseTime * 4f) * 2f else 0f
                batch.draw(sprites.crestFor(owner), cx + 6f, cy - 2f + bob, 24f, 24f)

                batch.color = houseColors[owner]
                batch.draw(sprites.mapBannerArmy, cx - 30f, cy - 22f, 22f, 22f)
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // 4. High-contrast dark pills behind shire names & garrison counts so map labels stay razor-legible
        val isDense = state.scale == CampaignScale.GRAND_REALM
        val nameScale = fontScaleFactor * (if (isDense) UiTypography.MAP_DENSE else UiTypography.COMPACT)
        val countScale = fontScaleFactor * (if (isDense) UiTypography.COMPACT else UiTypography.BODY)
        val nameMaxW = if (isDense) 114f else 148f
        val nameOffsetY = if (isDense) -26f else -30f
        val countOffsetX = -20f
        val countOffsetY = 18f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (node in topo.nodes) {
            val shire = state.shires.getValue(node.id)
            val cx = RealmMapPixmapRenderer.mapToWorldX(node.centerX)
            val cy = RealmMapPixmapRenderer.mapToWorldY(node.centerY)
            val owner = shire.owner
            val isScouted = node.id in scoutedShireFlags.indices && scoutedShireFlags[node.id]
            val canSeeExact = owner == state.activeHouseId || owner == null || isScouted || activeHouse.scouts >= UnitCosts.MAX_SCOUTS
            val countStr = if (canSeeExact) "${shire.garrison.totalUnits}" else "?"

            font.data.setScale(nameScale)
            layout.setText(font, node.name)
            val fittedNameScale = UiTypography.fitScale(nameScale, layout.width, nameMaxW)
            if (fittedNameScale != nameScale) {
                font.data.setScale(fittedNameScale)
                layout.setText(font, node.name)
            }
            val pillW = layout.width + 14f
            val pillH = layout.height + 8f
            GameUiPrimitives.drawRoundedRectFilled(
                shapes,
                cx - pillW * 0.5f,
                cy + nameOffsetY - pillH * 0.5f,
                pillW,
                pillH,
                6f,
                GameUiPalette.MAP_PILL_BG,
            )

            font.data.setScale(countScale)
            layout.setText(font, countStr)
            val badgeW = max(28f, layout.width + 12f)
            val badgeH = layout.height + 8f
            val bx = cx + countOffsetX - badgeW * 0.5f
            val by = cy + countOffsetY - badgeH * 0.5f
            GameUiPrimitives.drawRoundedRectFilled(
                shapes,
                bx - 1.2f,
                by - 1.2f,
                badgeW + 2.4f,
                badgeH + 2.4f,
                8f,
                if (owner == state.activeHouseId) GameUiPalette.ROYAL_GOLD else GameUiPalette.BORDER_SUBTLE,
            )
            GameUiPrimitives.drawRoundedRectFilled(
                shapes,
                bx,
                by,
                badgeW,
                badgeH,
                7f,
                GameUiPalette.MAP_PILL_BG,
            )
        }
        shapes.end()

        // 5. Crisp shire names & garrison counts
        batch.begin()
        for (node in topo.nodes) {
            val shire = state.shires.getValue(node.id)
            val cx = RealmMapPixmapRenderer.mapToWorldX(node.centerX)
            val cy = RealmMapPixmapRenderer.mapToWorldY(node.centerY)
            val owner = shire.owner
            val isScouted = node.id in scoutedShireFlags.indices && scoutedShireFlags[node.id]
            val canSeeExact = owner == state.activeHouseId || owner == null || isScouted || activeHouse.scouts >= UnitCosts.MAX_SCOUTS
            val countStr = if (canSeeExact) "${shire.garrison.totalUnits}" else "?"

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
                cx + countOffsetX,
                cy + countOffsetY,
                scale = countScale,
                color = GameUiPalette.ROYAL_GOLD,
            )
        }
        batch.color = Color.WHITE
        batch.end()

        // 6. Optional Live Odds Preview Pill on March Drag
        if (marchOriginShireId != null && marchTargetShireId != null && marchPreview != null) {
            val to = topo.node(marchTargetShireId)
            val tx = RealmMapPixmapRenderer.mapToWorldX(to.centerX).coerceIn(155f, 805f)
            val ty = (RealmMapPixmapRenderer.mapToWorldY(to.centerY) + 52f).coerceIn(124f, 452f)
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            drawCardBox(
                shapes,
                tx - 134f,
                ty - 22f,
                268f,
                44f,
                fill = GameUiPalette.SURFACE_CARD,
                border = GameUiPalette.ACCENT_PRIMARY,
                radius = 12f,
            )
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                "${marchPreview.oddsLabel.label} (${marchPreview.attackScore.toInt()} vs ${marchPreview.defenseScore.toInt()})",
                tx,
                ty,
                scale = fontScaleFactor * UiTypography.BUTTON,
                color = GameUiPalette.TEXT_PRIMARY,
                maxWidth = 248f,
            )
            batch.end()
        }
    }

    private fun updateScoutedFlags(state: CampaignState, topo: RealmTopology) {
        if (lastScoutedStateRef === state) return
        lastScoutedStateRef = state
        for (i in scoutedShireFlags.indices) {
            scoutedShireFlags[i] = false
        }
        val activeHouse = state.activeHouse
        if (activeHouse.scouts <= 0) return

        val activeId = activeHouse.id
        for (i in topo.nodes.indices) {
            val id = topo.nodes[i].id
            if (id in scoutedShireFlags.indices && state.shires[id]?.owner == activeId) {
                scoutedShireFlags[id] = true
            }
        }
        val isWinter = state.season == Season.WINTER
        for (i in topo.edges.indices) {
            val e = topo.edges[i]
            if (e.kind == EdgeKind.WINTER_ICE && !isWinter) continue
            if (state.shires[e.a]?.owner == activeId && e.b in scoutedShireFlags.indices) {
                scoutedShireFlags[e.b] = true
            }
            if (state.shires[e.b]?.owner == activeId && e.a in scoutedShireFlags.indices) {
                scoutedShireFlags[e.a] = true
            }
        }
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
