package dev.cinder.fabric

import com.google.gson.JsonObject
import dev.cinder.dropdown.client.ColorPalette
import dev.cinder.fabric.ui.CinderGlass
import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text
import kotlin.math.roundToInt
import kotlin.math.abs
import org.lwjgl.glfw.GLFW
import dev.cinder.visuals.MaceHudModule

internal class WatermarkLayout @JvmOverloads constructor(private val root: JsonObject, private val key: String = "watermark") {
    private val hud get() = root.section("hud")
    private val record get() = hud.section(key)
    private val saved get() = root.get("hud")?.takeIf { it.isJsonObject }?.asJsonObject
        ?.get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    var scale: Double
        get() = (saved?.number("scale", 1.0) ?: 1.0).coerceIn(0.6, 2.0)
        set(value) { record.addProperty("scale", value.coerceIn(0.6, 2.0)) }
    var visible: Boolean
        get() = saved?.flag("visible", true) ?: true
        set(value) { record.addProperty("visible", value) }

    fun place(width: Int, height: Int, baseWidth: Int, baseHeight: Int): Rect {
        val actualScale = minOf(scale, width.toDouble() / baseWidth, height.toDouble() / baseHeight)
        val w = (baseWidth * actualScale).roundToInt()
        val h = (baseHeight * actualScale).roundToInt()
        val defaultX=if(key=="baseFindingCounters") (1.0-6.0/maxOf(1,width-w)).coerceIn(0.0,1.0) else 0.01
        val defaultY=when(key) {
            "watermark" -> 0.02
            "baseFindingCounters" -> (6.0/maxOf(1,height-h)).coerceIn(0.0,1.0)
            else -> 0.22
        }
        return Rect(
            ((saved?.number("x", defaultX) ?: defaultX).coerceIn(0.0, 1.0) * (width - w)).roundToInt(),
            ((saved?.number("y", defaultY) ?: defaultY).coerceIn(0.0, 1.0) * (height - h)).roundToInt(), w, h)
    }

    fun move(x: Double, y: Double, width: Int, height: Int, box: Rect) {
        if (width > box.w) record.addProperty("x", (x / (width - box.w)).coerceIn(0.0, 1.0))
        if (height > box.h) record.addProperty("y", (y / (height - box.h)).coerceIn(0.0, 1.0))
    }

    fun reset() { hud.remove(key) }
    fun resetAll() { hud.keySet().clear() }
}

internal object CinderWatermark {
    private val releaseName = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("cinder")
        .map { it.metadata.name }.orElse("Cinder 1.5.2")
    private var lastFps = -1
    private var lastName = ""
    private var cached = releaseName
    fun label(client: MinecraftClient): String {
        val fps = client.currentFps
        val name = client.player?.let(dev.cinder.fabric.effects.IdentityCosmeticRuntime::hudName)
            ?: client.session.username
        if (lastFps != fps || lastName != name) {
            lastFps = fps
            lastName = name
            cached = "$releaseName | $name | $fps FPS"
        }
        return cached
    }

    private fun boxWidth(font: net.minecraft.client.font.TextRenderer, text: String) =
        font.getWidth(text) + if (CinderGlass.LINEAR) 22 else 17

    private fun boxHeight(font: net.minecraft.client.font.TextRenderer) =
        font.fontHeight + if (CinderGlass.LINEAR) 8 else 10

    fun bounds(client: MinecraftClient, layout: WatermarkLayout, width: Int, height: Int, text: String): Rect =
        layout.place(width, height, boxWidth(client.textRenderer, text), boxHeight(client.textRenderer))

    fun draw(context: DrawContext, client: MinecraftClient, text: String, rect: Rect) {
        val font = client.textRenderer
        val w = boxWidth(font, text)
        val h = boxHeight(font)
        val scale = minOf(rect.w.toFloat() / w, rect.h.toFloat() / h)
        if (scale <= 0f) return
        val matrices = context.matrices
        matrices.pushMatrix()
        try {
            matrices.translate(rect.x.toFloat(), rect.y.toFloat())
            matrices.scale(scale)
            CinderGlass.card(context, 0, 0, w, h, h / 2, 0x50000000, CinderTheme.BORDER, CinderTheme.PANEL)
            CinderGlass.pill(context, 2, 4, 3, h - 8, CinderTheme.readable())
            val textX = 10
            val textY = (h - font.fontHeight) / 2
            val title = if (text.startsWith(releaseName)) releaseName else "Cinder"
            context.drawText(font, title, textX, textY, CinderTheme.TEXT, false)
            val metrics = if (text.startsWith(title)) text.substring(title.length) else text
            context.drawText(font, metrics, textX + font.getWidth(title), textY, CinderTheme.MUTED, false)
        } finally {
            matrices.popMatrix()
        }
    }
}

internal class CinderHudEditor(
    private val parent: Screen,
    private val root: JsonObject,
    private val mace: MaceHudModule,
    private val save: () -> Unit
) : Screen(Text.literal("Cinder HUD editor")), dev.cinder.fabric.ui.CinderOverlay {
    private val watermarkLayout = WatermarkLayout(root)
    private val maceLayout = WatermarkLayout(root, "mace")
    private val counterLayout = WatermarkLayout(root, "baseFindingCounters")
    private var selected = 0
    private val layout get() = when(selected){0->watermarkLayout;1->maceLayout;else->counterLayout}
    private val settings get() = root.section("hudSnapping")
    private var snapX: Int? = null
    private var snapY: Int? = null
    private var drag: Rect? = null
    private var resize = false
    private var startX = 0.0
    private var startY = 0.0
    private var startScale = 1.0
    private val sample = "Cinder | Preview | 144 FPS"

    private var toolbarY = 0
    override fun init() {
        drag = null
        snapX = null
        snapY = null
        dockToolbar()
    }

    private val columns get() = if (width >= 460) 6 else 3
    private val toolbarHeight get() = 25 + (12 / columns) * 19

    private fun dockToolbar() {
        val h = toolbarHeight
        val previews = (0..2).map { rect(it) }
        val slots = listOf(height - 5 - h, 5, (height - h) / 2, (height - h) / 4, (height - h) * 3 / 4)
        toolbarY = slots.minBy { y ->
            previews.sumOf { b -> (minOf(y + h, b.bottom) - maxOf(y, b.y)).coerceAtLeast(0) }
        }
    }

    private fun rect(index: Int = selected) = when(index) {
        0 -> CinderWatermark.bounds(requireNotNull(client),watermarkLayout,width,height,sample)
        1 -> CinderMaceHud.bounds(requireNotNull(client),maceLayout,mace)
        else -> CinderCounterHud.bounds(requireNotNull(client),counterLayout,width,height,CinderCounterHud.preview)
    }

    private fun snapped(position: Double, size: Int, limit: Int, other: Int, otherSize: Int): Pair<Double, Int?> {
        val candidates = mutableListOf(
            0.0 to 0, (limit - size) / 2.0 to limit / 2, (limit - size).toDouble() to limit,
            other.toDouble() to other, (other - size).toDouble() to other,
            (other + otherSize).toDouble() to other + otherSize,
            (other + otherSize - size).toDouble() to other + otherSize,
            other + (otherSize - size) / 2.0 to other + otherSize / 2,
            (other - size - 8).toDouble() to other, (other + otherSize + 8).toDouble() to other + otherSize
        )
        if (settings.flag("grid", false)) {
            val grid = settings.number("gridSize", 8.0).coerceIn(2.0, 32.0)
            val point = (position / grid).roundToInt() * grid
            candidates.add(point to point.roundToInt())
        }
        val nearest = candidates.filter { it.first in 0.0..maxOf(0, limit - size).toDouble() }
            .minByOrNull { abs(it.first - position) }
        return nearest?.takeIf { abs(it.first - position) <= settings.number("distance", 6.0) }
            ?: (position to null)
    }

    private fun indicator(value: Boolean) = if (value) "On" else "Off"

    private fun step(key: String, default: Int, delta: Int, limits: IntRange) {
        val value = (settings.number(key, default.toDouble()).toInt() + delta).coerceIn(limits)
        settings.addProperty(key, value)
    }

    private fun actions() = listOf("Reset widget", "Reset all", "Scale -", "Scale +",
        if (layout.visible) "Visible" else "Hidden", "Save & exit",
        "Snap ${indicator(settings.flag("enabled", true))}", "Distance ${settings.number("distance", 6.0).toInt()} px",
        "Grid ${indicator(settings.flag("grid", false))}", "Grid ${settings.number("gridSize", 8.0).toInt()} px",
        "Guides ${indicator(settings.flag("guides", true))}", "Center ${indicator(settings.flag("centerGuides", true))}",
        "Alt to bypass")

    private fun control(i: Int): Rect {
        val w = minOf(81, (width - 16) / columns - 4)
        val row = i / columns
        val x = (width - columns * (w + 4)) / 2 + i % columns * (w + 4)
        return Rect(x + 2, toolbarY + 22 + row * 19, w, 16)
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val mc = client ?: return
        val palette = ColorPalette.getInstance()
        context.fill(0, 0, width, height, -1526266614)
        if (settings.flag("grid", false)) {
            val step = settings.number("gridSize", 8.0).toInt().coerceIn(2, 32)
            for (x in 0 until width step step) context.fill(x, 0, x + 1, height, palette.computeInt14())
            for (y in 0 until height step step) context.fill(0, y, width, y + 1, palette.computeInt14())
        }
        if (settings.flag("centerGuides", true)) {
            val cx = width / 2
            val cy = height / 2
            context.fill(cx, 0, cx + 1, height, palette.computeInt14())
            context.fill(0, cy, width, cy + 1, palette.computeInt14())
        }
        CinderWatermark.draw(context, mc, sample, rect(0))
        CinderMaceHud.draw(context, mc, mace, rect(1), preview = true)
        CinderCounterHud.draw(context,mc,CinderCounterHud.preview,rect(2))
        if (settings.flag("guides", true)) {
            snapX?.let { context.fill(it, 0, it + 1, height, CinderTheme.translucent(180)) }
            snapY?.let { context.fill(0, it, width, it + 1, CinderTheme.translucent(180)) }
        }
        val box = rect()
        val accent = CinderTheme.readable()
        context.fill(box.x, box.y, box.x + 7, box.y + 1, accent)
        context.fill(box.x, box.y, box.x + 1, box.y + 6, accent)
        context.fill(box.right - 6, box.bottom - 6, box.right, box.bottom, accent)
        if (drag != null) return
        val widgetName = when (selected) { 0 -> "Watermark"; 1 -> "Mace HUD"; else -> "Module counters" }
        val first = control(0)
        val tool = Rect(first.x - 6, toolbarY, control(12).right - first.x + 12, toolbarHeight)
        context.cinderPanel(textRenderer, tool, "HUD editor   /   $widgetName · ${(layout.scale * 100).roundToInt()}%")
        for ((i, title) in actions().withIndex()) {
            val r = control(i)
            val hot = r.contains(mouseX.toDouble(), mouseY.toDouble())
            val face = when {
                hot -> CinderTheme.selection()
                i == 5 -> CinderTheme.accent()
                else -> palette.computeInt5()
            }
            if (i != 12) {
                dev.cinder.fabric.ui.CinderUiTokens.cut(context, r.x, r.y, r.w, r.h, if (hot) CinderTheme.readable() else 0xFF575169.toInt())
                dev.cinder.fabric.ui.CinderUiTokens.cut(context, r.x + 1, r.y + 1, r.w - 2, r.h - 2, face)
            }
            val ink = when {
                i == 12 -> CinderTheme.MUTED
                i == 5 && !hot -> CinderTheme.accentText()
                else -> CinderTheme.TEXT
            }
            val caption = textRenderer.trimToWidth(title, r.w - 4)
            context.drawText(textRenderer, caption, r.x + (r.w - textRenderer.getWidth(caption)) / 2, r.y + 4, ink, false)
        }
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        if (click.button() !in 0..1) return super.mouseClicked(click, doubled)
        for (i in 0..11) {
            if (!control(i).contains(click.x(), click.y())) continue
            if (click.button() == 1 && i !in listOf(7, 9)) return false
            drag = null
            when (i) {
                0 -> layout.reset()
                1 -> layout.resetAll()
                2 -> layout.scale -= 0.1
                3 -> layout.scale += 0.1
                4 -> layout.visible = !layout.visible
                5 -> { close(); return true }
                6 -> settings.addProperty("enabled", !settings.flag("enabled", true))
                7 -> step("distance", 6, if (click.button() == 0) 1 else -1, 1..16)
                8 -> settings.addProperty("grid", !settings.flag("grid", false))
                9 -> step("gridSize", 8, if (click.button() == 0) 1 else -1, 2..32)
                10 -> settings.addProperty("guides", !settings.flag("guides", true))
                11 -> settings.addProperty("centerGuides", !settings.flag("centerGuides", true))
            }
            dockToolbar()
            save()
            return true
        }
        if (click.button() != 0) return false
        selected = (listOf(selected)+(0..2).filter { it!=selected }).firstOrNull { rect(it).contains(click.x(), click.y()) } ?: return false
        val box = rect()
        drag = box
        resize = click.x() >= box.right - 6 && click.y() >= box.bottom - 6
        startX = click.x()
        startY = click.y()
        startScale = layout.scale
        return true
    }

    override fun mouseDragged(click: Click, offsetX: Double, offsetY: Double): Boolean {
        val start = drag ?: return false
        if (resize) {
            layout.scale = startScale * (1 + (click.x() - startX) / maxOf(1, start.w))
            layout.move(start.x.toDouble(), start.y.toDouble(), width, height, rect())
        } else {
            val x = start.x + click.x() - startX
            val y = start.y + click.y() - startY
            val handle = requireNotNull(client).window.handle
            val bypass = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS ||
                GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS
            val other = (0..2).filter { it!=selected }.map { rect(it) }.minByOrNull {
                abs(it.x+it.w/2.0-(x+start.w/2.0))+abs(it.y+it.h/2.0-(y+start.h/2.0))
            } ?: start
            val snapping = settings.flag("enabled", true) && !bypass
            val (targetX, guideX) = if (snapping) snapped(x, start.w, width, other.x, other.w) else x to null
            val (targetY, guideY) = if (snapping) snapped(y, start.h, height, other.y, other.h) else y to null
            snapX = guideX
            snapY = guideY
            layout.move(targetX, targetY, width, height, start)
        }
        return true
    }

    override fun mouseReleased(click: Click): Boolean {
        if (drag == null) return false
        drag = null
        snapX = null
        snapY = null
        dockToolbar()
        save()
        return true
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        val box = rect()
        if (!box.contains(x, y)) return false
        drag = null
        layout.scale += vertical * 0.1
        layout.move(box.x.toDouble(), box.y.toDouble(), width, height, rect())
        dockToolbar()
        save()
        return true
    }

    override fun close() {
        drag = null
        snapX = null
        snapY = null
        save()
        client?.setScreen(parent)
    }

    override fun shouldPause() = false
}




internal object CinderMaceHud {
    private const val WIDTH = 128

    fun bounds(client: MinecraftClient, layout: WatermarkLayout, module: MaceHudModule): Rect {
        val height = 19 + (if (module.showCooldown) 14 else 0) +
            (if (module.showFallDistance) 12 else 0) + (if (module.showSmashReadiness) 12 else 0)
        val window = client.window
        return layout.place(window.scaledWidth, window.scaledHeight,
            (WIDTH * module.scale).roundToInt(), (height * module.scale).roundToInt())
    }

    fun draw(context: DrawContext, client: MinecraftClient, module: MaceHudModule, box: Rect, preview: Boolean = false) {
        val player = client.player
        val holding = player?.mainHandStack?.isOf(net.minecraft.item.Items.MACE) == true
        if (!preview && (player == null || !module.enabled() || module.onlyShowWhileHoldingMace && !holding)) return
        val font = client.textRenderer
        val scale = box.w.toFloat() / WIDTH
        if (scale <= 0f) return
        val h = (box.h / scale).roundToInt()
        val color = if (module.useThemeColor) CinderTheme.readable() else module.hudColor or 0xFF000000.toInt()
        val matrices = context.matrices
        matrices.pushMatrix()
        try {
            matrices.translate(box.x.toFloat(), box.y.toFloat())
            matrices.scale(scale)
            if (module.background) CinderGlass.card(context, 0, 0, WIDTH, h, 6, 0x50000000, CinderTheme.BORDER, CinderTheme.PANEL)
            CinderGlass.pill(context, 2, 4, 3, h - 8, color)
            context.drawTextWithShadow(font, if (holding || preview) "Mace held" else "Mace not held", 11, 5, CinderTheme.TEXT)
            var y = 19
            if (module.showCooldown) {
                val progress = if (preview) 0.72f else requireNotNull(player)
                    .getAttackCooldownProgress(client.renderTickCounter.getTickProgress(false)).coerceIn(0f, 1f)
                context.rounded(Rect(11, y, WIDTH - 22, 5), CinderTheme.INSET)
                context.fill(11, y, 11 + ((WIDTH - 22) * progress).roundToInt(), y + 5, color)
                y += 12
            }
            if (module.showFallDistance) {
                val fall = if (preview) 2.4 else requireNotNull(player).fallDistance
                val tenths = (fall * 10).roundToInt().coerceAtLeast(0)
                context.drawTextWithShadow(font, "Fall ${tenths / 10}.${tenths % 10} blocks", 11, y, CinderTheme.TEXT)
                y += 12
            }
            if (module.showSmashReadiness) {
                val ready = preview || holding && net.minecraft.item.MaceItem.shouldDealAdditionalDamage(requireNotNull(player))
                context.drawTextWithShadow(font, if (ready) "Smash ready" else "Smash unavailable",
                    11, y, if (ready) 0xFFBAE9C5.toInt() else CinderTheme.MUTED)
            }
        } finally {
            matrices.popMatrix()
        }
    }
}

internal object CinderCounterHud {
    val preview = listOf(
        dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter("Motion Scanner  4",1f),
        dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter("Spawner Beam  3",1f),
        dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter("ChunkFinder  12",1f),
        dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter("Player ESP  2",1f)
    )
    private fun eased(progress:Float)=progress*progress*(3f-2f*progress)
    private fun baseWidth(mc:MinecraftClient,rows:List<dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter>) =
        maxOf(76,rows.maxOfOrNull { mc.textRenderer.getWidth(it.label())+17 } ?: 76)
    private fun rowHeight(mc:MinecraftClient)=mc.textRenderer.fontHeight+10
    private fun baseHeight(mc:MinecraftClient,rows:List<dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter>) =
        maxOf(rowHeight(mc)+2,ceilHeight(rows.sumOf { ((rowHeight(mc)+4)*eased(it.progress())).toDouble() }+2),ceilHeight(rows.dropLast(1).sumOf { ((rowHeight(mc)+4)*eased(it.progress())).toDouble() }+rowHeight(mc)+2))
    private fun ceilHeight(value:Double)=kotlin.math.ceil(value).toInt()

    fun bounds(mc:MinecraftClient,layout:WatermarkLayout,width:Int,height:Int,
               rows:List<dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter>):Rect {
        val bw=baseWidth(mc,rows);val bh=baseHeight(mc,rows)
        val box=layout.place(width,height,bw,bh)
        val count=mc.player?.statusEffects?.count { it.shouldShowIcon() } ?: 0
        // Vanilla has two rows of 24px status icons (plus demo offset).
        val safeTop=minOf(72,height/2)
        val rightStrip=width-minOf(width,count*25+6)
        if(count==0 || box.y>=safeTop || box.right<=rightStrip)return box
        val scale=minOf(box.w.toDouble()/bw,box.h.toDouble()/bh,(height-safeTop-4).coerceAtLeast(1).toDouble()/bh)
        val newW=(bw*scale).roundToInt().coerceAtLeast(1)
        val newH=(bh*scale).roundToInt().coerceAtLeast(1)
        return Rect((box.right-newW).coerceIn(0,maxOf(0,width-newW)),safeTop,newW,newH)
    }

    fun draw(context:DrawContext,mc:MinecraftClient,
             rows:List<dev.cinder.basefinding.parity.gui.BaseFindingCounters.Counter>,box:Rect) {
        if(rows.isEmpty())return
        val font=mc.textRenderer
        val bw=baseWidth(mc,rows);val bh=baseHeight(mc,rows);val rh=rowHeight(mc)
        val scale=minOf(box.w.toFloat()/bw,box.h.toFloat()/bh)
        if(scale<=0f)return
        fun alpha(color:Int,opacity:Float)=(((color ushr 24)*opacity).roundToInt().coerceIn(0,255) shl 24) or (color and 0xFFFFFF)
        val matrices=context.matrices
        matrices.pushMatrix()
        try {
            matrices.translate(box.x.toFloat(),box.y.toFloat());matrices.scale(scale)
            var y=0f
            for(row in rows) {
                val progress=row.progress();val w=maxOf(76,font.getWidth(row.label())+17)
                val x=bw-w
                val top=y.roundToInt()
                CinderGlass.card(context,x,top,w,rh,6,alpha(0x50000000,progress),alpha(CinderTheme.BORDER,progress),alpha(CinderTheme.PANEL,progress))
                CinderGlass.pill(context,x+2,top+4,3,rh-8,alpha(CinderTheme.readable(),progress))
                context.drawText(font,row.label(),x+10,top+5,alpha(CinderTheme.TEXT,progress),false)
                y+=(rh+4)*eased(progress)
            }
        } finally { matrices.popMatrix() }
    }

    fun render(context:DrawContext,mc:MinecraftClient,layout:WatermarkLayout) {
        if(!layout.visible){dev.cinder.basefinding.parity.gui.BaseFindingCounters.clear();return}
        val rows=dev.cinder.basefinding.parity.gui.BaseFindingCounters.collect()
        if(rows.isEmpty())return
        draw(context,mc,rows,bounds(mc,layout,context.scaledWindowWidth,context.scaledWindowHeight,rows))
    }
}
