package dev.cinder.fabric

import com.google.gson.JsonPrimitive
import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.client.input.KeyInput
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW
import kotlin.math.roundToInt

/** Shared exact-value editor; changes are committed only after validation. */
internal class CinderValueScreen(
    private val parent: Screen, title: Text, private var draft: String,
    private val maxLength: Int, private val hint: String, private val commit: (String) -> Boolean
) : Screen(title), dev.cinder.fabric.ui.CinderOverlay {
    private lateinit var field: TextFieldWidget
    private var error = false
    private var left = 0
    private var top = 0
    private var panelWidth = 0
    override fun init() {
        panelWidth = minOf(360, width - 16)
        left = (width - panelWidth) / 2
        top = maxOf(4, (height - 116) / 2)
        field = addDrawableChild(TextFieldWidget(textRenderer, left + 8, top + 44, panelWidth - 16, 20, title))
        field.setMaxLength(maxLength)
        field.text = draft
        field.setChangedListener { draft = it; error = false }
        val half = (panelWidth - 20) / 2
        addDrawableChild(cinderButton(textRenderer, Text.literal("Apply"), left + 8, top + 86, half, 20, primary = true) { apply() })
        addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), left + 12 + half, top + 86, half, 20) { close() })
        setInitialFocus(field)
    }
    private fun apply() { if (commit(draft)) close() else error = true }
    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0, 0, width, height, 0xD0101018.toInt())
        context.cinderPanel(textRenderer, Rect(left, top, panelWidth, 116), title.string)
        context.drawWrappedText(textRenderer, Text.literal(hint), left + 8, top + 21, panelWidth - 16, CinderTheme.MUTED, false)
        if (error) context.drawText(textRenderer, "Invalid value. Check the format or range.", left + 8, top + 70, 0xFFFFA0A0.toInt(), false)
        super.render(context, mouseX, mouseY, delta)
    }
    override fun keyPressed(input: KeyInput): Boolean {
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) { apply(); return true }
        return super.keyPressed(input)
    }
    override fun close() { MinecraftClient.getInstance().setScreen(parent) }
    override fun shouldPause() = false
}

/** A bounded scrolling dropdown, shared by every enum and string mode. */
internal class CinderChoiceScreen(
    private val parent: Screen, title: Text, private val choices: List<String>,
    private val current: String, private val label: (String) -> String, private val choose: (String) -> Unit
) : Screen(title), dev.cinder.fabric.ui.CinderOverlay {
    private var scroll = 0.0
    private var target = 0.0
    private var left = 0
    private var panelWidth = 0
    private var top = 32
    private var bottom = 0
    private val rh = 23
    private var lastFrame = System.nanoTime()
    override fun init() {
        panelWidth = minOf(width - 16, maxOf(180, choices.maxOfOrNull { textRenderer.getWidth(label(it)) + 28 } ?: 180))
        left = (width - panelWidth) / 2
        top = 32 + (height - 64 - choices.size * rh).coerceAtLeast(0) / 2
        bottom = minOf(height - 34, top + choices.size * rh).coerceAtLeast(top + 1)
        target = target.coerceIn(0.0, limit())
        scroll = scroll.coerceIn(0.0, limit())
        addDrawableChild(cinderButton(textRenderer, Text.literal("Back"), left + 5, bottom + 4, panelWidth - 10, 20) { close() })
    }
    private fun limit() = maxOf(0, choices.size * rh - bottom + top).toDouble()
    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val now = System.nanoTime()
        scroll += (target - scroll) * (1 - kotlin.math.exp(-24.0 * ((now-lastFrame)/1e9).coerceIn(0.0,.05)))
        lastFrame = now
        context.fill(0, 0, width, height, 0xD0101018.toInt())
        context.cinderPanel(textRenderer, Rect(left, top - 26, panelWidth, bottom - top + 55), title.string)
        context.enableScissor(left, top, left + panelWidth, bottom)
        try {
            for (i in (scroll/rh).toInt() until minOf(choices.size, ((scroll+bottom-top)/rh).toInt()+1)) {
                val value = choices[i]
                val r = Rect(left+5, top+i*rh-scroll.toInt()+1, panelWidth-10, rh-2)
                val hover = r.contains(mouseX.toDouble(), mouseY.toDouble()) && mouseY >= top && mouseY < bottom
                context.rounded(r, if (value == current) CinderTheme.selection() else if (hover) 0x30FFFFFF else CinderTheme.INSET)
                if (value == current) context.fill(r.x, r.y + 4, r.x + 2, r.bottom - 4, CinderTheme.readable())
                context.drawText(textRenderer, textRenderer.trimToWidth(label(value), r.w-12), r.x+6, r.y+6, CinderTheme.TEXT, false)
            }
        } finally { context.disableScissor() }
        super.render(context, mouseX, mouseY, delta)
    }
    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        if (super.mouseClicked(click, doubled)) return true
        if (click.button() == 0 && click.y() >= top && click.y() < bottom) {
            val i = ((click.y()-top+scroll.toInt())/rh).toInt()
            if (!Rect(left + 5, top + i * rh - scroll.toInt() + 1, panelWidth - 10, rh - 2).contains(click.x(), click.y())) return false
            choices.getOrNull(i)?.let { choose(it); close() }
            return true
        }
        return false
    }
    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        target = (target - vertical*rh*3).coerceIn(0.0,limit()); return true
    }
    override fun close() { MinecraftClient.getInstance().setScreen(parent) }
    override fun shouldPause() = false
}

internal class CinderModuleSettingsScreen(
    private val parent: Screen, private val module: ModuleSettings, private val moduleName: String,
    private val labels: Map<String,String>, private val binding: KeyBinding?,
    private val save: () -> Unit, private val animations: Boolean, private val animationSpeed: Double
) : Screen(Text.literal(moduleName + " settings")), dev.cinder.fabric.ui.CinderOverlay {
    private data class Row(val key: String, val label: String, val section: Boolean = false, val y: Int = 0, val h: Int = 0,
                           val lines: List<net.minecraft.text.OrderedText> = emptyList())
    private var rows: List<Row> = emptyList()
    private var term = ""
    private var left = 0
    private var panelWidth = 0
    private var top = 55
    private var bottom = 0
    private var scroll = 0.0
    private var target = 0.0
    private var lastFrame = System.nanoTime()
    private var opened = lastFrame
    private var dragging: String? = null
    private var capturing = false
    private var confirmReset = false
    private var closingAt = 0L
    private val selectionCounts = mutableMapOf<String,Pair<String,Int>>()
    private var signature: List<String> = emptyList()
    private lateinit var search: TextFieldWidget

    private fun label(key: String) = when (key) {
        "@bind" -> "Keybind"
        "@reset" -> "Reset settings"
        "friendColorEnabled" -> "Friend colors"
        "dryRiptide" -> "Dry Riptide"
        "skinUsername", "replacementSkinUsername" -> "Username"
        "customReplacementName" -> "Alias"
        else -> if (module.allowsNaturalColor(key)) "Color" else labels[key] ?: key
    }
    private fun color(key: String): Boolean =
        module.value(key) is Int && (module.isRgbSetting(key) || key.endsWith("color", true) ||
            (key.startsWith("color") && !key.endsWith("Alpha")))
    private fun group(key: String): String {
        val value = module.value(key)
        return when {
            module.registrySelection(key) != null -> "Selections"
            color(key) || key.endsWith("Alpha") || key.contains("opacity", true) -> "Colors and opacity"
            value is Boolean -> "Options"
            value is Enum<*> || value is String && module.textField(key) == null -> "Modes"
            value is Number -> "Values"
            else -> "Text and identity"
        }
    }
    private fun rebuild(force: Boolean = false) {
        val keys = module.keys.filter { module.visible(it) }
        val inspector = if (module.id == "activity_inspector") dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets() else null
        val sig = keys + term + (inspector?.presetCount()?.toString() ?: "")
        if (!force && sig == signature) return
        signature = sig
        val query = term.trim()
        val out = mutableListOf<Row>()
        fun section(name: String, items: List<Row>) {
            val filtered = items.filter { query.isBlank() || it.label.contains(query, true) || it.key.contains(query, true) || name.contains(query,true) }
            if (filtered.isNotEmpty()) { out.add(Row("", name, true)); out.addAll(filtered) }
        }
        section("Module", listOf(Row("@bind","Keybind"),Row("@reset","Reset settings")))
        if (inspector != null) section("Activity presets", (0 until inspector.presetCount()).map { Row("@activity:"+it, inspector.presetName(it)) })
        for ((g,fields) in keys.groupBy { group(it) }) section(g, fields.map { Row(it,label(it)) })
        var offset = 0
        rows = out.map { r ->
            val lines = textRenderer.wrapLines(Text.literal(r.label), (panelWidth - 36).coerceAtLeast(1))
            val h = if (r.section) 24 else 31 + lines.size.coerceAtLeast(1) * textRenderer.fontHeight
            r.copy(y=offset,h=h,lines=lines).also { offset += h }
        }
        target = target.coerceIn(0.0,limit())
        scroll = scroll.coerceIn(0.0,limit())
    }
    override fun init() {
        panelWidth = minOf(500,width-14)
        left = (width-panelWidth)/2
        bottom = (height-30).coerceAtLeast(top+1)
        val half = (panelWidth - 20)/2
        search = addDrawableChild(TextFieldWidget(textRenderer,left+8,28,panelWidth-16,20,Text.literal("Search settings")))
        search.setMaxLength(100)
        search.text = term
        search.setSuggestion(if (term.isEmpty()) "Search settings..." else "")
        search.setChangedListener { term=it; search.setSuggestion(if(it.isEmpty()) "Search settings..." else ""); scroll=0.0;target=0.0;rebuild(true) }
        addDrawableChild(cinderButton(textRenderer, Text.literal(if(module.enabled) "Enabled" else "Disabled"), left+8,height-25,half,20) { b ->
            module.enabled = !module.enabled; b.message=Text.literal(if(module.enabled) "Enabled" else "Disabled");save()
        })
        addDrawableChild(cinderButton(textRenderer, Text.literal("Back"), left+12+half,height-25,half,20) { close() })
        rebuild(true)
    }
    private fun limit() = maxOf(0,(rows.lastOrNull()?.let { it.y+it.h } ?: 0) - bottom + top).toDouble()
    private fun rect(r: Row) = Rect(left+8, top+r.y-scroll.toInt()+2,panelWidth-20,r.h-4)
    private fun control(r: Rect) = Rect(r.x+8,r.bottom-22,r.w-16,17)
    private fun describe(key: String): String? {
        if (module.id == "freecam") {
            if (key in setOf("continueMovement","keepWalking","bodyFollowsKeys") && module.value("freezePlayer") == true)
                return "Blocked by Freeze Player. Disable it to preserve movement."
            dev.cinder.visuals.FreecamModule.settingDescription(key)?.let { return it }
        }
        if (module.registrySelection(key) != null) return "Choose entries from the Minecraft registry."
        module.textField(key)?.let { return it.hint }
        dev.cinder.basefinding.parity.compat.LegacyBridge.settingDescription(module.id,key)?.takeIf { it.isNotBlank() }?.let { return it }
        return when {
            key == "@bind" -> "Click to capture a key. Delete clears; Escape cancels."
            key == "@reset" -> "Restore module setting defaults. Click twice to confirm."
            key.startsWith("@activity:") -> "Toggle this activity preset."
            module.value(key) is Number && !color(key) -> "Drag to adjust, or right-click for an exact value."
            module.registrySelection(key) != null -> "Choose entries from the Minecraft registry."
            module.value(key) is Boolean -> "Toggle " + label(key) + "."
            module.value(key) is Enum<*> -> "Choose a mode for " + label(key) + "."
            color(key) -> "Edit RGB, HSV and available opacity channels."
            else -> "Change " + label(key) + "."
        }
    }
    private fun display(key: String): String {
        if (key == "@bind") return if(capturing) "Press a key..." else binding?.boundKeyLocalizedText?.string ?: "Unbound"
        if (key == "@reset") return if(confirmReset) "Confirm reset" else "Reset to defaults"
        if (key.startsWith("@activity:")) return if(dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets().presetActive(key.substringAfter(':').toInt())) "Tracking" else "Not tracking"
        val v = module.value(key)
        if (module.registrySelection(key) != null) {
            val raw = v.toString()
            val count = selectionCounts[key]?.takeIf { it.first == raw }?.second ?: raw.split(',').count { it.isNotBlank() }.also { selectionCounts[key] = raw to it }
            return count.toString() + " selected  >"
        }
        if (color(key)) return if(v == -1 && module.allowsNaturalColor(key)) "Natural  >" else if(module.isRgbSetting(key)) "#%06X  >".format((v as Int) and 0xFFFFFF) else "#%08X  >".format(v)
        return when(v) {
            is Boolean -> if(v) "On" else "Off"
            is Enum<*> -> v.name + "  >"
            is Float, is Double -> "%.2f".format(java.util.Locale.ROOT,(v as Number).toDouble())
            is Number -> v.toString()
            is String -> if (module.textField(key) != null) (if(v.isEmpty()) "Edit..." else v) else v + "  >"
            else -> v.toString()
        }
    }
    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val now = System.nanoTime()
        if(closingAt != 0L && now-closingAt >= 140_000_000L) { MinecraftClient.getInstance().setScreen(parent); return }
        val dt = ((now-lastFrame)/1e9).coerceIn(0.0,.05)
        lastFrame=now
        scroll = if(animations) scroll+(target-scroll)*(1-kotlin.math.exp(-24*animationSpeed*dt)) else target
        val fade = if(animations) ((now-opened)/180_000_000.0).coerceIn(0.0,1.0) else 1.0
        context.fill(0,0,width,height,(0xB0*fade).toInt().shl(24) or 0x101018)
        context.cinderPanel(textRenderer, Rect(left, 4, panelWidth, height - 8), title.string)
        context.enableScissor(left+4,top,left+panelWidth-4,bottom)
        var hovered: Row? = null
        try {
            if (rows.isEmpty()) context.drawText(textRenderer, "No matching settings", left + 13, top + 10, CinderTheme.MUTED, false)
            for (row in rows) {
                val r=rect(row)
                if (r.bottom <= top || r.y >= bottom) continue
                if (row.section) {
                    context.drawText(textRenderer,row.label,r.x+5,r.y+7,CinderTheme.readable(),false)
                    val divider = r.x + 12 + textRenderer.getWidth(row.label)
                    if (divider < r.right - 5) context.fill(divider, r.y + 11, r.right - 5, r.y + 12, CinderTheme.BORDER)
                    continue
                }
                val hover=r.contains(mouseX.toDouble(),mouseY.toDouble()) && mouseY in top until bottom
                if(hover) hovered=row
                context.rounded(r,if(hover) CinderTheme.selection() else CinderTheme.INSET)
                if (hover) context.fill(r.x, r.y + 4, r.x + 2, r.bottom - 4, CinderTheme.readable())
                row.lines.forEachIndexed { i,line -> context.drawText(textRenderer,line,r.x+8,r.y+5+i*textRenderer.fontHeight,CinderTheme.TEXT,false) }
                val c=control(r); val key=row.key
                val v=if(key.startsWith("@")) null else module.value(key)
                val text=display(key)
                context.rounded(c,0x40101018)
                if(v is Number && !color(key)) {
                    val range=module.range(key)
                    val fraction=if(range.endInclusive>range.start) ((v.toDouble()-range.start)/(range.endInclusive-range.start)).coerceIn(0.0,1.0) else 0.0
                    val right=c.right-68
                    val bar=Rect(c.x+5,c.y+7,(right-c.x-5).coerceAtLeast(1),3)
                    context.paint(bar,CinderTheme.BORDER)
                    context.paint(Rect(bar.x,bar.y,(bar.w*fraction).roundToInt(),bar.h),CinderTheme.readable())
                    val hx=bar.x+(bar.w*fraction).roundToInt()
                    context.fill(hx-2,c.y+4,hx+3,c.y+13,CinderTheme.TEXT)
                    context.drawText(textRenderer,textRenderer.trimToWidth(text,62),right+5,c.y+4,CinderTheme.TEXT,false)
                } else if(v is Boolean) {
                    val x=c.right-32
                    context.rounded(Rect(x,c.y+3,27,11),if(v) CinderTheme.accent() else CinderTheme.BORDER)
                    val knob=x+if(v) 17 else 3
                    context.fill(knob,c.y+5,knob+7,c.y+12,if(v) CinderTheme.accentText() else CinderTheme.MUTED)
                    context.drawText(textRenderer,text,c.x+6,c.y+4,CinderTheme.TEXT,false)
                } else {
                    if(v is Int && color(key)) {
                        context.fill(c.x+5,c.y+3,c.x+20,c.y+14,v or 0xFF000000.toInt())
                        context.drawText(textRenderer,textRenderer.trimToWidth(text,c.w-32),c.x+26,c.y+4,CinderTheme.TEXT,false)
                    } else context.drawText(textRenderer,textRenderer.trimToWidth(text,c.w-12),c.x+6,c.y+4,CinderTheme.TEXT,false)
                }
            }
        } finally { context.disableScissor() }
        if(limit()>0) {
            val h=bottom-top
            val thumb=(h*h/(h+limit())).toInt().coerceIn(minOf(8,h),h)
            val y=top+((h-thumb)*scroll/limit()).toInt()
            context.fill(left+panelWidth-7,y,left+panelWidth-4,y+thumb,CinderTheme.readable())
        }
        super.render(context,mouseX,mouseY,delta)
        hovered?.let { row -> describe(row.key)?.let { desc -> context.drawTooltip(textRenderer.wrapLines(Text.literal(desc),minOf(240,width-20)),mouseX,mouseY) } }
        val transition = if(closingAt != 0L) ((now-closingAt)/140_000_000.0).coerceIn(0.0,1.0) else 1.0-fade
        if(animations && transition > .01) context.fill(left,4,left+panelWidth,height-4,((transition*190).toInt() shl 24) or 0x101018)
    }
    private fun update(key: String, value: JsonPrimitive): Boolean {
        if(!module.accepts(key,value) || !module.update(key,value)) return false
        save();rebuild();return true
    }
    private fun setSlider(key:String,x:Double) {
        val row=rows.firstOrNull { it.key==key } ?: return
        val c=control(rect(row)); val range=module.range(key)
        val f=((x-c.x-5)/(c.w-73).coerceAtLeast(1)).coerceIn(0.0,1.0)
        val v=range.start+f*(range.endInclusive-range.start)
        val number:Number=when {
            module.value(key) is Int -> v.roundToInt()
            module.id=="reach" && key.endsWith("Distance") -> (v*4).roundToInt()/4.0
            (module.id=="spider" && key=="climbSpeed") || (module.id=="freecam" && key=="speed") -> (v*10).roundToInt()/10.0
            module.id=="freecam" && key=="verticalSpeed" -> (v*20).roundToInt()/20.0
            else -> (v*100).roundToInt()/100.0
        }
        if(module.update(key,JsonPrimitive(number))) rebuild()
    }
    override fun mouseClicked(click:Click,doubled:Boolean):Boolean {
        if(capturing || closingAt != 0L) return true
        if(super.mouseClicked(click,doubled)) return true
        if(click.y()<top || click.y()>=bottom) return false
        val row=rows.firstOrNull { !it.section && rect(it).contains(click.x(),click.y()) } ?: return false
        val key=row.key
        if(key=="@bind") { capturing=true; setFocused(null); return true }
        if(key=="@reset") { if(confirmReset){ module.resetSettings();save();rebuild(true) };confirmReset=!confirmReset;return true }
        confirmReset=false
        if(key.startsWith("@activity:")) {
            dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets().selectPreset(key.substringAfter(':').toInt());save();return true
        }
        val selection=module.registrySelection(key)
        if(selection!=null) { MinecraftClient.getInstance().setScreen(CinderRegistryScreen(this,module,key,selection,row.label,save));return true }
        if(color(key)) { MinecraftClient.getInstance().setScreen(CinderRgbScreen(this,module,key,row.label,save));return true }
        val v=module.value(key)
        when {
            v is Boolean -> update(key,JsonPrimitive(!v))
            v is Number -> {
                val c=control(rect(row))
                if(click.button()==1 || click.x()>=c.right-68 || click.y()<c.y) {
                    val range=module.range(key)
                    MinecraftClient.getInstance().setScreen(CinderValueScreen(this,Text.literal(row.label),v.toString(),32,
                        "Range: "+range.start+" - "+range.endInclusive) { s ->
                        val n:Number?=if(v is Int) s.toIntOrNull() else s.toDoubleOrNull()?.takeIf{it.isFinite()}
                        n!=null && update(key,JsonPrimitive(n))
                    })
                } else { dragging=key;setSlider(key,click.x()) }
            }
            module.textField(key)!=null -> MinecraftClient.getInstance().setScreen(CinderCosmeticTextScreen(this,module,key,row.label,save))
            v is Enum<*> || v is String -> {
                val options=module.options(key)
                val current=if(v is Enum<*>) v.name else v.toString()
                if(options.isNotEmpty()) MinecraftClient.getInstance().setScreen(CinderChoiceScreen(this,Text.literal(row.label),options,current,
                    { it.replace('_',' ') }) { update(key,JsonPrimitive(it)) })
            }
        }
        return true
    }
    override fun mouseDragged(click:Click,offsetX:Double,offsetY:Double):Boolean {
        dragging?.let { setSlider(it,click.x());return true }
        return super.mouseDragged(click,offsetX,offsetY)
    }
    override fun mouseReleased(click:Click):Boolean {
        if(dragging!=null){dragging=null;save();return true}
        return super.mouseReleased(click)
    }
    override fun mouseScrolled(x:Double,y:Double,horizontal:Double,vertical:Double):Boolean {
        if(y>=top && y<bottom){target=(target-vertical*80).coerceIn(0.0,limit());return true}
        return super.mouseScrolled(x,y,horizontal,vertical)
    }
    override fun keyPressed(input:KeyInput):Boolean {
        if(capturing){
            if(input.key()!=GLFW.GLFW_KEY_ESCAPE){
                binding?.setBoundKey(if(input.key()==GLFW.GLFW_KEY_DELETE) InputUtil.UNKNOWN_KEY else InputUtil.fromKeyCode(input))
                KeyBinding.updateKeysByCode();MinecraftClient.getInstance().options.write();save()
            }
            capturing=false;return true
        }
        return super.keyPressed(input)
    }
    override fun close(){
        if(dragging!=null)save()
        dragging=null
        if(animations) { if(closingAt==0L) closingAt=System.nanoTime() }
        else MinecraftClient.getInstance().setScreen(parent)
    }
    override fun shouldPause()=false
}
