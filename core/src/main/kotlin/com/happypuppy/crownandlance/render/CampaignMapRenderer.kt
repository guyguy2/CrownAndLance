package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.crownandlance.sim.BattlePreview
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.UnitCosts
import com.happypuppy.crownandlance.ui.GameUiPalette
import com.happypuppy.crownandlance.ui.GameUiPrimitives
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class CampaignMapRenderer(
    private val sprites: CrownSprites,
    private val mapPixmapRenderer: RealmMapPixmapRenderer,
    private val fontScaleFactor: Float,
) {
    private val scratchColor = Color()
    private val layout = GlyphLayout()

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
            shapes.color = Color(0.133f, 0.827f, 0.933f, 0.20f)
            shapes.circle(sx, sy, 36f)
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
        val scoutedShires = if (activeHouse.scouts > 0) {
            state.shires.keys.filter { sId ->
                state.shires[sId]?.owner == activeHouse.id ||
                    topo.neighborsOf(sId, state.season).any { state.shires[it]?.owner == activeHouse.id }
            }.toSet()
        } else {
            emptySet()
        }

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

                scratchColor.set(Color.valueOf(owner.colorHex))
                batch.color = scratchColor
                batch.draw(sprites.mapBannerArmy, cx - 30f, cy - 22f, 22f, 22f)
            }

            // Shire name & unit count label
            batch.color = Color.WHITE
            val canSeeExact = owner == state.activeHouseId || owner == null || node.id in scoutedShires || activeHouse.scouts >= UnitCosts.MAX_SCOUTS
            val countStr = if (canSeeExact) "${shire.garrison.totalUnits}" else "?"
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                node.name,
                cx,
                cy - 28f,
                scale = fontScaleFactor * 0.62f,
                color = GameUiPalette.TEXT_PRIMARY,
            )
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                countStr,
                cx - 19f,
                cy + 14f,
                scale = fontScaleFactor * 0.64f,
                color = GameUiPalette.ROYAL_GOLD,
            )
        }
        batch.color = Color.WHITE
        batch.end()

        // 4. Optional Live Odds Preview Pill on March Drag
        if (marchOriginShireId != null && marchTargetShireId != null && marchPreview != null) {
            val to = topo.node(marchTargetShireId)
            val tx = RealmMapPixmapRenderer.mapToWorldX(to.centerX).coerceIn(130f, 830f)
            val ty = (RealmMapPixmapRenderer.mapToWorldY(to.centerY) + 48f).coerceIn(120f, 455f)
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            GameUiPrimitives.drawCard(
                shapes,
                com.happypuppy.crownandlance.ui.HitRect(tx - 88f, ty - 18f, 176f, 36f),
                fill = GameUiPalette.SURFACE_CARD,
                border = GameUiPalette.ACCENT_PRIMARY,
                radius = 10f,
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
                scale = fontScaleFactor * 0.68f,
                color = GameUiPalette.TEXT_PRIMARY,
            )
            batch.end()
        }
    }
}
