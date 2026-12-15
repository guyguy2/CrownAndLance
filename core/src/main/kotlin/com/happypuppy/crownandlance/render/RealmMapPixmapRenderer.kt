package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.EdgeKind
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.RealmTopology
import com.happypuppy.crownandlance.sim.Season
import com.happypuppy.crownandlance.sim.ShireNode
import com.happypuppy.crownandlance.sim.ShireTerrain
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Generates a crisp 16-bit parchment-and-relief island Pixmap of Eldermere (960x540) once per
 * campaign/season/ownership/contrast change so per-frame map rendering is a single texture draw.
 */
class RealmMapPixmapRenderer {
    private var pixmap: Pixmap? = null
    private var texture: Texture? = null
    private var cachedSignature: Long = Long.MIN_VALUE

    private val scratchColor = Color()

    fun getOrRebuildTexture(state: CampaignState, highContrastBorders: Boolean): Texture {
        val sig = computeSignature(state, highContrastBorders)
        if (sig != cachedSignature || texture == null) {
            rebuild(state, highContrastBorders)
            cachedSignature = sig
        }
        return texture!!
    }

    private fun computeSignature(state: CampaignState, highContrastBorders: Boolean): Long {
        var h = 1469598103934665603L
        h = (h xor state.scale.ordinal.toLong()) * 1099511628211L
        h = (h xor state.season.ordinal.toLong()) * 1099511628211L
        h = (h xor if (highContrastBorders) 1L else 0L) * 1099511628211L
        for (id in state.shires.keys.sorted()) {
            val s = state.shires.getValue(id)
            h = (h xor ((s.owner?.ordinal ?: 99).toLong() * 31L + id)) * 1099511628211L
        }
        return h
    }

    private fun rebuild(state: CampaignState, highContrastBorders: Boolean) {
        val pm = pixmap ?: Pixmap(WIDTH, HEIGHT, Pixmap.Format.RGBA8888).also { pixmap = it }
        val topo = RealmMapCatalog.topology(state.scale)

        // 1. Deep 16-bit sea backdrop + subtle lat/long parchment grid
        pm.setColor(0.043f, 0.063f, 0.125f, 1f) // #0B1020
        pm.fill()

        pm.setColor(0.067f, 0.110f, 0.210f, 0.55f)
        for (y in 0 until HEIGHT step 36) {
            pm.drawLine(0, y, WIDTH, y)
        }
        for (x in 0 until WIDTH step 48) {
            pm.drawLine(x, 0, x, HEIGHT)
        }

        // 2. Unified island coastal water glow & foam halo (opaque layered circles avoid alpha seams)
        val haloR = if (state.scale == CampaignScale.QUICK_CROWN) 98 else 78
        pm.setColor(0.068f, 0.145f, 0.255f, 1f)
        for (node in topo.nodes) {
            pm.fillCircle(toPxX(node.centerX), toPxY(node.centerY), haloR + 22)
        }
        pm.setColor(0.115f, 0.235f, 0.375f, 1f)
        for (node in topo.nodes) {
            pm.fillCircle(toPxX(node.centerX), toPxY(node.centerY), haloR + 9)
        }

        // 3. Shire terrain polygons with House wash
        for (node in topo.nodes) {
            val shire = state.shires.getValue(node.id)
            drawShirePolygon(pm, node, shire.owner?.colorHex, state.season, highContrastBorders)
            drawTerrainRelief(pm, node, state.season)
        }

        // 4. Connections (land roads, stone bridges, winter ice)
        drawEdges(pm, topo, state.season)

        val tex = texture
        if (tex == null) {
            texture = Texture(pm).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        } else {
            tex.draw(pm, 0, 0)
        }
    }

    private fun drawShirePolygon(
        pm: Pixmap,
        node: ShireNode,
        ownerColorHex: String?,
        season: Season,
        highContrastBorders: Boolean,
    ) {
        val pts = node.polygon
        if (pts.size < 3) return
        val xs = IntArray(pts.size) { toPxX(pts[it].x) }
        val ys = IntArray(pts.size) { toPxY(pts[it].y) }

        val (br, bg, bb) = baseTerrainRgb(node.terrain, season)
        val (fr, fg, fb) = if (ownerColorHex != null) {
            Color.valueOf(ownerColorHex).let { c ->
                Triple(
                    br * 0.56f + c.r * 0.44f,
                    bg * 0.56f + c.g * 0.44f,
                    bb * 0.56f + c.b * 0.44f,
                )
            }
        } else {
            Triple(br, bg, bb)
        }

        pm.setColor(fr.coerceIn(0f, 1f), fg.coerceIn(0f, 1f), fb.coerceIn(0f, 1f), 1f)
        val cx = toPxX(node.centerX)
        val cy = toPxY(node.centerY)
        for (i in pts.indices) {
            val j = (i + 1) % pts.size
            pm.fillTriangle(cx, cy, xs[i], ys[i], xs[j], ys[j])
        }

        // Crisp 16-bit polygon outline
        if (highContrastBorders && ownerColorHex != null) {
            Color.valueOf(ownerColorHex).let { c ->
                pm.setColor(c.r, c.g, c.b, 0.95f)
            }
        } else {
            pm.setColor(0.08f, 0.11f, 0.18f, 0.92f)
        }
        for (i in pts.indices) {
            val j = (i + 1) % pts.size
            pm.drawLine(xs[i], ys[i], xs[j], ys[j])
            if (highContrastBorders) {
                pm.drawLine(xs[i] + 1, ys[i], xs[j] + 1, ys[j])
                pm.drawLine(xs[i], ys[i] + 1, xs[j], ys[j] + 1)
            }
        }
    }

    private fun drawTerrainRelief(pm: Pixmap, node: ShireNode, season: Season) {
        val cx = toPxX(node.centerX)
        val cy = toPxY(node.centerY)
        when (node.terrain) {
            ShireTerrain.HIGHLAND -> {
                pm.setColor(0.32f, 0.36f, 0.44f, 0.75f)
                pm.fillTriangle(cx - 26, cy + 12, cx - 12, cy - 10, cx + 2, cy + 12)
                pm.fillTriangle(cx - 6, cy + 15, cx + 10, cy - 12, cx + 26, cy + 15)
                if (season == Season.WINTER) {
                    pm.setColor(0.88f, 0.95f, 1f, 0.85f)
                    pm.fillTriangle(cx - 17, cy - 2, cx - 12, cy - 10, cx - 7, cy - 2)
                    pm.fillTriangle(cx + 5, cy - 3, cx + 10, cy - 12, cx + 15, cy - 3)
                }
            }
            ShireTerrain.FOREST -> {
                pm.setColor(0.08f, 0.30f, 0.18f, 0.85f)
                for (ox in listOf(-18, 0, 16)) {
                    val oy = if (ox == 0) -6 else 6
                    pm.fillTriangle(cx + ox - 8, cy + oy + 8, cx + ox, cy + oy - 8, cx + ox + 8, cy + oy + 8)
                }
            }
            ShireTerrain.MARSH -> {
                pm.setColor(0.16f, 0.34f, 0.34f, 0.72f)
                pm.fillRectangle(cx - 22, cy + 6, 18, 3)
                pm.fillRectangle(cx + 2, cy - 4, 20, 3)
                pm.fillRectangle(cx - 10, cy + 14, 16, 2)
            }
            ShireTerrain.COAST -> {
                pm.setColor(0.76f, 0.72f, 0.56f, 0.50f)
                pm.fillRectangle(cx - 18, cy + 14, 36, 3)
            }
            ShireTerrain.HEARTLAND -> {
                pm.setColor(0.55f, 0.65f, 0.32f, 0.45f)
                pm.fillRectangle(cx - 18, cy + 10, 12, 2)
                pm.fillRectangle(cx + 6, cy + 14, 14, 2)
            }
        }
    }

    private fun drawEdges(pm: Pixmap, topo: RealmTopology, season: Season) {
        for (e in topo.edges) {
            if (e.kind == EdgeKind.WINTER_ICE && season != Season.WINTER) continue
            val a = topo.node(e.a)
            val b = topo.node(e.b)
            val x1 = toPxX(a.centerX)
            val y1 = toPxY(a.centerY)
            val x2 = toPxX(b.centerX)
            val y2 = toPxY(b.centerY)

            when (e.kind) {
                EdgeKind.LAND -> pm.setColor(0.65f, 0.56f, 0.40f, 0.55f)
                EdgeKind.BRIDGE -> pm.setColor(0.95f, 0.76f, 0.32f, 0.85f)
                EdgeKind.WINTER_ICE -> pm.setColor(0.40f, 0.91f, 0.98f, 0.90f)
            }

            // Dotted medieval road/bridge line
            val steps = 14
            for (s in 2 until steps - 1 step 2) {
                val t0 = s.toFloat() / steps
                val t1 = (s + 1).toFloat() / steps
                val sx = (x1 + (x2 - x1) * t0).toInt()
                val sy = (y1 + (y2 - y1) * t0).toInt()
                val ex = (x1 + (x2 - x1) * t1).toInt()
                val ey = (y1 + (y2 - y1) * t1).toInt()
                pm.drawLine(sx, sy, ex, ey)
                pm.drawLine(sx + 1, sy, ex + 1, ey)
            }
        }
    }

    private fun baseTerrainRgb(terrain: ShireTerrain, season: Season): Triple<Float, Float, Float> {
        val base = when (terrain) {
            ShireTerrain.HEARTLAND -> Triple(0.20f, 0.32f, 0.20f)
            ShireTerrain.HIGHLAND -> Triple(0.22f, 0.24f, 0.30f)
            ShireTerrain.COAST -> Triple(0.20f, 0.30f, 0.34f)
            ShireTerrain.FOREST -> Triple(0.12f, 0.26f, 0.18f)
            ShireTerrain.MARSH -> Triple(0.16f, 0.25f, 0.26f)
        }
        return when (season) {
            Season.SPRING -> Triple(base.first * 0.95f, base.second * 1.12f, base.third * 0.95f)
            Season.SUMMER -> Triple(base.first * 1.08f, base.second * 1.04f, base.third * 0.90f)
            Season.AUTUMN -> Triple(base.first * 1.18f, base.second * 0.94f, base.third * 0.85f)
            Season.WINTER -> Triple(base.first + 0.12f, base.second + 0.14f, base.third + 0.18f)
        }
    }

    /**
     * Converts normalized [0..1] map X to Pixmap X (Pixmap is Y-down, map area padded inside 960x540).
     */
    private fun toPxX(nx: Float): Int = (MAP_LEFT + nx * MAP_W).toInt()

    /**
     * Converts normalized Y-up [0..1] map Y to Pixmap Y-down pixel coordinate.
     */
    private fun toPxY(ny: Float): Int {
        val worldY = MAP_BOTTOM + ny * MAP_H
        return (HEIGHT - worldY).toInt()
    }

    fun dispose() {
        texture?.dispose()
        texture = null
        pixmap?.dispose()
        pixmap = null
        cachedSignature = Long.MIN_VALUE
    }

    companion object {
        const val WIDTH = 960
        const val HEIGHT = 540
        const val MAP_LEFT = 80f
        const val MAP_W = 800f
        const val MAP_BOTTOM = 84f
        const val MAP_H = 392f

        fun mapToWorldX(nx: Float): Float = MAP_LEFT + nx * MAP_W
        fun mapToWorldY(ny: Float): Float = MAP_BOTTOM + ny * MAP_H
    }
}
