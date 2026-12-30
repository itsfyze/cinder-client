package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import dev.cinder.fabric.ui.CinderUiTokens
import net.minecraft.client.font.TextRenderer
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.text.Text

internal fun configField(font: TextRenderer, x: Int, y: Int, w: Int, label: String): TextFieldWidget =
    TextFieldWidget(font, x, y, w, 20, Text.literal(label)).apply {
        setTextShadow(false)
        setEditableColor(CinderTheme.TEXT)
        val hint = if (label == "Search configurations" && font.getWidth(label) > w - 10) "Search" else label
        setPlaceholder(Text.literal(font.trimToWidth(hint, (w - 10).coerceAtLeast(1))).styled { it.withColor(CinderTheme.MUTED and 0xFFFFFF) })
    }

internal fun configAction(font: TextRenderer, label: String, x: Int, y: Int, w: Int, h: Int = 18,
                          primary: Boolean = false, action: () -> Unit): ButtonWidget =
    cinderButton(font, Text.literal(label), x, y, w, h, primary) { action() }

internal fun cinderButton(font: TextRenderer, label: Text, left: Int, top: Int, w: Int, h: Int,
                          primary: Boolean = false, action: (ButtonWidget) -> Unit): ButtonWidget =
    object : ButtonWidget(left, top, w, h, label, { button -> action(button) }, { narration -> narration.get() }) {
        private var hover = 0f
        private var last = System.nanoTime()
        private var pressedUntil = 0L

        override fun onClick(click: Click, doubled: Boolean) {
            pressedUntil = System.nanoTime() + CinderUiTokens.ANIM_HOVER * 1_000_000L
            super.onClick(click, doubled)
        }

        override fun drawIcon(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
            val now = System.nanoTime()
            val down = active && now < pressedUntil
            hover = CinderUiTokens.approach(hover, active && (isHovered || isFocused), (now - last) * 1e-9f)
            last = now
            val emphasized = primary && active
            val edge = when {
                isFocused && active -> CinderTheme.readable()
                emphasized -> CinderTheme.accent()
                else -> CinderUiTokens.lerpColor(0xFF3C3846.toInt(), CinderTheme.readable(), hover)
            }
            val face = when {
                down -> CinderTheme.selection()
                emphasized -> CinderUiTokens.lerpColor(CinderTheme.accent(), CinderTheme.accentText(), hover * .12f)
                !active -> CinderTheme.PANEL
                else -> CinderUiTokens.lerpColor(0xFF24232C.toInt(), CinderTheme.selection(), hover)
            }
            CinderUiTokens.cut(context, x, y, width, height, edge)
            CinderUiTokens.cut(context, x + 1, y + 1, width - 2, height - 2, face)
            val ink = when {
                !active -> 0xFF93919F.toInt()
                emphasized && !down -> CinderTheme.accentText()
                else -> CinderTheme.TEXT
            }
            val available = (width - 8).coerceAtLeast(1)
            val text = message.string
            val measured = font.getWidth(text)
            val scale = minOf(1f, available.toFloat() / measured.coerceAtLeast(1))
            val caption = if (scale < .82f) font.trimToWidth(text, (available - font.getWidth("…")).coerceAtLeast(1)) + "…" else text
            val zoom = if (scale < .82f) 1f else scale
            val matrices = context.matrices
            matrices.pushMatrix()
            matrices.translate(x + (width - font.getWidth(caption) * zoom) / 2, y + (height - font.fontHeight * zoom) / 2 + if (down) 1 else 0)
            matrices.scale(zoom, zoom)
            context.drawText(font, caption, 0, 0, ink, false)
            matrices.popMatrix()
        }
    }

internal fun DrawContext.cinderPanel(font: TextRenderer, r: Rect, heading: String, reserved: Int = 0) {
    CinderUiTokens.cut(this, r.x, r.y + 2, r.w, r.h, 0x55000000)
    CinderUiTokens.cut(this, r.x, r.y, r.w, r.h, 0xFF403B4A.toInt())
    CinderUiTokens.cut(this, r.x + 1, r.y + 1, r.w - 2, r.h - 2, CinderTheme.PANEL)
    if (r.w < 42 || r.h < 20) return
    flame(r.x + 8, r.y + 5, 12)
    val available = (r.w - 34 - reserved).coerceAtLeast(1)
    drawText(font, font.trimToWidth(heading, available), r.x + 25, r.y + 7, CinderTheme.TEXT, false)
    val rule = r.x + 31 + font.getWidth(heading)
    if (rule + 14 < r.right - 10 - reserved) fill(rule, r.y + 11, r.right - 10 - reserved, r.y + 12, 0xFF34313C.toInt())
}

internal fun DrawContext.settingSlider(font: TextRenderer, r: Rect, label: Text, value: Double, hot: Boolean, active: Boolean) {
    val ink = if (active) CinderTheme.TEXT else CinderTheme.MUTED
    val color = if (active) CinderTheme.readable() else CinderTheme.SUBTLE
    CinderUiTokens.cut(this, r.x, r.y, r.w, r.h, if (hot && active) CinderTheme.selection() else CinderTheme.INSET)
    drawText(font, font.trimToWidth(label.string, (r.w - 12).coerceAtLeast(1)), r.x + 6, r.y + (r.h - 13).coerceAtLeast(0) / 2, ink, false)
    val line = r.bottom - 4
    val end = r.x + 4 + ((r.w - 8) * value.coerceIn(0.0, 1.0)).toInt()
    fill(r.x + 4, line, r.right - 4, line + 2, 0xFF45434F.toInt())
    fill(r.x + 4, line, end, line + 2, color)
    fill(end - 1, line - 1, end + 2, line + 3, ink)
}
