package com.happypuppy.crownandlance.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Crown & Lance HUD,
 * title/pause utility controls, modal close buttons, raid deck, and medieval action icons.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass
 * (with GameUiPrimitives.enableAlphaBlend() already called).
 */
object CrownUiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear unit vectors (zero per-frame trig)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    fun drawPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val barW = 5.2f * scale
        val barH = 18.0f * scale
        val gap = 6.0f * scale
        val corner = 1.8f * scale
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - gap * 0.5f - barW, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + gap * 0.5f, bottomY, barW, barH, corner, color)
    }

    fun drawHelpIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        drawArcStroke(shapes, cx, cy + 2.8f * scale, 2.3f * scale, 4.9f * scale, startDeg = 175f, endDeg = -45f, segments = 14)
        drawThickLine(shapes, cx + 2.5f * scale, cy + 0.3f * scale, cx, cy - 1.7f * scale, 2.5f * scale)
        shapes.rect(cx - 1.35f * scale, cy - 4.4f * scale, 2.7f * scale, 3.0f * scale)
        shapes.circle(cx, cy - 6.8f * scale, 1.55f * scale, 12)
    }

    fun drawInfoIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.2f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawSettingsGearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawTrophyIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Left and right chalice handles (ring + inner cutout)
        shapes.circle(cx - 8.2f * scale, cy + 5.4f * scale, 4.4f * scale, 14)
        shapes.circle(cx + 8.2f * scale, cy + 5.4f * scale, 4.4f * scale, 14)
        shapes.color = bgCutout
        shapes.circle(cx - 8.2f * scale, cy + 5.4f * scale, 2.2f * scale, 12)
        shapes.circle(cx + 8.2f * scale, cy + 5.4f * scale, 2.2f * scale, 12)

        // Cup bowl (tapered goblet + rounded base)
        shapes.color = color
        drawQuad(
            shapes,
            cx - 8.4f * scale, cy + 11.2f * scale,
            cx + 8.4f * scale, cy + 11.2f * scale,
            cx + 5.4f * scale, cy - 1.2f * scale,
            cx - 5.4f * scale, cy - 1.2f * scale,
        )
        shapes.circle(cx, cy - 0.6f * scale, 5.4f * scale, 16)
        // Rim highlight bar
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.4f * scale, cy + 9.4f * scale, 18.8f * scale, 2.6f * scale, 1.2f * scale, color)
        // Stem and stepped pedestal
        shapes.rect(cx - 2.0f * scale, cy - 8.4f * scale, 4.0f * scale, 5.8f * scale)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 6.8f * scale, cy - 10.2f * scale, 13.6f * scale, 2.8f * scale, 1.2f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 8.6f * scale, cy - 12.2f * scale, 17.2f * scale, 2.6f * scale, 1.2f * scale, color)
    }

    fun drawHomeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 13.5f * scale, cy + 0.5f * scale,
            cx + 13.5f * scale, cy + 0.5f * scale,
            cx, cy + 12.2f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.6f * scale,
            cy - 11.2f * scale,
            19.2f * scale,
            12.8f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.2f * scale,
            cy - 11.4f * scale,
            6.4f * scale,
            7.8f * scale,
            1.4f * scale,
            bgCutout,
        )
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 7.8f * scale
        val thick = 3.2f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawBackArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.3f * scale
        val leftX = cx - 9.4f * scale
        val rightX = cx + 9.6f * scale
        drawThickLine(shapes, leftX + 2.0f * scale, cy, rightX, cy, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy + 7.8f * scale, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy - 7.8f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy + 7.8f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy - 7.8f * scale, thick * 0.5f, 8)
    }

    fun drawForwardArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.3f * scale
        val leftX = cx - 9.6f * scale
        val rightX = cx + 9.4f * scale
        drawThickLine(shapes, leftX, cy, rightX - 2.0f * scale, cy, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy + 7.8f * scale, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy - 7.8f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy + 7.8f * scale, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy - 7.8f * scale, thick * 0.5f, 8)
    }

    fun drawShieldIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Upper shield body
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.6f * scale,
            cy - 1.2f * scale,
            19.2f * scale,
            12.2f * scale,
            2.4f * scale,
            color,
        )
        // Lower heater point
        shapes.triangle(
            cx - 9.6f * scale, cy + 0.2f * scale,
            cx + 9.6f * scale, cy + 0.2f * scale,
            cx, cy - 12.2f * scale,
        )
        // Inner heraldic recess + vertical ridge for unmistakable shield read
        shapes.color = bgCutout
        shapes.triangle(
            cx - 6.2f * scale, cy + 1.0f * scale,
            cx + 6.2f * scale, cy + 1.0f * scale,
            cx, cy - 8.2f * scale,
        )
        shapes.rect(cx - 6.2f * scale, cy + 0.6f * scale, 12.4f * scale, 7.4f * scale)
        shapes.color = color
        shapes.rect(cx - 1.5f * scale, cy - 7.2f * scale, 3.0f * scale, 15.2f * scale)
        shapes.rect(cx - 5.4f * scale, cy + 2.2f * scale, 10.8f * scale, 2.8f * scale)
    }

    /**
     * Crossed swords icon for MUSTER (recruit troops & fortify).
     */
    fun drawCrossedSwordsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val blade = 2.6f * scale
        // Blade 1 (bottom-left to top-right)
        drawThickLine(shapes, cx - 8.6f * scale, cy - 8.6f * scale, cx + 9.2f * scale, cy + 9.2f * scale, blade)
        shapes.triangle(
            cx + 7.2f * scale, cy + 9.8f * scale,
            cx + 9.8f * scale, cy + 7.2f * scale,
            cx + 11.2f * scale, cy + 11.2f * scale,
        )
        // Crossguard 1
        drawThickLine(shapes, cx - 7.8f * scale, cy - 2.6f * scale, cx - 2.6f * scale, cy - 7.8f * scale, 2.6f * scale)

        // Blade 2 (bottom-right to top-left)
        drawThickLine(shapes, cx + 8.6f * scale, cy - 8.6f * scale, cx - 9.2f * scale, cy + 9.2f * scale, blade)
        shapes.triangle(
            cx - 7.2f * scale, cy + 9.8f * scale,
            cx - 9.8f * scale, cy + 7.2f * scale,
            cx - 11.2f * scale, cy + 11.2f * scale,
        )
        // Crossguard 2
        drawThickLine(shapes, cx + 7.8f * scale, cy - 2.6f * scale, cx + 2.6f * scale, cy - 7.8f * scale, 2.6f * scale)
    }

    /**
     * Tournament jousting lance with pennant for TOURNEY.
     */
    fun drawLanceIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Long tapered shaft from bottom-left to top-right
        drawQuad(
            shapes,
            cx - 10.6f * scale, cy - 7.8f * scale,
            cx - 8.0f * scale, cy - 10.4f * scale,
            cx + 11.2f * scale, cy + 9.8f * scale,
            cx + 9.8f * scale, cy + 11.2f * scale,
        )
        // Vamplate hand-guard cone
        shapes.triangle(
            cx - 8.6f * scale, cy - 2.4f * scale,
            cx - 2.4f * scale, cy - 8.6f * scale,
            cx - 1.2f * scale, cy - 1.2f * scale,
        )
        // Fluttering tournament pennant near tip
        shapes.triangle(
            cx + 2.6f * scale, cy + 4.4f * scale,
            cx + 8.4f * scale, cy + 9.2f * scale,
            cx + 9.6f * scale, cy + 1.2f * scale,
        )
    }

    /**
     * Night-raid dagger/blade icon for RAID.
     */
    fun drawDaggerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Wide diamond-tapered blade pointing top-right
        drawQuad(
            shapes,
            cx - 3.6f * scale, cy - 1.2f * scale,
            cx - 1.2f * scale, cy - 3.6f * scale,
            cx + 10.2f * scale, cy + 10.2f * scale,
            cx + 5.8f * scale, cy + 8.4f * scale,
        )
        shapes.triangle(
            cx - 1.2f * scale, cy - 3.6f * scale,
            cx + 8.4f * scale, cy + 5.8f * scale,
            cx + 10.2f * scale, cy + 10.2f * scale,
        )
        // Curved guard
        drawThickLine(shapes, cx - 6.8f * scale, cy + 1.0f * scale, cx + 1.0f * scale, cy - 6.8f * scale, 2.8f * scale)
        // Grip and pommel
        drawThickLine(shapes, cx - 3.6f * scale, cy - 3.6f * scale, cx - 9.2f * scale, cy - 9.2f * scale, 3.0f * scale)
        shapes.circle(cx - 9.6f * scale, cy - 9.6f * scale, 2.4f * scale, 10)
    }

    /**
     * Sealed diplomatic parchment scroll icon for ENVOY.
     */
    fun drawScrollSealIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, sealColor: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Top and bottom rolled parchment ends
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 10.2f * scale, cy + 6.4f * scale, 20.4f * scale, 4.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 10.2f * scale, cy - 10.8f * scale, 20.4f * scale, 4.4f * scale, 2.0f * scale, color)
        // Main sheet
        shapes.rect(cx - 8.2f * scale, cy - 7.4f * scale, 16.4f * scale, 14.8f * scale)
        // Text ink lines cutout
        shapes.color = bgCutout
        shapes.rect(cx - 5.4f * scale, cy + 2.6f * scale, 10.8f * scale, 1.8f * scale)
        shapes.rect(cx - 5.4f * scale, cy - 0.8f * scale, 7.6f * scale, 1.8f * scale)
        // Wax seal
        shapes.color = sealColor
        shapes.circle(cx + 4.4f * scale, cy - 4.4f * scale, 3.6f * scale, 14)
    }

    /**
     * Hourglass icon for END TURN.
     */
    fun drawHourglassIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Top and bottom caps
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 8.8f * scale, cy + 8.6f * scale, 17.6f * scale, 2.8f * scale, 1.2f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 8.8f * scale, cy - 11.4f * scale, 17.6f * scale, 2.8f * scale, 1.2f * scale, color)
        // Upper sand bulb (pointing down to waist)
        shapes.triangle(
            cx - 7.4f * scale, cy + 8.6f * scale,
            cx + 7.4f * scale, cy + 8.6f * scale,
            cx, cy - 0.4f * scale,
        )
        // Lower sand bulb (pointing up to waist)
        shapes.triangle(
            cx - 7.4f * scale, cy - 8.6f * scale,
            cx + 7.4f * scale, cy - 8.6f * scale,
            cx, cy + 0.4f * scale,
        )
    }

    /**
     * Impact crosshair reticle icon for Joust STRIKE button.
     */
    fun drawReticleIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 9.6f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 6.8f * scale, 20)
        shapes.color = color
        val t = 2.4f * scale
        shapes.rect(cx - 12.2f * scale, cy - t * 0.5f, 7.2f * scale, t)
        shapes.rect(cx + 5.0f * scale, cy - t * 0.5f, 7.2f * scale, t)
        shapes.rect(cx - t * 0.5f, cy + 5.0f * scale, t, 7.2f * scale)
        shapes.rect(cx - t * 0.5f, cy - 12.2f * scale, t, 7.2f * scale)
        shapes.circle(cx, cy, 2.5f * scale, 12)
    }

    /**
     * Compact directional glyphs for Raid Tap-Assist (HIGH / MID / LOW).
     */
    fun drawUpChevronIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        drawThickLine(shapes, cx - 6.8f * scale, cy - 2.6f * scale, cx, cy + 4.4f * scale, thick)
        drawThickLine(shapes, cx + 6.8f * scale, cy - 2.6f * scale, cx, cy + 4.4f * scale, thick)
        shapes.circle(cx, cy + 4.4f * scale, thick * 0.5f, 8)
    }

    fun drawMidDashIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 7.0f * scale, cy - 1.6f * scale, 14.0f * scale, 3.2f * scale, 1.4f * scale, color)
    }

    fun drawDownChevronIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        drawThickLine(shapes, cx - 6.8f * scale, cy + 2.6f * scale, cx, cy - 4.4f * scale, thick)
        drawThickLine(shapes, cx + 6.8f * scale, cy + 2.6f * scale, cx, cy - 4.4f * scale, thick)
        shapes.circle(cx, cy - 4.4f * scale, thick * 0.5f, 8)
    }

    /**
     * Settings row category icons (compact 18-22u glyphs with clear muted/reduced states).
     */
    fun drawSpeakerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            drawThickLine(shapes, cx + 3.6f * scale, cy - 4.0f * scale, cx + 9.6f * scale, cy + 4.0f * scale, 2.2f * scale)
            drawThickLine(shapes, cx + 3.6f * scale, cy + 4.0f * scale, cx + 9.6f * scale, cy - 4.0f * scale, 2.2f * scale)
        }
    }

    fun drawMusicNoteIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.4f * scale)
        }
    }

    fun drawHapticsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 8.8f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawMotionIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, reduced: Boolean, scale: Float = 1f) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    private fun drawThickLine(
        shapes: ShapeRenderer,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        thickness: Float,
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 0.001f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rInner: Float,
        rOuter: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        for (i in 0 until segments) {
            val a1 = (startDeg + i * step) * DEG_TO_RAD
            val a2 = (startDeg + (i + 1) * step) * DEG_TO_RAD
            val c1 = cos(a1)
            val s1 = sin(a1)
            val c2 = cos(a2)
            val s2 = sin(a2)
            drawQuad(
                shapes,
                cx + c1 * rInner, cy + s1 * rInner,
                cx + c1 * rOuter, cy + s1 * rOuter,
                cx + c2 * rOuter, cy + s2 * rOuter,
                cx + c2 * rInner, cy + s2 * rInner,
            )
        }
    }
}
