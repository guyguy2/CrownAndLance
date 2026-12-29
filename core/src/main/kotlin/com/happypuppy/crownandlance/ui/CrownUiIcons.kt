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

    // Precomputed longbow stave arc (-65..+65 deg, zero per-frame trig)
    private const val BOW_SEGMENTS = 8
    private val BOW_COS = FloatArray(BOW_SEGMENTS + 1) { i ->
        cos((-65.0 + i * (130.0 / BOW_SEGMENTS)) * PI / 180.0).toFloat()
    }
    private val BOW_SIN = FloatArray(BOW_SEGMENTS + 1) { i ->
        sin((-65.0 + i * (130.0 / BOW_SEGMENTS)) * PI / 180.0).toFloat()
    }

    // Precomputed right-half semicircle unit vectors (-90..+90 deg, zero per-frame trig)
    private const val HALF_CIRCLE_SEGMENTS = 12
    private val HALF_CIRCLE_COS = FloatArray(HALF_CIRCLE_SEGMENTS + 1) { i ->
        cos((-90.0 + i * (180.0 / HALF_CIRCLE_SEGMENTS)) * PI / 180.0).toFloat()
    }
    private val HALF_CIRCLE_SIN = FloatArray(HALF_CIRCLE_SEGMENTS + 1) { i ->
        sin((-90.0 + i * (180.0 / HALF_CIRCLE_SEGMENTS)) * PI / 180.0).toFloat()
    }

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

    /**
     * Crisp minus stepper icon for Siege angle/power decrease controls.
     */
    fun drawMinusIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.0f * scale,
            cy - 2.1f * scale,
            18.0f * scale,
            4.2f * scale,
            2.0f * scale,
            color,
        )
    }

    /**
     * Crisp plus stepper icon for Siege angle/power increase controls.
     */
    fun drawPlusIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.0f * scale,
            cy - 2.1f * scale,
            18.0f * scale,
            4.2f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 2.1f * scale,
            cy - 9.0f * scale,
            4.2f * scale,
            18.0f * scale,
            2.0f * scale,
            color,
        )
    }

    /**
     * Flaming catapult projectile launch icon for Siege LOOSE! and Realm Inspect SIEGE KEEP.
     */
    fun drawCatapultFireIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Sweeping launch flame trails fanning back-left
        shapes.triangle(
            cx - 11.4f * scale, cy - 8.6f * scale,
            cx + 1.0f * scale, cy + 5.8f * scale,
            cx + 4.8f * scale, cy + 1.0f * scale,
        )
        shapes.triangle(
            cx - 11.6f * scale, cy - 1.4f * scale,
            cx - 0.6f * scale, cy + 7.2f * scale,
            cx + 2.2f * scale, cy + 3.4f * scale,
        )
        shapes.triangle(
            cx - 3.6f * scale, cy - 10.6f * scale,
            cx + 2.6f * scale, cy + 1.8f * scale,
            cx + 6.4f * scale, cy - 1.2f * scale,
        )
        // Main hurled siege boulder
        shapes.circle(cx + 3.8f * scale, cy + 3.4f * scale, 6.2f * scale, 18)
        // Crater highlight cutout for crisp silhouette
        shapes.color = bgCutout
        shapes.circle(cx + 5.4f * scale, cy + 5.0f * scale, 2.0f * scale, 10)
    }

    /**
     * Arched castle exit gate with forward arrow for Raid Vault ESCAPE GATE.
     */
    fun drawEscapeGateIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Left arched stone doorway frame
        shapes.circle(cx - 4.4f * scale, cy + 3.4f * scale, 6.6f * scale, 18)
        shapes.rect(cx - 11.0f * scale, cy - 10.2f * scale, 13.2f * scale, 13.6f * scale)
        // Inner doorway archway cutout
        shapes.color = bgCutout
        shapes.circle(cx - 4.4f * scale, cy + 3.4f * scale, 4.0f * scale, 16)
        shapes.rect(cx - 8.4f * scale, cy - 10.4f * scale, 8.0f * scale, 13.8f * scale)
        // Clear right wall slice for exit arrow
        shapes.rect(cx - 1.6f * scale, cy - 4.6f * scale, 5.0f * scale, 9.2f * scale)
        // Forward escape arrow exiting right
        shapes.color = color
        val thick = 3.0f * scale
        drawThickLine(shapes, cx - 3.8f * scale, cy, cx + 8.6f * scale, cy, thick)
        shapes.triangle(
            cx + 4.8f * scale, cy + 6.0f * scale,
            cx + 4.8f * scale, cy - 6.0f * scale,
            cx + 11.4f * scale, cy,
        )
    }

    /**
     * Medieval swallow-tail war banner on spear pole for Realm MARCH HERE and Border Shire wager.
     */
    fun drawMarchBannerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Upright spear pole + finial point
        shapes.rect(cx - 9.2f * scale, cy - 10.6f * scale, 2.6f * scale, 20.0f * scale)
        shapes.triangle(
            cx - 10.0f * scale, cy + 8.6f * scale,
            cx - 5.8f * scale, cy + 8.6f * scale,
            cx - 7.9f * scale, cy + 12.2f * scale,
        )
        // Swallow-tail fluttering heraldic pennant (two quads meeting at inner notch)
        drawQuad(
            shapes,
            cx - 6.6f * scale, cy + 8.4f * scale,
            cx + 10.6f * scale, cy + 8.4f * scale,
            cx + 5.2f * scale, cy + 3.2f * scale,
            cx - 6.6f * scale, cy + 3.2f * scale,
        )
        drawQuad(
            shapes,
            cx - 6.6f * scale, cy + 3.2f * scale,
            cx + 5.2f * scale, cy + 3.2f * scale,
            cx + 10.6f * scale, cy - 2.0f * scale,
            cx - 6.6f * scale, cy - 2.0f * scale,
        )
    }

    /**
     * Single diagonal footman spear icon for Muster +1 Foot.
     */
    fun drawSpearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        drawThickLine(shapes, cx - 9.4f * scale, cy - 9.4f * scale, cx + 4.4f * scale, cy + 4.4f * scale, 2.5f * scale)
        // Cross-lug below spearhead
        drawThickLine(shapes, cx + 0.2f * scale, cy + 4.2f * scale, cx + 4.2f * scale, cy + 0.2f * scale, 2.4f * scale)
        // Leaf-shaped diamond spearhead
        drawQuad(
            shapes,
            cx + 2.6f * scale, cy + 2.6f * scale,
            cx + 4.6f * scale, cy + 8.2f * scale,
            cx + 11.0f * scale, cy + 11.0f * scale,
            cx + 8.2f * scale, cy + 4.6f * scale,
        )
    }

    /**
     * Triple upright pike formation icon for Muster +5 Foot squad.
     */
    fun drawSquadSpearsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val shaftW = 2.2f * scale
        // Left pike
        shapes.rect(cx - 7.8f * scale - shaftW * 0.5f, cy - 10.2f * scale, shaftW, 14.0f * scale)
        shapes.triangle(
            cx - 10.8f * scale, cy + 3.2f * scale,
            cx - 4.8f * scale, cy + 3.2f * scale,
            cx - 7.8f * scale, cy + 9.4f * scale,
        )
        // Center tall pike
        shapes.rect(cx - shaftW * 0.5f, cy - 10.2f * scale, shaftW, 16.0f * scale)
        shapes.triangle(
            cx - 3.2f * scale, cy + 5.2f * scale,
            cx + 3.2f * scale, cy + 5.2f * scale,
            cx, cy + 11.8f * scale,
        )
        // Right pike
        shapes.rect(cx + 7.8f * scale - shaftW * 0.5f, cy - 10.2f * scale, shaftW, 14.0f * scale)
        shapes.triangle(
            cx + 4.8f * scale, cy + 3.2f * scale,
            cx + 10.8f * scale, cy + 3.2f * scale,
            cx + 7.8f * scale, cy + 9.4f * scale,
        )
    }

    /**
     * Medieval knight great-helm with T-visor for Muster +1 Knight.
     */
    fun drawKnightHelmIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Crest fin
        shapes.triangle(
            cx - 2.6f * scale, cy + 8.2f * scale,
            cx + 2.6f * scale, cy + 8.2f * scale,
            cx, cy + 12.2f * scale,
        )
        // Rounded dome + tapered face guard
        shapes.circle(cx, cy + 2.4f * scale, 8.2f * scale, 20)
        drawQuad(
            shapes,
            cx - 8.2f * scale, cy + 2.2f * scale,
            cx + 8.2f * scale, cy + 2.2f * scale,
            cx + 6.0f * scale, cy - 8.2f * scale,
            cx - 6.0f * scale, cy - 8.2f * scale,
        )
        shapes.triangle(
            cx - 6.0f * scale, cy - 8.0f * scale,
            cx + 6.0f * scale, cy - 8.0f * scale,
            cx, cy - 11.4f * scale,
        )
        // T-visor cutout
        shapes.color = bgCutout
        shapes.rect(cx - 5.8f * scale, cy + 0.6f * scale, 11.6f * scale, 2.6f * scale)
        shapes.rect(cx - 1.4f * scale, cy - 7.8f * scale, 2.8f * scale, 9.2f * scale)
    }

    /**
     * Side-profile siege catapult/onager for Muster +1 Catapult.
     */
    fun drawCatapultIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Heavy timber chassis + upright stanchion
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 10.6f * scale, cy - 7.2f * scale, 21.2f * scale, 3.4f * scale, 1.4f * scale, color)
        shapes.rect(cx + 2.6f * scale, cy - 4.4f * scale, 3.0f * scale, 11.0f * scale)
        // Two timber wheels
        shapes.circle(cx - 6.4f * scale, cy - 8.4f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 6.4f * scale, cy - 8.4f * scale, 3.0f * scale, 12)
        // Cocked throwing arm + boulder in sling cup
        drawThickLine(shapes, cx + 3.4f * scale, cy - 4.4f * scale, cx - 7.4f * scale, cy + 6.8f * scale, 2.8f * scale)
        shapes.circle(cx - 8.2f * scale, cy + 7.8f * scale, 3.2f * scale, 12)
    }

    /**
     * Fortified stone keep battlement tower for Muster BUILD KEEP.
     */
    fun drawCastleKeepIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Main stone keep body
        shapes.rect(cx - 8.8f * scale, cy - 10.4f * scale, 17.6f * scale, 16.0f * scale)
        // 3 crenellations along roof
        shapes.rect(cx - 9.8f * scale, cy + 5.2f * scale, 4.6f * scale, 5.4f * scale)
        shapes.rect(cx - 2.3f * scale, cy + 5.2f * scale, 4.6f * scale, 5.4f * scale)
        shapes.rect(cx + 5.2f * scale, cy + 5.2f * scale, 4.6f * scale, 5.4f * scale)
        // Arched portcullis doorway cutout
        shapes.color = bgCutout
        shapes.rect(cx - 3.2f * scale, cy - 10.6f * scale, 6.4f * scale, 6.6f * scale)
        shapes.circle(cx, cy - 4.0f * scale, 3.2f * scale, 14)
        // Upper arrow slit cutout
        shapes.rect(cx - 1.1f * scale, cy + 0.6f * scale, 2.2f * scale, 3.6f * scale)
    }

    /**
     * Telescoping royal spyglass icon for Muster HIRE SCOUT.
     */
    fun drawSpyglassIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Eyepiece tube (narrow)
        drawThickLine(shapes, cx - 9.8f * scale, cy - 9.8f * scale, cx - 4.2f * scale, cy - 4.2f * scale, 3.2f * scale)
        // Mid telescoping tube
        drawThickLine(shapes, cx - 4.0f * scale, cy - 4.0f * scale, cx + 1.8f * scale, cy + 1.8f * scale, 5.2f * scale)
        // Wide objective barrel
        drawThickLine(shapes, cx + 1.8f * scale, cy + 1.8f * scale, cx + 8.6f * scale, cy + 8.6f * scale, 7.6f * scale)
        // Brass collar separator cutouts
        shapes.color = bgCutout
        drawThickLine(shapes, cx - 5.2f * scale, cy - 2.2f * scale, cx - 2.2f * scale, cy - 5.2f * scale, 1.4f * scale)
        drawThickLine(shapes, cx - 0.6f * scale, cy + 3.6f * scale, cx + 3.6f * scale, cy - 0.6f * scale, 1.5f * scale)
        // Objective lens gleam
        shapes.circle(cx + 7.2f * scale, cy + 7.2f * scale, 1.6f * scale, 10)
    }

    /**
     * Wax-sealed treaty medallion with hanging ribbons for Diplomacy TRUCE.
     */
    fun drawTruceSealIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Left & right hanging treaty ribbons
        drawQuad(
            shapes,
            cx - 5.4f * scale, cy - 2.2f * scale,
            cx - 0.6f * scale, cy - 2.2f * scale,
            cx - 3.0f * scale, cy - 11.2f * scale,
            cx - 7.8f * scale, cy - 10.2f * scale,
        )
        drawQuad(
            shapes,
            cx + 0.6f * scale, cy - 2.2f * scale,
            cx + 5.4f * scale, cy - 2.2f * scale,
            cx + 7.8f * scale, cy - 10.2f * scale,
            cx + 3.0f * scale, cy - 11.2f * scale,
        )
        // Circular wax seal medallion
        shapes.circle(cx, cy + 2.8f * scale, 8.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy + 2.8f * scale, 5.4f * scale, 18)
        shapes.color = color
        shapes.circle(cx, cy + 2.8f * scale, 3.2f * scale, 14)
    }

    /**
     * Upright blade paired with sovereign coin for Diplomacy DEMAND TRIBUTE.
     */
    fun drawTributeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Left upright sword
        val sx = cx - 5.8f * scale
        shapes.rect(sx - 1.5f * scale, cy - 4.0f * scale, 3.0f * scale, 12.2f * scale)
        shapes.triangle(
            sx - 1.8f * scale, cy + 8.0f * scale,
            sx + 1.8f * scale, cy + 8.0f * scale,
            sx, cy + 11.6f * scale,
        )
        shapes.rect(sx - 4.4f * scale, cy - 5.2f * scale, 8.8f * scale, 2.2f * scale)
        shapes.rect(sx - 1.2f * scale, cy - 10.2f * scale, 2.4f * scale, 5.2f * scale)
        // Right embossed tribute coin
        val coinX = cx + 4.8f * scale
        val coinY = cy - 1.0f * scale
        shapes.circle(coinX, coinY, 6.4f * scale, 18)
        shapes.color = bgCutout
        shapes.circle(coinX, coinY, 4.0f * scale, 16)
        shapes.color = color
        shapes.circle(coinX, coinY, 2.0f * scale, 10)
    }

    /**
     * Embossed royal sovereign coin for Diplomacy GIFT and Joust GOLD wager.
     */
    fun drawCoinIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 10.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 7.6f * scale, 20)
        shapes.color = color
        shapes.circle(cx, cy, 6.2f * scale, 18)
        // Center heraldic diamond cutout
        shapes.color = bgCutout
        shapes.triangle(cx, cy + 3.6f * scale, cx + 2.8f * scale, cy, cx - 2.8f * scale, cy)
        shapes.triangle(cx, cy - 3.6f * scale, cx + 2.8f * scale, cy, cx - 2.8f * scale, cy)
    }

    /**
     * Medieval iron vault key for Briarwood VAULT GUIDE favor.
     */
    fun drawKeyIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Circular key bow on left
        shapes.circle(cx - 5.4f * scale, cy, 5.6f * scale, 18)
        shapes.color = bgCutout
        shapes.circle(cx - 5.4f * scale, cy, 2.6f * scale, 12)
        // Horizontal key shaft + bit teeth
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 0.8f * scale, cy - 1.6f * scale, 11.8f * scale, 3.2f * scale, 1.2f * scale, color)
        shapes.rect(cx + 4.4f * scale, cy - 6.0f * scale, 2.4f * scale, 5.2f * scale)
        shapes.rect(cx + 8.2f * scale, cy - 4.8f * scale, 2.4f * scale, 4.0f * scale)
    }

    /**
     * Curved forest longbow with nocked arrow for Briarwood FOREST LEVIES favor (zero-alloc precomputed arc).
     */
    fun drawLongbowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val arcCx = cx - 4.2f * scale
        val rInner = 8.4f * scale
        val rOuter = 11.0f * scale
        for (i in 0 until BOW_SEGMENTS) {
            val c1 = BOW_COS[i]
            val s1 = BOW_SIN[i]
            val c2 = BOW_COS[i + 1]
            val s2 = BOW_SIN[i + 1]
            drawQuad(
                shapes,
                arcCx + c1 * rInner, cy + s1 * rInner,
                arcCx + c1 * rOuter, cy + s1 * rOuter,
                arcCx + c2 * rOuter, cy + s2 * rOuter,
                arcCx + c2 * rInner, cy + s2 * rInner,
            )
        }
        // Bowstring connecting upper and lower limb tips
        val tipX = arcCx + BOW_COS[0] * ((rInner + rOuter) * 0.5f)
        val tipYBottom = cy + BOW_SIN[0] * ((rInner + rOuter) * 0.5f)
        val tipYTop = cy + BOW_SIN[BOW_SEGMENTS] * ((rInner + rOuter) * 0.5f)
        drawThickLine(shapes, tipX, tipYBottom, tipX, tipYTop, 1.5f * scale)
        // Nocked arrow piercing across bow
        drawThickLine(shapes, cx - 9.8f * scale, cy, cx + 8.8f * scale, cy, 2.2f * scale)
        shapes.triangle(
            cx + 6.2f * scale, cy + 3.6f * scale,
            cx + 6.2f * scale, cy - 3.6f * scale,
            cx + 11.4f * scale, cy,
        )
    }

    /**
     * Heater shield with checkmark cutout for Settings Confirm Battles.
     */
    fun drawShieldCheckIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.2f * scale,
            cy - 1.0f * scale,
            18.4f * scale,
            11.4f * scale,
            2.2f * scale,
            color,
        )
        shapes.triangle(
            cx - 9.2f * scale, cy + 0.2f * scale,
            cx + 9.2f * scale, cy + 0.2f * scale,
            cx, cy - 11.6f * scale,
        )
        // Bold checkmark cutout inside shield
        shapes.color = bgCutout
        val thick = 2.6f * scale
        drawThickLine(shapes, cx - 4.8f * scale, cy + 0.4f * scale, cx - 1.2f * scale, cy - 3.6f * scale, thick)
        drawThickLine(shapes, cx - 1.4f * scale, cy - 3.6f * scale, cx + 5.2f * scale, cy + 4.4f * scale, thick)
        shapes.circle(cx - 1.3f * scale, cy - 3.6f * scale, thick * 0.5f, 8)
    }

    /**
     * Double forward chevron triangles for Settings Fast-Forward AI.
     */
    fun drawFastForwardIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 9.8f * scale, cy + 7.6f * scale,
            cx - 9.8f * scale, cy - 7.6f * scale,
            cx + 0.8f * scale, cy,
        )
        shapes.triangle(
            cx - 0.2f * scale, cy + 7.6f * scale,
            cx - 0.2f * scale, cy - 7.6f * scale,
            cx + 10.4f * scale, cy,
        )
    }

    /**
     * Stacked high/mid/low parry glyph for Settings Raid Tap-Assist.
     */
    fun drawTapAssistIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        drawUpChevronIcon(shapes, cx, cy + 6.2f * scale, color, scale = 0.85f * scale)
        drawMidDashIcon(shapes, cx, cy, color, scale = 0.85f * scale)
        drawDownChevronIcon(shapes, cx, cy - 6.2f * scale, color, scale = 0.85f * scale)
    }

    /**
     * Universal half-filled contrast circle for Settings High-Contrast Map (zero-alloc precomputed semicircle).
     */
    fun drawContrastIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 10.4f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 7.8f * scale, 22)
        // Right semicircle filled using precomputed unit vectors
        shapes.color = color
        val r = 8.0f * scale
        for (i in 0 until HALF_CIRCLE_SEGMENTS) {
            shapes.triangle(
                cx, cy,
                cx + HALF_CIRCLE_COS[i] * r, cy + HALF_CIRCLE_SIN[i] * r,
                cx + HALF_CIRCLE_COS[i + 1] * r, cy + HALF_CIRCLE_SIN[i + 1] * r,
            )
        }
    }

    /**
     * Heavy torsion ballista / crossbow war engine facing RIGHT for Ballista Attack.
     */
    fun drawBallistaIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Horizontal tiller/stock + loaded bolt pointing right
        drawThickLine(shapes, cx - 10.2f * scale, cy, cx + 8.6f * scale, cy, 3.0f * scale)
        // Bold bolt head on the right
        shapes.triangle(
            cx + 6.4f * scale, cy + 4.4f * scale,
            cx + 6.4f * scale, cy - 4.4f * scale,
            cx + 12.2f * scale, cy,
        )
        // Front vertical torsion frame / prod curving gently backward from front mount
        drawThickLine(shapes, cx + 3.4f * scale, cy, cx + 0.6f * scale, cy + 9.8f * scale, 2.8f * scale)
        drawThickLine(shapes, cx + 3.4f * scale, cy, cx + 0.6f * scale, cy - 9.8f * scale, 2.8f * scale)
        // Taut bowstring drawn back to winch behind center
        drawThickLine(shapes, cx + 0.6f * scale, cy + 9.8f * scale, cx - 6.6f * scale, cy, 1.5f * scale)
        drawThickLine(shapes, cx + 0.6f * scale, cy - 9.8f * scale, cx - 6.6f * scale, cy, 1.5f * scale)
        // Small carriage wheel at rear
        shapes.circle(cx - 5.0f * scale, cy - 5.2f * scale, 2.4f * scale, 12)
    }

    /**
     * Brass war horn icon for Field Battle Rally Horn surge.
     */
    fun drawRallyHornIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Curved mouthpiece -> flared bell pointing top-right
        drawQuad(
            shapes,
            cx - 10.0f * scale, cy - 4.5f * scale,
            cx - 8.4f * scale, cy - 7.0f * scale,
            cx + 6.5f * scale, cy + 0.8f * scale,
            cx + 4.0f * scale, cy + 5.8f * scale,
        )
        // Flared horn bell
        shapes.triangle(
            cx + 3.0f * scale, cy + 5.2f * scale,
            cx + 7.0f * scale, cy - 1.2f * scale,
            cx + 11.4f * scale, cy + 7.8f * scale,
        )
        shapes.triangle(
            cx + 7.0f * scale, cy - 1.2f * scale,
            cx + 11.4f * scale, cy + 7.8f * scale,
            cx + 11.8f * scale, cy - 2.6f * scale,
        )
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
