package com.happypuppy.crownandlance.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.happypuppy.crownandlance.sim.CampaignScale
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.EdgeKind
import com.happypuppy.crownandlance.sim.HouseId
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.RealmTopology
import com.happypuppy.crownandlance.sim.Season
import com.happypuppy.crownandlance.sim.ShireNode
import com.happypuppy.crownandlance.sim.ShireTerrain
import com.happypuppy.crownandlance.ui.ControlBounds
import com.happypuppy.crownandlance.ui.RealmMapLayout
import java.util.EnumMap
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates a cohesive 16-bit island map Pixmap of Eldermere once per
 * campaign/season/ownership/contrast/viewport change. Uses a smooth metaball landmass + Voronoi
 * territory fill on a transparent sea layer (composited over a full-viewport ocean backdrop)
 * so shires form ONE unified island with crisp coastal contours and zero viewport edge seams.
 */
class RealmMapPixmapRenderer {
    private var pixmap: Pixmap? = null
    private var texture: Texture? = null
    private var cachedSignature: Long = Long.MIN_VALUE
    private var pixmapW: Int = 0
    private var pixmapH: Int = 0

    private val houseColors = EnumMap<HouseId, Color>(HouseId::class.java).apply {
        HouseId.entries.forEach { put(it, Color.valueOf(it.colorHex)) }
    }
    private val nodePxX = FloatArray(20)
    private val nodePxY = FloatArray(20)
    private val nodeFillR = FloatArray(20)
    private val nodeFillG = FloatArray(20)
    private val nodeFillB = FloatArray(20)
    private val nodeBorderR = FloatArray(20)
    private val nodeBorderG = FloatArray(20)
    private val nodeBorderB = FloatArray(20)
    private var ownerCell = IntArray((MAX_WIDTH / PIXEL_STEP) * (MAX_HEIGHT / PIXEL_STEP))

    private var baseR = 0f
    private var baseG = 0f
    private var baseB = 0f

    internal val hasCachedSignature: Boolean
        get() = cachedSignature != Long.MIN_VALUE

    fun getOrRebuildTexture(
        state: CampaignState,
        highContrastBorders: Boolean,
        mapLayout: RealmMapLayout,
    ): Texture {
        val targetW = quantizeDim(mapLayout.mapArea.w, MIN_WIDTH, MAX_WIDTH)
        val targetH = quantizeDim(mapLayout.mapArea.h, MIN_HEIGHT, MAX_HEIGHT)
        val sig = computeMapSignature(state, highContrastBorders, targetW, targetH)
        if (sig != cachedSignature || texture == null || targetW != pixmapW || targetH != pixmapH) {
            rebuild(state, highContrastBorders, mapLayout.mapArea, mapLayout.nodeBounds, targetW, targetH)
            cachedSignature = sig
        }
        return texture!!
    }

    fun invalidateTexture() {
        texture?.dispose()
        texture = null
        cachedSignature = Long.MIN_VALUE
    }

    internal fun computeSignature(state: CampaignState, highContrastBorders: Boolean): Long =
        computeMapSignature(state, highContrastBorders)

    private fun rebuild(
        state: CampaignState,
        highContrastBorders: Boolean,
        mapArea: ControlBounds,
        nodeBounds: ControlBounds,
        targetW: Int,
        targetH: Int,
    ) {
        if (pixmap == null || pixmapW != targetW || pixmapH != targetH) {
            texture?.dispose()
            texture = null
            pixmap?.dispose()
            pixmap = Pixmap(targetW, targetH, Pixmap.Format.RGBA8888)
            pixmapW = targetW
            pixmapH = targetH
            val neededCells = (targetW / PIXEL_STEP) * (targetH / PIXEL_STEP)
            if (ownerCell.size < neededCells) {
                ownerCell = IntArray(neededCells)
            }
        }
        val pm = pixmap!!
        val topo = RealmMapCatalog.topology(state.scale)
        val nodes = topo.nodes
        val count = nodes.size

        val scaleX = targetW / mapArea.w.coerceAtLeast(1f)
        val scaleY = targetH / mapArea.h.coerceAtLeast(1f)
        val nodeOffsetX = (nodeBounds.x - mapArea.x) * scaleX
        val nodeSpanW = nodeBounds.w * scaleX
        val nodeOffsetBottom = (nodeBounds.y - mapArea.y) * scaleY
        val nodeSpanH = nodeBounds.h * scaleY

        // Precompute node pixel centers and blended territory colors
        for (i in 0 until count) {
            val node = nodes[i]
            nodePxX[i] = nodeOffsetX + node.centerX * nodeSpanW
            nodePxY[i] = targetH - (nodeOffsetBottom + node.centerY * nodeSpanH)
            updateBaseTerrainRgb(node.terrain, state.season)
            val owner = state.shires[node.id]?.owner
            val ownerColor = if (owner != null) houseColors[owner] else null
            if (ownerColor != null) {
                nodeFillR[i] = (baseR * 0.48f + ownerColor.r * 0.52f).coerceIn(0f, 1f)
                nodeFillG[i] = (baseG * 0.48f + ownerColor.g * 0.52f).coerceIn(0f, 1f)
                nodeFillB[i] = (baseB * 0.48f + ownerColor.b * 0.52f).coerceIn(0f, 1f)
                nodeBorderR[i] = ownerColor.r
                nodeBorderG[i] = ownerColor.g
                nodeBorderB[i] = ownerColor.b
            } else {
                nodeFillR[i] = (baseR * 1.12f).coerceIn(0f, 1f)
                nodeFillG[i] = (baseG * 1.12f).coerceIn(0f, 1f)
                nodeFillB[i] = (baseB * 1.12f).coerceIn(0f, 1f)
                nodeBorderR[i] = 0.24f
                nodeBorderG[i] = 0.32f
                nodeBorderB[i] = 0.38f
            }
        }

        // 1. Clear to transparent sea so the full-viewport ocean backdrop shows seamlessly
        pm.blending = Pixmap.Blending.None
        pm.setColor(0f, 0f, 0f, 0f)
        pm.fill()
        pm.blending = Pixmap.Blending.SourceOver

        // 2. Unified sculpted island landmass (smooth metaball + Voronoi territory regions on 2x2 pixel grid)
        val gw = targetW / PIXEL_STEP
        val gh = targetH / PIXEL_STEP
        val geoSpan = sqrt((nodeSpanW * nodeSpanH).coerceAtLeast(1f))
        val sigma = geoSpan * (if (state.scale == CampaignScale.QUICK_CROWN) 0.164f else 0.132f)
        val invTwoSigmaSq = 1f / (2f * sigma * sigma)
        val landThreshold = if (state.scale == CampaignScale.QUICK_CROWN) 0.58f else 0.54f
        val beachThreshold = landThreshold - 0.055f
        val shallowThreshold = landThreshold - 0.16f
        val reefThreshold = landThreshold - 0.28f

        for (gy in 0 until gh) {
            val py = gy * PIXEL_STEP + 1f
            for (gx in 0 until gw) {
                val px = gx * PIXEL_STEP + 1f
                var field = 0f
                var nearestIdx = 0
                var bestDistSq = Float.MAX_VALUE
                var secondDistSq = Float.MAX_VALUE

                for (i in 0 until count) {
                    val dx = px - nodePxX[i]
                    val dy = py - nodePxY[i]
                    val d2 = dx * dx + dy * dy
                    // Smooth falloff kernel for organic continuous coastline
                    val w = 1f / (1f + d2 * invTwoSigmaSq * 1.45f)
                    field += w * w
                    if (d2 < bestDistSq) {
                        secondDistSq = bestDistSq
                        bestDistSq = d2
                        nearestIdx = i
                    } else if (d2 < secondDistSq) {
                        secondDistSq = d2
                    }
                }

                // Gentle deterministic 16-bit coastline undulation (no random jitter)
                val wobble = 0.028f * sin(px * 0.035f + py * 0.021f) + 0.018f * cos(px * 0.062f - py * 0.048f)
                val f = field + wobble
                val cellIdx = gy * gw + gx

                if (f >= landThreshold) {
                    ownerCell[cellIdx] = nearestIdx
                    // Subtle parchment highlight gradient inside each territory
                    val d1 = sqrt(bestDistSq)
                    val d2 = sqrt(secondDistSq)
                    val edgeProximity = d2 - d1
                    val isBorder = edgeProximity < (if (highContrastBorders) 5.2f else 3.2f)
                    val isInnerRim = edgeProximity < 9.5f && highContrastBorders

                    if (isBorder) {
                        pm.setColor(0.06f, 0.09f, 0.14f, 1f)
                    } else if (isInnerRim) {
                        pm.setColor(
                            (nodeFillR[nearestIdx] * 0.55f + nodeBorderR[nearestIdx] * 0.45f).coerceIn(0f, 1f),
                            (nodeFillG[nearestIdx] * 0.55f + nodeBorderG[nearestIdx] * 0.45f).coerceIn(0f, 1f),
                            (nodeFillB[nearestIdx] * 0.55f + nodeBorderB[nearestIdx] * 0.45f).coerceIn(0f, 1f),
                            1f,
                        )
                    } else {
                        val shade = if ((gx + gy) % 2 == 0) 1.0f else 0.97f
                        pm.setColor(
                            (nodeFillR[nearestIdx] * shade).coerceIn(0f, 1f),
                            (nodeFillG[nearestIdx] * shade).coerceIn(0f, 1f),
                            (nodeFillB[nearestIdx] * shade).coerceIn(0f, 1f),
                            1f,
                        )
                    }
                    pm.fillRectangle(gx * PIXEL_STEP, gy * PIXEL_STEP, PIXEL_STEP, PIXEL_STEP)
                } else {
                    ownerCell[cellIdx] = -1
                    if (f >= beachThreshold) {
                        // Warm golden parchment shoreline
                        pm.setColor(0.76f, 0.67f, 0.48f, 1f)
                        pm.fillRectangle(gx * PIXEL_STEP, gy * PIXEL_STEP, PIXEL_STEP, PIXEL_STEP)
                    } else if (f >= shallowThreshold) {
                        // Crisp coastal turquoise surf ring (unified around whole island)
                        pm.setColor(0.115f, 0.295f, 0.435f, 1f)
                        pm.fillRectangle(gx * PIXEL_STEP, gy * PIXEL_STEP, PIXEL_STEP, PIXEL_STEP)
                    } else if (f >= reefThreshold) {
                        // Outer deep shoal contour
                        pm.setColor(0.068f, 0.165f, 0.285f, 1f)
                        pm.fillRectangle(gx * PIXEL_STEP, gy * PIXEL_STEP, PIXEL_STEP, PIXEL_STEP)
                    }
                }
            }
        }

        // 3. Subtle terrain relief accents placed away from center crests
        for (i in 0 until count) {
            drawTerrainAccent(pm, nodes[i], nodePxX[i].roundToInt(), nodePxY[i].roundToInt(), state.season)
        }

        // 4. Bold, unambiguous solid roads & bridges (drawn underneath shire medallions)
        drawSolidRoads(pm, topo, state.season, nodeOffsetX, nodeSpanW, nodeOffsetBottom, nodeSpanH, targetH)

        // 5. Tasteful medieval compass rose in bottom-left sea corner
        drawCompassRose(pm, 34, targetH - 34)

        val data = PixmapTextureData(pm, null, false, false, true)
        val tex = texture
        if (tex == null) {
            texture = Texture(data).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        } else {
            tex.load(data)
        }
    }

    private fun drawTerrainAccent(pm: Pixmap, node: ShireNode, cx: Int, cy: Int, season: Season) {
        when (node.terrain) {
            ShireTerrain.HIGHLAND -> {
                pm.setColor(0.24f, 0.28f, 0.36f, 0.72f)
                pm.fillTriangle(cx - 46, cy + 8, cx - 36, cy - 8, cx - 26, cy + 8)
                pm.fillTriangle(cx + 26, cy + 10, cx + 36, cy - 6, cx + 46, cy + 10)
                if (season == Season.WINTER) {
                    pm.setColor(0.90f, 0.96f, 1f, 0.85f)
                    pm.fillTriangle(cx - 39, cy - 3, cx - 36, cy - 8, cx - 33, cy - 3)
                    pm.fillTriangle(cx + 33, cy - 1, cx + 36, cy - 6, cx + 39, cy - 1)
                }
            }
            ShireTerrain.FOREST -> {
                pm.setColor(0.07f, 0.24f, 0.14f, 0.82f)
                pm.fillTriangle(cx - 44, cy + 6, cx - 38, cy - 8, cx - 32, cy + 6)
                pm.fillTriangle(cx + 32, cy + 8, cx + 38, cy - 6, cx + 44, cy + 8)
            }
            ShireTerrain.MARSH -> {
                pm.setColor(0.12f, 0.28f, 0.30f, 0.65f)
                pm.fillRectangle(cx - 46, cy + 4, 14, 3)
                pm.fillRectangle(cx + 32, cy + 6, 14, 3)
            }
            else -> Unit
        }
    }

    private fun drawSolidRoads(
        pm: Pixmap,
        topo: RealmTopology,
        season: Season,
        nodeOffsetX: Float,
        nodeSpanW: Float,
        nodeOffsetBottom: Float,
        nodeSpanH: Float,
        targetH: Int,
    ) {
        for (e in topo.edges) {
            if (e.kind == EdgeKind.WINTER_ICE && season != Season.WINTER) continue
            val a = topo.node(e.a)
            val b = topo.node(e.b)
            val x1 = (nodeOffsetX + a.centerX * nodeSpanW).roundToInt()
            val y1 = (targetH - (nodeOffsetBottom + a.centerY * nodeSpanH)).roundToInt()
            val x2 = (nodeOffsetX + b.centerX * nodeSpanW).roundToInt()
            val y2 = (targetH - (nodeOffsetBottom + b.centerY * nodeSpanH)).roundToInt()

            // Dark casing underneath for razor-sharp contrast over any terrain color
            pm.setColor(0.05f, 0.08f, 0.14f, 0.90f)
            drawThickSegment(pm, x1, y1, x2, y2, 3)

            // Crisp solid fill line
            when (e.kind) {
                EdgeKind.LAND -> pm.setColor(0.84f, 0.76f, 0.58f, 0.92f)
                EdgeKind.BRIDGE -> pm.setColor(0.96f, 0.72f, 0.22f, 0.98f)
                EdgeKind.WINTER_ICE -> pm.setColor(0.42f, 0.92f, 0.98f, 0.96f)
            }
            drawThickSegment(pm, x1, y1, x2, y2, 1)

            // Bridge pier marker at midpoint so crossings read instantly
            if (e.kind == EdgeKind.BRIDGE) {
                val mx = (x1 + x2) / 2
                val my = (y1 + y2) / 2
                pm.setColor(0.08f, 0.11f, 0.18f, 1f)
                pm.fillCircle(mx, my, 6)
                pm.setColor(0.96f, 0.74f, 0.24f, 1f)
                pm.fillCircle(mx, my, 4)
            }
        }
    }

    private fun drawThickSegment(pm: Pixmap, x1: Int, y1: Int, x2: Int, y2: Int, halfWidth: Int) {
        for (dy in -halfWidth..halfWidth) {
            for (dx in -halfWidth..halfWidth) {
                if (dx * dx + dy * dy <= halfWidth * halfWidth + 1) {
                    pm.drawLine(x1 + dx, y1 + dy, x2 + dx, y2 + dy)
                }
            }
        }
    }

    private fun drawCompassRose(pm: Pixmap, cx: Int, cy: Int) {
        pm.setColor(0.24f, 0.36f, 0.52f, 0.75f)
        pm.drawCircle(cx, cy, 18)
        pm.fillTriangle(cx, cy - 22, cx - 5, cy, cx + 5, cy)
        pm.fillTriangle(cx, cy + 22, cx - 4, cy, cx + 4, cy)
        pm.fillTriangle(cx - 22, cy, cx, cy - 4, cx, cy + 4)
        pm.fillTriangle(cx + 22, cy, cx, cy - 4, cx, cy + 4)
        pm.setColor(0.96f, 0.74f, 0.24f, 0.85f)
        pm.fillCircle(cx, cy, 4)
    }

    private fun updateBaseTerrainRgb(terrain: ShireTerrain, season: Season) {
        when (terrain) {
            ShireTerrain.HEARTLAND -> {
                baseR = 0.24f
                baseG = 0.42f
                baseB = 0.24f
            }
            ShireTerrain.HIGHLAND -> {
                baseR = 0.30f
                baseG = 0.32f
                baseB = 0.38f
            }
            ShireTerrain.COAST -> {
                baseR = 0.28f
                baseG = 0.42f
                baseB = 0.38f
            }
            ShireTerrain.FOREST -> {
                baseR = 0.14f
                baseG = 0.34f
                baseB = 0.22f
            }
            ShireTerrain.MARSH -> {
                baseR = 0.18f
                baseG = 0.32f
                baseB = 0.33f
            }
        }
        when (season) {
            Season.SPRING -> {
                baseR *= 0.96f
                baseG *= 1.10f
                baseB *= 0.96f
            }
            Season.SUMMER -> {
                baseR *= 1.06f
                baseG *= 1.04f
                baseB *= 0.90f
            }
            Season.AUTUMN -> {
                baseR *= 1.16f
                baseG *= 0.94f
                baseB *= 0.84f
            }
            Season.WINTER -> {
                baseR += 0.14f
                baseG += 0.16f
                baseB += 0.20f
            }
        }
    }

    fun dispose() {
        texture?.dispose()
        texture = null
        pixmap?.dispose()
        pixmap = null
        pixmapW = 0
        pixmapH = 0
        cachedSignature = Long.MIN_VALUE
    }

    companion object {
        const val WIDTH = 960
        const val HEIGHT = 540
        private const val MIN_WIDTH = 320
        private const val MAX_WIDTH = 1024
        private const val MIN_HEIGHT = 220
        private const val MAX_HEIGHT = 680
        private const val PIXEL_STEP = 2

        const val MAP_LEFT = 56f
        const val MAP_W = 848f
        const val MAP_BOTTOM = 166f
        const val MAP_H = 266f

        fun mapToWorldX(nx: Float): Float = MAP_LEFT + nx * MAP_W
        fun mapToWorldY(ny: Float): Float = MAP_BOTTOM + ny * MAP_H

        private fun quantizeDim(raw: Float, minVal: Int, maxVal: Int): Int {
            val clamped = raw.roundToInt().coerceIn(minVal, maxVal)
            return ((clamped + 7) and 7.inv()).coerceIn(minVal, maxVal)
        }

        fun computeMapSignature(
            state: CampaignState,
            highContrastBorders: Boolean,
            targetW: Int = WIDTH,
            targetH: Int = HEIGHT,
        ): Long {
            var h = 1469598103934665603L
            h = (h xor state.scale.ordinal.toLong()) * 1099511628211L
            h = (h xor state.season.ordinal.toLong()) * 1099511628211L
            h = (h xor if (highContrastBorders) 1L else 0L) * 1099511628211L
            h = (h xor targetW.toLong()) * 1099511628211L
            h = (h xor targetH.toLong()) * 1099511628211L
            val nodes = RealmMapCatalog.topology(state.scale).nodes
            for (i in nodes.indices) {
                val id = nodes[i].id
                val s = state.shires[id] ?: continue
                h = (h xor ((s.owner?.ordinal ?: 99).toLong() * 31L + id)) * 1099511628211L
            }
            return h
        }
    }
}
