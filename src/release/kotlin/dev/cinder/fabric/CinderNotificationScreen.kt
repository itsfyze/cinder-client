package dev.cinder.fabric

import dev.cinder.basefinding.parity.gui.ParityNotificationHud as Settings
import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.ClickableWidget
import net.minecraft.client.gui.widget.SliderWidget
import net.minecraft.text.Text
import kotlin.math.roundToInt

internal class CinderNotificationScreen(private val parent: Screen, private val persist: () -> Unit) :
    Screen(Text.literal("Base Finding Notifications")), dev.cinder.fabric.ui.CinderOverlay {
    private var panelWidth = 0
    private var left = 0
    private var top = 0
    private var panelHeight = 0
    private val rows = mutableListOf<ClickableWidget>()
    private var rowOffset = 0
    private var rowTop = 0
    private var rowGap = 20
    private var visibleRows = 0
    private var footerY = 0

    private fun placeRows() {
        rowOffset = rowOffset.coerceIn(0, maxOf(0, rows.size - visibleRows))
        rows.forEachIndexed { index, widget ->
            widget.visible = index >= rowOffset && index < rowOffset + visibleRows
            widget.setY(rowTop + (index - rowOffset) * rowGap)
            if (!widget.visible) widget.setFocused(false)
        }
    }

    override fun init() {
        rows.clear()
        panelWidth = minOf(310, (width - 12).coerceAtLeast(1))
        panelHeight = minOf(211, (height - 8).coerceAtLeast(1))
        left = (width - panelWidth) / 2
        top = (height - panelHeight) / 2
        val compact = panelHeight < 170
        rowGap = if (compact) 16 else 24
        val h = rowGap - 2
        val w = (panelWidth - 16).coerceAtLeast(1)
        val footerHeight = minOf(h, height.coerceAtLeast(1))
        footerY = (top + panelHeight - footerHeight - 4).coerceIn(0, (height-footerHeight).coerceAtLeast(0))
        rowTop = top + if (compact) 20 else 26
        visibleRows = ((footerY - rowTop - 2) / rowGap).coerceIn(0, 8)
        var row = 0
        fun button(label: () -> String, change: () -> Unit): ButtonWidget {
            val b = cinderButton(textRenderer, Text.literal(label()), left + 8, rowTop + row++ * rowGap, w, h) { b ->
                change()
                b.message = Text.literal(label())
                persist()
            }
            rows.add(b)
            addDrawableChild(b)
            return b
        }
        fun slider(key: String, initial: Int, min: Int, max: Int, format: (Int) -> String): SliderWidget {
            val s = object : SliderWidget(left + 8, rowTop + row++ * rowGap, w, h, Text.empty(), (initial - min).toDouble() / (max - min)) {
                init { updateMessage() }
                private fun number() = (min + value * (max - min)).roundToInt()
                override fun updateMessage() { message = Text.literal(format(number())) }
                override fun renderWidget(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
                    context.settingSlider(textRenderer, Rect(x, y, width, height), message, value, isHovered || isFocused, active)
                }
                override fun applyValue() { Settings.setNumber(key, number()); persist() }
            }
            rows.add(s)
            addDrawableChild(s)
            return s
        }
        slider("displayTime", Settings.displayTime(), 15, 150) { "Display time: %.1f s".format(java.util.Locale.ROOT, it / 10.0) }
        var volume: SliderWidget? = null
        button({ "Sound: " + if (Settings.sound()) "On" else "Off" }) {
            Settings.setFlag("sound", !Settings.sound())
            volume?.active = Settings.sound()
        }
        volume = slider("volume", Settings.volume(), 5, 100) { "Volume: $it%" }
        volume.active = Settings.sound()
        button({ "Position: " + if (Settings.bottomRight()) "Bottom right" else "Top center" }) { Settings.setFlag("bottomRight", !Settings.bottomRight()) }
        slider("panelOpacity", Settings.panelOpacity(), 10, 100) { "Panel opacity: $it%" }
        button({ "Module counters: " + if (Settings.moduleCounters()) "On" else "Off" }) { Settings.setFlag("moduleCounters", !Settings.moduleCounters()) }
        if (w >= 50) {
            val bw = (w - 4) / 2
            addDrawableChild(cinderButton(textRenderer, Text.literal(if (w >= 90) "Reset defaults" else "Reset"), left+8, footerY, bw,footerHeight) {
                Settings.reset(); persist(); clearChildren(); init()
            })
            addDrawableChild(cinderButton(textRenderer, Text.literal("Done"), left+12+bw, footerY,w-bw-4,footerHeight, primary = true) { close() })
        } else {
            addDrawableChild(cinderButton(textRenderer, Text.literal("Done"), 0, footerY,width.coerceAtLeast(1),footerHeight, primary = true) { close() })
        }
        placeRows()
    }
    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0,0,width,height,0xB0101013.toInt())
        val hint = if (visibleRows in 1 until rows.size) " (scroll)" else ""
        context.cinderPanel(textRenderer, Rect(left, top, panelWidth, panelHeight), title.string + hint)
        super.render(context,mouseX,mouseY,delta)
    }
    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (visibleRows in 1 until rows.size && vertical != 0.0) {
            rowOffset += if (vertical < 0) 1 else -1
            placeRows()
            return true
        }
        return super.mouseScrolled(x,y,horizontal,vertical)
    }
    override fun shouldPause() = false
    override fun close() { persist(); client?.setScreen(parent) }
}