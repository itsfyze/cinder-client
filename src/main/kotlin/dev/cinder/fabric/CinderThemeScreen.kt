package dev.cinder.fabric

import dev.cinder.dropdown.client.ColorPalette
import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.gl.RenderPipelines
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.SliderWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.client.texture.NativeImage
import net.minecraft.client.texture.NativeImageBackedTexture
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import java.awt.Color
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal class CinderThemeScreen(
    private val parent: Screen,
    private val apply: (Int) -> Unit
) : Screen(Text.literal("Theme Color")), dev.cinder.fabric.ui.CinderOverlay {
    private var rgb = CinderTheme.rgb()
    private var rgbLabel = format(rgb)
    private var hsv = Color.RGBtoHSB(rgb shr 16 and 255, rgb shr 8 and 255, rgb and 255, null)
    private var wheelRegistered = false
    private var dragging = false
    private var updating = false
    private var validHex = true
    private lateinit var hex: TextFieldWidget
    private lateinit var brightness: Brightness
    private lateinit var applyButton: ButtonWidget

    private val palette get() = ColorPalette.getInstance()
    private val panelWidth get() = minOf(345, width - 12)
    private val panelHeight get() = minOf(207, height - 6)
    private val left get() = (width - panelWidth) / 2
    private val top get() = (height - panelHeight) / 2
    private val radius get() = minOf(48, panelWidth / 5, (panelHeight - 84) / 2).coerceAtLeast(12)
    private val centerX get() = left + radius + 12
    private val centerY get() = top + radius + 30
    private val detailsX get() = left + radius * 2 + 26
    private val detailsW get() = left + panelWidth - 14 - detailsX

    private val tooSmall get() = width < 240 || height < 180

    override fun init() {
        dragging = false
        if (tooSmall) {
            addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), 0, (height - 20).coerceAtLeast(0), width.coerceAtLeast(1), minOf(20, height.coerceAtLeast(1))) { close() })
            return
        }

        if (!wheelRegistered) {
            val image = NativeImage(WHEEL_SIZE, WHEEL_SIZE, true)
            val half = WHEEL_SIZE / 2f
            for (y in 0 until WHEEL_SIZE) for (x in 0 until WHEEL_SIZE) {
                val dx = (x + .5f - half) / half
                val dy = (y + .5f - half) / half
                val saturation = hypot(dx, dy)
                if (saturation <= 1f) image.setColorArgb(x, y, Color.HSBtoRGB(angle(dx, dy), saturation, 1f))
            }
            val texture = NativeImageBackedTexture({ "Cinder hue and saturation" }, image)
            requireNotNull(client).textureManager.registerTexture(WHEEL, texture)
            wheelRegistered = true
        }
        val draft = if (::hex.isInitialized) hex.text else rgbLabel
        hex = TextFieldWidget(textRenderer, detailsX, top + 40, detailsW, 18, Text.literal("HEX color")).apply {
            setMaxLength(7)
            text = draft
            setChangedListener { value ->
                if (!updating) {
                    val digits = value.removePrefix("#")
                    val parsed = digits.takeIf { it.length == 6 }?.toIntOrNull(16)
                    validHex = parsed != null && parsed in 0..0xFFFFFF && digits.all { it in "0123456789abcdefABCDEF" }
                    applyButton.active = validHex
                    if (parsed != null && validHex) select(parsed, updateHex = false)
                }
            }
        }
        addDrawableChild(hex)
        brightness = addDrawableChild(Brightness(detailsX, top + 62, detailsW))
        val swatchWidth = (detailsW - 24) / 4
        for ((index, preset) in PRESETS.withIndex()) {
            val (name, value) = preset
            val x = detailsX + (index % 4) * (swatchWidth + 8)
            val y = top + 103 + (index / 4) * 25
            val swatch = object : ButtonWidget(x, y, swatchWidth, 17, net.minecraft.text.Text.literal(name),
                { select(value) }, { narration -> narration.get() }) {
                override fun drawIcon(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
                    val frame = Rect(x, y, width, height)
                    context.rounded(frame, if (rgb == value || isHovered || isFocused) CinderTheme.readable() else 0xFF575169.toInt(), 8)
                    context.rounded(Rect(x + 1, y + 1, width - 2, height - 2), value or 0xFF000000.toInt(), 8)
                }
            }
            swatch.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("$name · ${format(value)}")))
            addDrawableChild(swatch)
        }

        val footerY = top + panelHeight - 25
        val buttonWidth = (panelWidth - 48) / 3
        styleButton("Reset to Default", left + 14, footerY, buttonWidth) { select(CinderTheme.DEFAULT_RGB) }
        styleButton("Cancel", left + 24 + buttonWidth, footerY, buttonWidth, ::close)
        applyButton = styleButton("Apply", left + 34 + buttonWidth * 2, footerY, buttonWidth) {
            apply(rgb)
            client?.setScreen(parent)
        }
        applyButton.active = validHex
    }

    private fun styleButton(label: String, x: Int, y: Int, width: Int, action: () -> Unit): ButtonWidget =
        addDrawableChild(configAction(textRenderer, label, x, y, width, 18, label == "Apply", action))

    private inner class Brightness(x: Int, y: Int, width: Int) :
        SliderWidget(x, y, width, 18, Text.empty(), hsv[2].toDouble()) {
        init { updateMessage() }
        fun sync() {
            value = hsv[2].toDouble()
            updateMessage()
        }
        override fun updateMessage() { message = Text.literal("Brightness ${(value * 100).roundToInt()}%") }
        override fun renderWidget(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
            context.settingSlider(textRenderer, Rect(x, y, width, height), message, value, isFocused || isHovered, active)
        }

        override fun applyValue() {
            hsv[2] = value.toFloat()
            showPreview(updateHex = true)
        }
    }

    private fun select(value: Int, updateHex: Boolean = true) {
        hsv = Color.RGBtoHSB(value shr 16 and 255, value shr 8 and 255, value and 255, hsv)
        showPreview(updateHex)
        brightness.sync()
    }

    private fun showPreview(updateHex: Boolean) {
        rgb = Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) and 0xFFFFFF
        CinderTheme.preview(rgb)
        rgbLabel = format(rgb)
        if (updateHex) {
            updating = true
            hex.text = rgbLabel
            updating = false
            validHex = true
            applyButton.active = true
        }
    }

    private fun choose(click: Click) {
        val x = ((click.x() - centerX) / radius).toFloat()
        val y = ((click.y() - centerY) / radius).toFloat()
        hsv[0] = angle(x, y)
        hsv[1] = hypot(x, y).coerceIn(0f, 1f)
        showPreview(updateHex = true)
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        if (tooSmall) return super.mouseClicked(click, doubled)

        if (click.button() == 0 && hypot(click.x() - centerX, click.y() - centerY) <= radius) {
            dragging = true
            choose(click)
            return true
        }
        return super.mouseClicked(click, doubled)
    }

    override fun mouseDragged(click: Click, offsetX: Double, offsetY: Double): Boolean {
        if (!dragging) return super.mouseDragged(click, offsetX, offsetY)
        choose(click)
        return true
    }

    override fun mouseReleased(click: Click): Boolean {
        if (!dragging) return super.mouseReleased(click)
        dragging = false
        return true
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        if (tooSmall) {
            context.fill(0, 0, width, height, -1526266614)
            val hint = textRenderer.trimToWidth("Enlarge window or reduce GUI scale", (width - 8).coerceAtLeast(1))
            if (height >= 40) context.drawText(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, palette.computeInt16(), false)
            super.render(context, mouseX, mouseY, delta)
            return
        }

        parent.render(context, -100, -100, delta)
        context.fill(0, 0, width, height, -1526266614)
        context.cinderPanel(textRenderer, Rect(left, top, panelWidth, panelHeight), title.string)
        context.drawTexture(RenderPipelines.GUI_TEXTURED, WHEEL, centerX - radius, centerY - radius,
            0f, 0f, radius * 2, radius * 2, WHEEL_SIZE, WHEEL_SIZE, WHEEL_SIZE, WHEEL_SIZE)
        val angle = hsv[0] * 2 * PI
        val pointerX = centerX + (cos(angle) * hsv[1] * (radius - 3)).roundToInt()
        val pointerY = centerY + (sin(angle) * hsv[1] * (radius - 3)).roundToInt()
        context.fill(pointerX - 3, pointerY - 3, pointerX + 4, pointerY + 4, CinderTheme.PANEL)
        context.fill(pointerX - 2, pointerY - 2, pointerX + 3, pointerY + 3, CinderTheme.TEXT)
        context.fill(pointerX - 1, pointerY - 1, pointerX + 2, pointerY + 2, CinderTheme.accent())
        context.drawText(textRenderer, if (validHex) "HEX color" else "Use six hex digits", detailsX, top + 28,
            if (validHex) palette.computeInt17() else 0xFFFFA8A8.toInt(), false)
        context.drawText(textRenderer, "Presets", detailsX, top + 90, palette.computeInt17(), false)
        context.rounded(Rect(centerX - radius, centerY + radius + 7, radius * 2, 16), CinderTheme.accent(), 8)
        context.drawText(textRenderer, rgbLabel, centerX - textRenderer.getWidth(rgbLabel) / 2,
            centerY + radius + 11, CinderTheme.accentText(), false)
        super.render(context, mouseX, mouseY, delta)
    }

    override fun removed() {
        CinderTheme.cancelPreview()
        if (wheelRegistered) client?.textureManager?.destroyTexture(WHEEL)
        wheelRegistered = false
    }

    override fun close() { client?.setScreen(parent) }
    override fun shouldPause() = false

    companion object {
        private const val WHEEL_SIZE = 128
        private val WHEEL = Identifier.of("cinder", "theme/hsv")
        private val PRESETS = listOf(
            "Cinder Orange" to 0xFF7A18, "Crimson" to 0xEF4444, "Ocean Blue" to 0x3B82F6, "Neon Cyan" to 0x22D3EE,
            "Royal Purple" to 0xA855F7, "Pink" to 0xEC4899, "Lime" to 0x84CC16, "Pure White" to 0xFFFFFF
        )
        private fun angle(x: Float, y: Float): Float = ((atan2(y.toDouble(), x.toDouble()) / (PI * 2) + 1) % 1).toFloat()
        private fun format(rgb: Int) = String.format(Locale.ROOT, "#%06X", rgb)
    }
}
