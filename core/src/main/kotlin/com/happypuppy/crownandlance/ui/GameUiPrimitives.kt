package com.happypuppy.crownandlance.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 1.0f)
    val SURFACE_CARD: Color = Color(0.067f, 0.094f, 0.173f, 1.0f)
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.78f)
    val SCRIM_PRIVACY: Color = Color(0.027f, 0.043f, 0.086f, 0.96f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("94A3B8")

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")
    val ROYAL_GOLD: Color = Color.valueOf("F59E0B")
}

data class HitRect(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
) {
    fun contains(px: Float, py: Float): Boolean =
        w > 0f && h > 0f && px >= x && px <= x + w && py >= y && py <= y + h
}

object GameUiPrimitives {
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
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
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
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, x, centerY + layout.height * 0.5f)
    }
}
