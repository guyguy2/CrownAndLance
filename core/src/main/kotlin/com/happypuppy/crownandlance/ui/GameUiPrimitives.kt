package com.happypuppy.crownandlance.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align

object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 1.0f)
    val SURFACE_CARD: Color = Color(0.067f, 0.094f, 0.173f, 1.0f)
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.78f)
    val SCRIM_PRIVACY: Color = Color(0.027f, 0.043f, 0.086f, 0.96f)
    val MAP_PILL_BG: Color = Color(0.027f, 0.043f, 0.086f, 0.84f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("CBD5E1")

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")
    val ROYAL_GOLD: Color = Color.valueOf("F59E0B")
}

data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    fun set(x: Float, y: Float, w: Float, h: Float): HitRect {
        this.x = x
        this.y = y
        this.w = w
        this.h = h
        return this
    }

    fun set(bounds: ControlBounds): HitRect = set(bounds.x, bounds.y, bounds.w, bounds.h)

    fun contains(px: Float, py: Float): Boolean =
        w > 0f && h > 0f && px >= x && px <= x + w && py >= y && py <= y + h
}

object GameUiPrimitives {
    private val shadowColor = Color(0.02f, 0.03f, 0.07f, 0.90f)
    private const val SHADOW_OFFSET_X = 1.6f
    private const val SHADOW_OFFSET_Y = -1.6f

    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f).coerceAtLeast(0f)
        shapes.color = color
        if (r <= 0.5f) {
            shapes.rect(x, y, w, h)
            return
        }
        shapes.rect(x + r, y, w - 2f * r, h)
        shapes.rect(x, y + r, r, h - 2f * r)
        shapes.rect(x + w - r, y + r, r, h - 2f * r)
        shapes.circle(x + r, y + r, r, 14)
        shapes.circle(x + w - r, y + r, r, 14)
        shapes.circle(x + r, y + h - r, r, 14)
        shapes.circle(x + w - r, y + h - r, r, 14)
    }

    fun drawCard(
        shapes: ShapeRenderer,
        rect: HitRect,
        fill: Color = GameUiPalette.SURFACE_CARD,
        border: Color = GameUiPalette.BORDER_SUBTLE,
        radius: Float = 16f,
        borderWidth: Float = 2f,
    ) {
        drawRoundedRectFilled(
            shapes,
            rect.x - borderWidth,
            rect.y - borderWidth,
            rect.w + borderWidth * 2f,
            rect.h + borderWidth * 2f,
            radius + borderWidth,
            border,
        )
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, fill)
    }

    fun drawButton(
        shapes: ShapeRenderer,
        rect: HitRect,
        fill: Color,
        border: Color = GameUiPalette.BORDER_SUBTLE,
        radius: Float = 12f,
    ) {
        drawRoundedRectFilled(shapes, rect.x - 1.5f, rect.y - 1.5f, rect.w + 3f, rect.h + 3f, radius + 1.5f, border)
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, fill)
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 0.42f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        maxWidth: Float = 0f,
        shadow: Boolean = false,
    ) {
        val multiLine = text.indexOf('\n') >= 0
        font.data.setScale(scale)
        layout.setText(font, text)
        val fittedScale = UiTypography.fitScale(scale, layout.width, maxWidth)
        if (fittedScale != scale) {
            font.data.setScale(fittedScale)
            layout.setText(font, text)
        }
        val boxW = if (multiLine) layout.width else 0f
        val drawX = centerX - layout.width * 0.5f
        val drawY = centerY + layout.height * 0.5f

        if (shadow) {
            shadowColor.set(0.02f, 0.03f, 0.07f, 0.90f * color.a)
            if (multiLine) {
                layout.setText(font, text, shadowColor, boxW, Align.center, false)
            } else {
                layout.setText(font, text, shadowColor, 0f, Align.left, false)
            }
            font.draw(batch, layout, drawX + SHADOW_OFFSET_X, drawY + SHADOW_OFFSET_Y)
        }

        if (multiLine) {
            layout.setText(font, text, color, boxW, Align.center, false)
        } else {
            layout.setText(font, text, color, 0f, Align.left, false)
        }
        font.draw(batch, layout, drawX, drawY)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        x: Float,
        centerY: Float,
        scale: Float = 0.40f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        maxWidth: Float = 0f,
        shadow: Boolean = false,
    ) {
        font.data.setScale(scale)
        layout.setText(font, text)
        val fittedScale = UiTypography.fitScale(scale, layout.width, maxWidth)
        if (fittedScale != scale) {
            font.data.setScale(fittedScale)
            layout.setText(font, text)
        }
        val drawY = centerY + layout.height * 0.5f

        if (shadow) {
            shadowColor.set(0.02f, 0.03f, 0.07f, 0.90f * color.a)
            layout.setText(font, text, shadowColor, 0f, Align.left, false)
            font.draw(batch, layout, x + SHADOW_OFFSET_X, drawY + SHADOW_OFFSET_Y)
        }

        layout.setText(font, text, color, 0f, Align.left, false)
        font.draw(batch, layout, x, drawY)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 0.40f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        maxWidth: Float = 0f,
        shadow: Boolean = false,
    ) {
        font.data.setScale(scale)
        layout.setText(font, text)
        val fittedScale = UiTypography.fitScale(scale, layout.width, maxWidth)
        if (fittedScale != scale) {
            font.data.setScale(fittedScale)
            layout.setText(font, text)
        }
        val drawX = rightX - layout.width
        val drawY = centerY + layout.height * 0.5f

        if (shadow) {
            shadowColor.set(0.02f, 0.03f, 0.07f, 0.90f * color.a)
            layout.setText(font, text, shadowColor, 0f, Align.left, false)
            font.draw(batch, layout, drawX + SHADOW_OFFSET_X, drawY + SHADOW_OFFSET_Y)
        }

        layout.setText(font, text, color, 0f, Align.left, false)
        font.draw(batch, layout, drawX, drawY)
    }

    /**
     * Renders word-wrapped centered text starting from [topY] downward within [targetWidth].
     * Returns the rendered block height so callers can stack wrapped items without overlap.
     */
    fun drawWrappedCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        topY: Float,
        targetWidth: Float,
        scale: Float,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        shadow: Boolean = false,
    ): Float {
        font.data.setScale(scale)
        val leftX = centerX - targetWidth * 0.5f
        if (shadow) {
            shadowColor.set(0.02f, 0.03f, 0.07f, 0.90f * color.a)
            layout.setText(font, text, shadowColor, targetWidth, Align.center, true)
            font.draw(batch, layout, leftX + SHADOW_OFFSET_X, topY + SHADOW_OFFSET_Y)
        }
        layout.setText(font, text, color, targetWidth, Align.center, true)
        font.draw(batch, layout, leftX, topY)
        return layout.height
    }

    /**
     * Renders word-wrapped left-aligned text starting from [topY] downward within [targetWidth].
     * Returns the rendered block height.
     */
    fun drawWrappedLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        leftX: Float,
        topY: Float,
        targetWidth: Float,
        scale: Float,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        shadow: Boolean = false,
    ): Float {
        font.data.setScale(scale)
        if (shadow) {
            shadowColor.set(0.02f, 0.03f, 0.07f, 0.90f * color.a)
            layout.setText(font, text, shadowColor, targetWidth, Align.left, true)
            font.draw(batch, layout, leftX + SHADOW_OFFSET_X, topY + SHADOW_OFFSET_Y)
        }
        layout.setText(font, text, color, targetWidth, Align.left, true)
        font.draw(batch, layout, leftX, topY)
        return layout.height
    }
}
