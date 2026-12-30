package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderGlass
import dev.cinder.fabric.ui.CinderTheme
import dev.cinder.fabric.ui.CinderUiTokens
import net.fabricmc.loader.api.FabricLoader
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.input.CharInput
import net.minecraft.client.input.KeyInput
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

internal class CinderClickGui(
    private val parent: Screen?,
    private val core: CinderCore,
    private val bindings: Map<String, KeyBinding>,
    private val save: () -> Unit,
    private val profiles: CinderProfiles,
    private val openBind: KeyBinding? = null
) : Screen(Text.literal("Cinder 1.5.4")), dev.cinder.fabric.ui.CinderOverlay {
    private val categories = core.categories
    private val orderedModules = categories.flatMap { category ->
        val modules = core.modulesIn(category)
        if (category == CinderCategory.BASE_FINDER) modules else modules.sortedBy { it.id }
    }
    private val names = orderedModules.associateWith { when (it.id) { "stap" -> "STap"; "wtap" -> "WTap"; "mace_hud" -> "Mace HUD"; "sus_chunks" -> "SusChunks"; "chunk_finder" -> "ChunkFinder"
        "block_entity_finder" -> "BlockEntity ESP"; "storage_finder" -> "Storage ESP"
        "suspicious_esp" -> "Suspicious ESP"; "tunnel_hole_esp" -> "Tunnel Hole ESP"
        "bedrock_void_esp" -> "Bedrock Void ESP"; "render_distance_toggle" -> "Render Distance Toggle"
        "player_esp" -> "Player ESP"; "block_esp" -> "Block ESP"; "freelook" -> "FreeLook"; "custom_glint_v2" -> "Custom Glint V2"; "anti_vanish" -> "Anti Vanish (Visibility)"
        else -> label(it.id)
    } }
    private val fieldNames = orderedModules.associateWith { module -> module.keys.associateWith { key -> when {
        key == "skinFile" -> "Local PNG"
        module.id == "reach" && key == "entityInteractionDistance" -> "Entity reach"
        module.id == "reach" && key == "blockInteractionDistance" -> "Block reach"
        module.id == "animations" && key == "style" -> "Animation Mode"
        module.id == "inspect" && key == "variation" -> "Inspect Mode"
        else -> label(key)
    } } }
    private val root = core.layout
    private val preferences = run {
        val style = root.string("style", "old")
        if (style in setOf("panel", "linear", "beta", "dropdown")) root.addProperty("style", "old")
        root.remove("beta")
        root.remove("panel")
        root.section("old")
    }
    private val panels = mutableListOf<Panel>()
    private var recoveringLayout = false
    private var normalPanels: List<Panel>? = null
    private var normalPage = 0
    private data class Geometry(val x: Int, val y: Int, val page: Int, val width: Int, val height: Int,
                                val manual: Boolean, val arranged: Int?)
    private val preferredGeometry = mutableMapOf<CinderCategory, Geometry>()
    private fun geometry(p: Panel) = Geometry(p.x,p.y,p.page,p.w,p.maxHeight,p.manualHeight,p.arrangedBody)
    private fun remember(p: Panel) { preferredGeometry[p.category] = geometry(p) }
    private var query = ""
    private var searching = false
    private var capture: ModuleSettings? = null
    private var reset: ModuleSettings? = null
    private var active: Panel? = null
    private var grabX = 0.0
    private var grabY = 0.0
    private var slider: Pair<Row, Rect>? = null
    private var color: Pair<ModuleSettings, String>? = null
    private var entitiesEdit: ModuleSettings? = null
    private var openedAt = System.nanoTime()
    private var lastFrame = openedAt
    private val highlights = mutableMapOf<String, Float>()
    private var filtered = orderedModules
    private var clippedLabel: String? = null
    private var layoutPage = 0
    private var pageCount = 1
    private var dragStart: Triple<Int, Int, Int?>? = null
    private var resizing: Panel? = null
    private var resizeOffset = 0.0
    private val resizeGrip = 7
    private val margin = 7
    private val panelGap = 7
    private val clientLabels = listOf("HUD editor", "Base Finding notifications", "Friends", "Animations", "Background effects", "Animation speed", "GUI scale")
    private val header get() = maxOf(23, textRenderer.fontHeight + 12)
    private var rowHeight = 23
    private val preferredWidths = mutableMapOf<CinderCategory,Int>()
    private val minimumY get() = 38

    private fun preferredWidth(category: CinderCategory): Int = preferredWidths.getOrPut(category) {
        val labels = names.filterKeys { it.category == category }.values +
            categories.filter { it.parent == category }.map { it.title } +
            (if (category == CinderCategory.CLIENT) clientLabels else emptyList())
        val moduleWidth = (labels.maxOfOrNull { textWidth(it) } ?: 0) + 34
        val headerWidth = textWidth(category.title) + 54
        maxOf(116, moduleWidth, headerWidth).coerceAtMost((sw() - margin * 2).coerceAtLeast(1))
    }
    private fun shown(p: Panel) = p.visible && p.page == layoutPage
    private fun previousPageRect() = Rect(sw() - 86, 8, 18, 19)
    private fun nextPageRect() = Rect(sw() - 25, 8, 18, 19)
    private fun overlaps(a: Rect, b: Rect) =
        a.x < b.right + 3 && a.right + 3 > b.x && a.y < b.bottom + 3 && a.bottom + 3 > b.y
    private fun bounds(p: Panel): Rect {
        val h = headerRect(p)
        return Rect(h.x,h.y,h.w,h.h+body(p,rows(p).size)+(if(p.collapsed) 0 else resizeGrip))
    }
    private fun validPosition(p: Panel) = true

    private val accent get() = CinderTheme.readable()
    private val light get() = CinderTheme.TEXT
    private val muted get() = CinderTheme.MUTED
    private val linear = dev.cinder.fabric.ui.CinderGlass.LINEAR

    private class Panel(val category: CinderCategory, var x: Int, var y: Int, var w: Int, var maxHeight: Int,
                        var visible: Boolean, var collapsed: Boolean) {
        val name get() = category.title
        var page = 0
        var arrangedBody: Int? = null
        var manualHeight = false
        var open: ModuleSettings? = null
        var scroll = 0.0
        var scrollTarget = 0.0
    }

    private data class Row(val title: String, val module: ModuleSettings? = null, val key: String? = null,
                           val category: CinderCategory? = null)

    private var settingsEditorSize: Pair<Int, Int>? = null

    override fun init() {
        preferredWidths.clear()
        rowHeight = maxOf(23,textRenderer.fontHeight+12,
            (names.values+categories.map { it.title }+clientLabels).maxOfOrNull {
                textRenderer.wrapLines(Text.literal(it),(sw()-56).coerceAtLeast(1)).size*textRenderer.fontHeight+8
            } ?: 23)
        val previousSize = settingsEditorSize
        settingsEditorSize = null
        if (previousSize != (width to height)) {
            restorePanels()
            if (query.isNotBlank() && color == null && entitiesEdit == null) filter()
        }
    }

    private fun restorePanels() {
        active = null
        resizing = null
        slider = null
        restoreSearchLayout()
        panels.clear()
        val records = preferences.get("panels")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        val hasSavedLayout = records.entrySet().any { (_, v) -> v.isJsonObject && v.asJsonObject.has("x") }
        val margin = 8
        val gap = 8
        val panelWidth = 116
        for ((index, category) in categories.withIndex()) {
            val saved = records.get(category.panelKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
            val defaultX = margin + (index % 4) * (panelWidth + gap)
            val defaultY = minimumY + (index / 4) * 120
            val panel = Panel(category,
                saved.number("x", defaultX.toDouble()).roundToInt().coerceIn(0, 1_000_000),
                saved.number("y", defaultY.toDouble()).roundToInt().coerceIn(0, 1_000_000),
                preferredWidth(category),
                saved.number("height", 286.0).roundToInt().coerceIn(1, 10000),
                category == CinderCategory.CINDER || saved.flag("visible", category in defaultVisible),
                saved.flag("collapsed", false))
            panel.manualHeight = saved.flag("manualHeight", false)
            panel.page = saved.number("page", 0.0).roundToInt().coerceIn(0, categories.size)
            if (saved.has("arrangedBody")) panel.arrangedBody = saved.number("arrangedBody", 0.0).roundToInt().coerceIn(0, 10000)
            panels.add(panel)
        }
        preferredGeometry.clear()
        if (!hasSavedLayout) arrangePanels() else {
            for (panel in panels) {
                val saved = records.get(panel.category.panelKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
                preferredGeometry[panel.category] = geometry(panel).copy(
                    width = saved.number("width",panel.w.toDouble()).roundToInt().coerceIn(1,4096))
            }
            recoverPanels()
        }
    }

    private fun arrangePanels() {

        active = null
        resizing = null
        slider = null
        val visible = categories.mapNotNull { category -> panels.firstOrNull { it.category == category && it.visible } }
        if (visible.isEmpty()) { layoutPage = 0; pageCount = 1; return }
        val slotWidth = visible.maxOf { preferredWidth(it.category) }
        val columns = ((sw() - margin * 2 + panelGap) / (slotWidth + panelGap)).coerceAtLeast(1)
        val available = (sh() - 28 - minimumY).coerceAtLeast(header + 1)
        val maxRows = ((available + panelGap) / (header + rowHeight * 2 + resizeGrip + panelGap)).coerceAtLeast(1)
        val capacity = columns * maxRows
        pageCount = ((visible.size + capacity - 1) / capacity).coerceAtLeast(1)
        val rows = minOf(maxRows, ((visible.size + columns - 1) / columns).coerceAtLeast(1))
        val slotHeight = ((available + panelGap) / rows).coerceAtLeast(header)
        visible.forEachIndexed { index, panel ->
            val slot = index % capacity
            panel.page = index / capacity
            panel.x = margin + slot % columns * (slotWidth + panelGap)
            panel.y = minimumY + slot / columns * slotHeight
            panel.w = preferredWidth(panel.category)
            panel.arrangedBody = (slotHeight - header - resizeGrip - panelGap).coerceAtLeast(0)
            panel.scroll = 0.0
            panel.scrollTarget = 0.0
        }
        layoutPage = layoutPage.coerceIn(0,pageCount-1)
        clampPanels()
        if (!recoveringLayout && normalPanels == null) for (panel in visible) remember(panel)
    }

    private fun clampPanels() {
        for (panel in panels) {
            panel.w = preferredWidth(panel.category)
            panel.x = panel.x.coerceIn(0, (sw() - panel.w).coerceAtLeast(0))
            val minimumBody = if (panel.collapsed) 0 else rowHeight + resizeGrip
            panel.y = panel.y.coerceIn(minimumY, (sh() - header - 28 - minimumBody).coerceAtLeast(minimumY))
        }
    }

    private fun recoverPanels() {
        val previous = recoveringLayout
        recoveringLayout = true
        try { recoverPanelsInternal() } finally { recoveringLayout = previous }
    }

    private fun recoverPanelsInternal() {
        clampPanels()
        val visible = panels.filter { it.visible }
        pageCount = (visible.maxOfOrNull { it.page } ?: 0) + 1
        layoutPage = layoutPage.coerceIn(0,pageCount-1)
        val accepted = mutableListOf<Panel>()
        for (panel in visible) {
            if (!panel.collapsed && rows(panel).isNotEmpty() && body(panel,rows(panel).size) < rowHeight &&
                sh()-minimumY-28-header-resizeGrip >= rowHeight) panel.arrangedBody = null
            val saved = preferredGeometry[panel.category]
            if (saved != null && (saved.x != panel.x || saved.y != panel.y || saved.width < panel.w) &&
                accepted.any { it.page == panel.page && overlaps(bounds(it), bounds(panel)) }) {
                arrangePanels()
                return
            }
            accepted.add(panel)
        }
        pageCount = (visible.maxOfOrNull { it.page } ?: 0) + 1
        layoutPage = layoutPage.coerceIn(0,pageCount-1)
    }

    private fun animate(from: Float, to: Float, speed: Float, seconds: Float): Float =
        from + (to - from) * -kotlin.math.expm1(-seconds * speed)
    
    private fun persist() {
        val records = preferences.section("panels")
        for (p in normalPanels ?: panels) records.section(p.category.panelKey).apply {
            val preferred = preferredGeometry[p.category] ?: geometry(p)
            addProperty("x", preferred.x)
            addProperty("y", preferred.y)
            addProperty("width", preferred.width)
            addProperty("height", preferred.height)
            addProperty("manualHeight", preferred.manual)
            addProperty("visible", p.visible)
            addProperty("collapsed", p.collapsed)
            addProperty("page", preferred.page)
            preferred.arranged?.let { addProperty("arrangedBody", it) } ?: remove("arrangedBody")
        }
        save()
    }

    private fun rows(panel: Panel): List<Row> = buildList {
        for (category in categories) {
            if (normalPanels == null && category.parent == panel.category) add(Row(category.title, category = category))
        }
        if (normalPanels == null && panel.category == CinderCategory.CLIENT) {
            addAll(listOf(Row("HUD editor"), Row("Base Finding notifications"), Row("Friends"), Row("Animations"), Row("Background effects"), Row("Animation speed"), Row("GUI scale")))
        }
        val visible = if (panel.open != null) listOfNotNull(panel.open)
            else filtered.filter { it.category == panel.category }
        for (module in visible) {
            add(Row(names.getValue(module), module))
            if (panel.open === module) {
                add(Row("Bind", module, "@bind"))
                if (module.id == "activity_inspector") {
                    val inspector = dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets()
                    for (i in 0 until inspector.presetCount()) {
                        add(Row(inspector.presetName(i), module, "@activity:$i"))
                    }
                }
                for (key in module.keys) if (module.visible(key)) {
                    val name = when {
                        module.allowsNaturalColor(key) -> "Color"
                        key == "friendColorEnabled" -> "Friend colors"
                        key == "replacementSkinUsername" || key == "skinUsername" -> "Username"
                        key == "customReplacementName" -> "Alias"
                        else -> fieldNames.getValue(module).getValue(key)
                    }
                    add(Row(name, module, key))
                }
                add(Row("Reset to defaults", module, "@reset"))
            }
        }
    }

    private fun body(panel: Panel, count: Int): Int {
        if(panel.collapsed)return 0
        val available=(sh()-displayedY(panel)-header-28-resizeGrip).coerceAtLeast(0)
        val wanted=if(panel.manualHeight) panel.maxHeight else minOf(panel.arrangedBody ?: panel.maxHeight,maxOf(rowHeight,count*rowHeight))
        return minOf(wanted,panel.arrangedBody ?: 10000,available).coerceAtLeast(0)
    }

    private fun resizeRect(p: Panel): Rect {
        val h=headerRect(p)
        return Rect(h.x,h.bottom+body(p,rows(p).size),h.w,if(p.collapsed)0 else resizeGrip)
    }

    private fun resizePanel(p: Panel, mouseY: Double) {
        val head=headerRect(p)
        var available=(sh()-28-resizeGrip-head.bottom).coerceAtLeast(0)
        // Keep the same non-overlap rule used for panel dragging. Stop at the next panel in this column.
        for(other in panels) {
            if(other===p || !shown(other))continue
            val b=bounds(other)
            if(b.y>=head.bottom && b.x<head.right+3 && b.right+3>head.x)
                available=minOf(available,(b.y-3-resizeGrip-head.bottom).coerceAtLeast(0))
        }
        val minimum=minOf(rowHeight,available)
        p.maxHeight=(mouseY-resizeOffset-head.bottom).roundToInt().coerceIn(minimum,available).coerceAtLeast(1)
        p.manualHeight=true
        p.arrangedBody=null
        val preferred = preferredGeometry[p.category] ?: geometry(p)
        if (normalPanels == null) preferredGeometry[p.category] = preferred.copy(height=p.maxHeight,manual=true,arranged=null)
        val limit=maxOf(0,rows(p).size*rowHeight-body(p,rows(p).size)).toDouble()
        p.scroll=p.scroll.coerceIn(0.0,limit)
        p.scrollTarget=p.scrollTarget.coerceIn(0.0,limit)
    }

    private fun displayedY(panel: Panel): Int = panel.y

    private fun headerRect(panel: Panel) = Rect(panel.x, displayedY(panel), panel.w, header)
    private fun searchRect(): Rect {
        val end = if (pageCount > 1) sw() - 92 else sw() - 7
        val start = if (sw() >= 270) 80 else 7
        val w = minOf(174, (end-start).coerceAtLeast(30))
        return Rect(start + (end-start-w).coerceAtLeast(0)/2, 8, w, 19)
    }
    private fun footerWidth() = minOf(96, ((sw()-18)/3).coerceAtLeast(1))
    private fun hudRect() = Rect(6, sh() - 23, footerWidth(), 18)
    private fun configsRect() = Rect(10+footerWidth(), sh() - 23, footerWidth(), 18)
    private fun themeRect() = Rect(14+footerWidth()*2, sh() - 23, footerWidth(), 18)
    private fun animationSpeed() = preferences.number("animationSpeed", 1.0).coerceIn(0.5, 2.0)
    private fun guiScale() = preferences.number("guiScale", 1.0).coerceIn(0.5, 1.0)
    private fun sw() = (width / guiScale()).toInt()
    private fun sh() = (height / guiScale()).toInt()
    private fun animations() = preferences.flag("animations", true)

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val gs = guiScale().toFloat()
        val smx = (mouseX / gs).toInt()
        val smy = (mouseY / gs).toInt()
        val now = System.nanoTime()
        val seconds = ((now - lastFrame) / 1e9).coerceIn(0.0, 0.05).toFloat()
        lastFrame = now
        val fade = if (animations()) ((now - openedAt) / 150_000_000.0 * animationSpeed()).coerceIn(0.0, 1.0) else 1.0
        if (preferences.flag("background", true)) {
            // Screen.renderBackground schedules the single blur pass.
            context.fillGradient(0, 0, context.scaledWindowWidth, context.scaledWindowHeight, 0x80141A24.toInt(), 0xB0101116.toInt())
        }
        context.matrices.pushMatrix()
        context.matrices.scale(gs, gs)
        clippedLabel = null
        for (panel in panels) if (shown(panel)) drawPanel(context, panel, smx, smy, seconds, fade)
        if (normalPanels != null && filtered.isEmpty()) {
            val hint = "No matching modules"
            write(context, hint, (sw() - textWidth(hint)) / 2, minimumY + 8, light)
        }
        context.paint(Rect(0, 0, sw(), 34), CinderUiTokens.BG_SECONDARY)
        context.fill(0, 33, sw(), 34, CinderUiTokens.BORDER)
        if (sw() >= 270) {
            context.flame(10, 7, 20)
            val brand = if (34 + textWidth(versionLabel) + 8 <= searchRect().x) versionLabel else "Cinder"
            write(context, fit(brand, (searchRect().x - 40).coerceAtLeast(1)), 34, 13, CinderUiTokens.TEXT_PRIMARY)
        }
        val search = searchRect()
        val typing = searching && color == null && entitiesEdit == null
        val showQuery = typing || ((color == null && entitiesEdit == null) && query.isNotEmpty())
        val rim = if (typing) CinderTheme.readable() else if (search.contains(smx.toDouble(), smy.toDouble())) CinderTheme.MUTED else CinderUiTokens.BORDER
        CinderUiTokens.cut(context, search.x, search.y, search.w, search.h, rim)
        CinderUiTokens.cut(context, search.x + 1, search.y + 1, search.w - 2, search.h - 2, CinderUiTokens.BG_ELEVATED)
        val prompt = if (search.w < 121) "Search · F7" else "Search modules · F7"
        val searchText = if (showQuery) tail(query + if (typing) "_" else "", search.w - 16) else prompt
        write(context, searchText, search.x + 8, search.y + 5, if (!showQuery) CinderUiTokens.TEXT_MUTED else CinderUiTokens.TEXT_PRIMARY, search.w - 16)
        if (pageCount > 1) {
            button(context, previousPageRect(), "<", smx, smy)
            button(context, nextPageRect(), ">", smx, smy)
            val pageText = (layoutPage+1).toString()+"/"+pageCount
            write(context,pageText,sw()-47-textWidth(pageText)/2,13,light)
        }
        context.paint(Rect(0, sh() - 30, sw(), 30), CinderUiTokens.BG_SECONDARY)
        context.fill(0, sh() - 30, sw(), sh() - 29, CinderUiTokens.BORDER)
        button(context, hudRect(), "HUD editor", smx, smy)
        button(context, configsRect(), "Configs", smx, smy)
        button(context, themeRect(), "Theme Color", smx, smy)
        if (sw() > 530) {
            val hint = "Right-click: settings  |  F6: arrange  |  F7: search"
            write(context, hint, sw() - 7 - textWidth(hint), sh() - 19, CinderUiTokens.TEXT_MUTED)
        }
        color?.let { (module, key) ->
            val rgb = module.isRgbSetting(key)
            val title = if (rgb) fieldNames.getValue(module).getValue(key) else "Color"
            val hint = if (rgb) "RRGGBB or blank for natural color" else "RGB or ARGB · Enter applies · Esc cancels"
            overlay(context, title, hint, true)
        }
        entitiesEdit?.let { overlay(context, "Entities", "Comma-separated IDs · Enter applies · Esc cancels", true) }
        capture?.let { overlay(context, "Press a key for ${names[it]}", "Esc cancels · Delete clears") }
        reset?.let {
            overlay(context, "Reset ${names[it]}?", "")
            button(context, dialogButton(false), "Cancel", smx, smy)
            button(context, dialogButton(true), "Reset", smx, smy)
        }
        if (color == null && entitiesEdit == null && capture == null && reset == null && smy in minimumY until sh() - 27) {
            clippedLabel?.let { context.drawTooltip(textRenderer, Text.literal(it), smx, smy) }
        }
        context.matrices.popMatrix()
    }

    private fun drawPanel(context: DrawContext, p: Panel, mouseX: Int, mouseY: Int, seconds: Float, fade: Double) {
        val head = headerRect(p)
        if (head.right <= 0 || head.x >= sw()) return
        val rows = rows(p)
        val body = body(p, rows.size)
        val limit = maxOf(0, rows.size * rowHeight - body).toDouble()
        p.scrollTarget = p.scrollTarget.coerceIn(0.0, limit)
        p.scroll = (if (animations()) animate(p.scroll.toFloat(), p.scrollTarget.toFloat(),
            (24 * animationSpeed()).toFloat(), seconds).toDouble() else p.scrollTarget).coerceIn(0.0, limit)
        val area = Rect(head.x, head.y, head.w, head.h + body + (if(p.collapsed) 0 else resizeGrip))
        val panelBg = blend(0x0017181B, CinderUiTokens.BG_SECONDARY, fade)
        val panelRim = blend(0x002B2D33, CinderUiTokens.BORDER, fade)
        if (linear) {
            val alpha = (0xE6 * fade).roundToInt().coerceIn(0, 255)
            val body = (panelBg and 0xFFFFFF) or (alpha shl 24)
            CinderGlass.glass(context, area.x, area.y, area.w, area.h, 12, blend(body, 0xFFFFFF or (alpha shl 24), 0.06), body, panelRim)
            CinderGlass.round(context, head.x + 3, head.y + 3, head.w - 6, head.h - 6, 8,
                CinderUiTokens.withAlpha(CinderUiTokens.BG_ELEVATED, alpha))
        } else {
            context.bordered(area, panelBg, panelRim, 8)
            context.fill(head.x + 1, head.y + 6, head.x + 3, head.bottom - 6, CinderUiTokens.withAlpha(CinderUiTokens.accent(), (180 * fade).roundToInt().coerceIn(0,255)))
        }
        if (area.contains(mouseX.toDouble(), mouseY.toDouble())) clippedLabel = null
        categoryIcon(context, p.category, head.x + 8, head.y + header / 2)
        val titleX = head.x + if (linear && p.category != CinderCategory.CINDER) 10 else 22
        val centerText = head.y + (header - textRenderer.fontHeight) / 2
        val count = if (normalPanels == null) core.modulesIn(p.category).size else filtered.count { it.category == p.category }
        val countText = if (count == 0) "" else count.toString()
        val countX = head.right - 18 - textWidth(countText)
        val titleSpace = countX - titleX - 4
        writeLabel(context, p.name, titleX, centerText, CinderUiTokens.TEXT_PRIMARY, titleSpace)
        if (textWidth(p.name) > titleSpace && head.contains(mouseX.toDouble(), mouseY.toDouble())) clippedLabel = p.name
        write(context, countText, countX, centerText, CinderUiTokens.TEXT_MUTED)
        write(context, if (p.collapsed) "+" else "-", head.right - 12, centerText, CinderUiTokens.TEXT_MUTED)
        if(!p.collapsed) {
            val grip=resizeRect(p)
            val hover=grip.contains(mouseX.toDouble(),mouseY.toDouble()) || resizing===p
            context.fill(grip.x+1,grip.y,grip.right-1,grip.bottom-1,if(hover) CinderTheme.selection() else CinderTheme.INSET)
            val center=grip.x+grip.w/2
            val length=minOf(18,(grip.w-4).coerceAtLeast(0))
            context.fill(center-length/2,grip.y+2,center+(length+1)/2,grip.y+3,if(hover) accent else muted)
            if(hover && resizing==null)clippedLabel="Drag to resize panel vertically"
        }
        if (body == 0) return
        if (!linear) context.fill(head.x + 2, head.bottom - 1, head.right - 2, head.bottom, CinderTheme.BORDER)
        val rowInset = if (limit > 0) 4 else 0
        context.enableScissor(head.x + 1, head.bottom, head.right - 1 - rowInset, head.bottom + body)
        try {
            val first = (p.scroll / rowHeight).toInt()
            val end = minOf(rows.size, ceil((p.scroll + body) / rowHeight).toInt())
            for (index in first until end) {
                val y = head.bottom + index * rowHeight - p.scroll.toInt()
                val hoverY = if (mouseY in head.bottom until head.bottom + body) mouseY else -1
                drawRow(context, rows[index], Rect(head.x + 3, y, head.w - 6 - rowInset, rowHeight), mouseX, hoverY, seconds)
            }
        } finally {
            context.disableScissor()
        }
        // Scrollbar tracks/handles removed: mouse-wheel scrolling and scissor clipping remain.
    }

    private fun categoryIcon(context: DrawContext, category: CinderCategory, x: Int, centerY: Int) {
        if (category == CinderCategory.CINDER) {
            context.flame(x, centerY - 5, 10)
            return
        }
        if (linear) return
        context.fill(x + 2, centerY - 2, x + 6, centerY + 2, accent)
    }

    private fun ModuleSettings.espColorPicker(setting: String?) =
        setting != null && ((id == "player_esp" && (setting == "friendColor" || setting == "color")) ||
            (id in setOf("tracers", "block_esp", "suspicious_esp", "storage_finder", "block_entity_finder",
                "sus_chunks", "activity_chunks", "chunk_scanner", "activity_inspector", "motion_scanner", "light_debug", "light_finder",
                "block_notifier", "bedrock_void_esp", "seed_chunk_finder", "spawner_beam", "chunk_finder", "tunnel_hole_esp") && !setting.endsWith("Alpha") &&
                (isRgbSetting(setting) || setting.endsWith("Color") || setting == "color")))

    private fun drawRow(context: DrawContext, row: Row, r: Rect, mouseX: Int, mouseY: Int, seconds: Float) {
        val module = row.module
        val setting = row.key
        if (setting?.startsWith("@activity:") == true) {
            val inspector = dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets()
            val index = setting.substringAfter(':').toIntOrNull() ?: return
            if (inspector.presetActive(index)) surface(context, Rect(r.x, r.y + 1, r.w, r.h - 2), CinderTheme.selection())
            if (r.contains(mouseX.toDouble(), mouseY.toDouble())) {
                surface(context, Rect(r.x, r.y + 1, r.w, r.h - 2), 0x20FFFFFF)
                clippedLabel = row.title + " (click to track/untrack)"
            }
            write(context, row.title, r.x + 6, r.y + (r.h - textRenderer.fontHeight) / 2, inspector.presetColor(index), r.w - 12)
            return
        }
        val hasPicker = module?.espColorPicker(setting) == true
        val on = module?.enabled == true || (module == null && panels.any { it.name == row.title && it.visible })
        if (setting == null && (module != null || on)) {
            val id = module?.id ?: row.title
            val target = if (on) 1f else 0f
            val previous = highlights[id] ?: target
            val strength = if (animations()) animate(previous, target, (20 * animationSpeed()).toFloat(), seconds) else target
            highlights[id] = strength
            if (strength > 0.01f) {
                val highlight = if (linear) Rect(r.x + 3, r.y + 2, r.w - 6, r.h - 4) else Rect(r.x + 1, r.y + 2, r.w - 2, r.h - 3)
                val tint = CinderTheme.selection()
                rowFill(context, highlight, blend(tint and 0xFFFFFF, tint, strength.toDouble()))
                if (!linear) context.fill(highlight.x + 1, highlight.y + 2, highlight.x + 2, highlight.bottom - 2,
                    CinderTheme.translucent((220 * strength).roundToInt()))
            }
        }
        val hoverRect = if (linear) Rect(r.x + 3, r.y + 1, r.w - 6, r.h - 2) else Rect(r.x, r.y + 1, r.w, r.h - 2)
        if (r.contains(mouseX.toDouble(), mouseY.toDouble())) rowFill(context, hoverRect, 0x20FFFFFF)
        val value = if (module != null && setting != null && !setting.startsWith("@")) module.value(setting) else null
        val suffix = when {
            setting == "@bind" -> bindings[module?.id]?.boundKeyLocalizedText?.string.orEmpty()
            value is Int && module?.id.isSprintTap() && setting in setOf("minDelay", "maxDelay", "cooldownMin", "cooldownMax") -> "$value ms"
            value is Int && module?.id.isSprintTap() && setting in setOf("minHoldTicks", "maxHoldTicks", "minSprintTicks") -> "$value ticks"
            value is Int && module?.id.isSprintTap() && setting == "chance" -> "$value%"
            value is Boolean -> ""
            value is Number && setting == "strength" && module?.id == "aim_assist" -> "%.0f%%".format(Locale.ROOT, value.toDouble())
            hasPicker -> ""
            value is Int && setting == "customColor" -> "#%08X".format(value)
            value is Number && module?.id == "reach" && setting?.endsWith("Distance") == true -> "${value.toFloat()} b"
            value is Int && setting != null && module?.isRgbSetting(setting) == true -> if (value == -1) "Natural" else "#%06X".format(value)
            value is Number -> if (value is Int) value.toString() else "%.2f".format(Locale.ROOT, value.toDouble())
            value is dev.cinder.visuals.IdentityCosmetics.Scope ->
                if (value == dev.cinder.visuals.IdentityCosmetics.Scope.AllPlayers) "All" else "Selected"
            value == dev.cinder.visuals.SkinChangerModule.Source.LocalPng -> "Local PNG"
            setting != null && module?.textField(setting) != null -> "Edit"
            value is Enum<*> -> if (module?.id == "aim_assist" && setting == "priority")
                label(value.name) else label(value.name.lowercase())
            value is String -> value
            row.title == "Animations" -> if (animations()) "On" else "Off"
            row.title == "Background effects" -> if (preferences.flag("background", true)) "On" else "Off"
            row.title == "Animation speed" -> "${animationSpeed()}×"
            row.title == "GUI scale" -> "%.2fx".format(Locale.ROOT, guiScale())
            else -> ""
        }
        val maxSuffix = maxOf(0, r.w / 2 - 5)
        val display = fit(suffix, maxSuffix)
        val suffixWidth = textWidth(display)
        val linearModule = linear && module != null && setting == null
        val inset = when {
            row.category != null -> if (linear && row.category != CinderCategory.CINDER) 10 else 14
            linearModule -> 10
            setting == null -> 4
            module?.allowsNaturalColor(setting) == true -> 14
            else -> 7
        }
        val labelWidth = r.w - inset - suffixWidth - (if (hasPicker || value is Boolean || linearModule) 23 else 5)
        row.category?.let { categoryIcon(context, it, r.x + 2, r.y + r.h / 2) }
        val color = if (on && setting == null) accent else if (setting == null && module != null) muted else light
        val labelY = r.y + (r.h - textRenderer.fontHeight) / 2
        if (setting == null) writeLabel(context, row.title, r.x + inset, labelY, color, labelWidth)
        else write(context, row.title, r.x + inset, labelY, color, labelWidth)
        if (r.contains(mouseX.toDouble(), mouseY.toDouble())) {
            val description = if (module != null && setting != null)
                dev.cinder.visuals.ModuleDescriptions.setting(module.id, setting) else null
            if (description != null) {
                val blocked = module?.id == "freecam" && setting in setOf("continueMovement", "keepWalking", "bodyFollowsKeys") &&
                    module.value("freezePlayer") == true
                clippedLabel = if (blocked) "Blocked by Freeze Player. Disable it to preserve movement." else description
            }
            else if (textWidth(row.title) > labelWidth) clippedLabel = row.title
        }
        if (display.isNotEmpty()) write(context, display, r.right - suffixWidth - 4, r.y + (r.h - 8) / 2, accent)
        val toggleOn = if (value is Boolean) value else if (linearModule) module?.enabled else null
        if (toggleOn != null) drawToggle(context, r, toggleOn)
        if (hasPicker && value is Int) {
            val y = r.y + (r.h - 10) / 2
            context.fill(r.right - 17, y, r.right - 5, y + 10, muted)
            context.fill(r.right - 16, y + 1, r.right - 6, y + 9, value or 0xFF000000.toInt())
        }
        if (value is Number && module != null && setting != null && setting != "customColor" && !hasPicker && !module.isRgbSetting(setting)) {
            val range = module.range(setting)
            val t = ((value.toDouble() - range.start) / (range.endInclusive - range.start)).coerceIn(0.0, 1.0)
            val left = r.x + 7
            val right = r.right - 5
            context.fill(left, r.bottom - 2, right, r.bottom - 1, CinderTheme.BORDER)
            context.fill(left, r.bottom - 2, left + ((right - left) * t).roundToInt(), r.bottom - 1, accent)
        }
    }

    private fun surface(context: DrawContext, r: Rect, color: Int) = context.rounded(r, color)

    private fun rowFill(context: DrawContext, r: Rect, color: Int) =
        if (linear) CinderGlass.round(context, r.x, r.y, r.w, r.h, 7, color) else context.rounded(r, color)

    private fun drawToggle(context: DrawContext, r: Rect, on: Boolean) {
        if (linear) {
            val x = r.right - 26
            val y = r.y + (r.h - 10) / 2
            CinderGlass.pill(context, x, y, 22, 10, if (on) CinderTheme.accent() else CinderTheme.BORDER)
            val knobX = x + if (on) 13 else 3
            context.fill(knobX, y + 2, knobX + 6, y + 8, if (on) CinderTheme.accentText() else CinderTheme.MUTED)
            return
        }
        val y = r.y + (r.h - 8) / 2
        val x = r.right - 20
        context.rounded(Rect(x, y, 16, 8), if (on) CinderTheme.accent() else CinderTheme.BORDER)
        val knobX = x + if (on) 10 else 2
        context.fill(knobX, y + 2, knobX + 4, y + 6, if (on) CinderTheme.accentText() else CinderTheme.MUTED)
    }

    private fun write(context: DrawContext, text: String, x: Int, y: Int, color: Int, max: Int = 1000) {
        val clipped = fit(text, max)
        context.drawText(textRenderer, clipped, x, y, color, false)
    }

    private fun textWidth(text: String) = textRenderer.getWidth(text)

    private fun writeLabel(context: DrawContext, text: String, x: Int, y: Int, color: Int, space: Int) {
        if (space <= 0) return
        val lines = textRenderer.wrapLines(Text.literal(text),space)
        val firstY = y - (lines.size-1)*textRenderer.fontHeight/2
        lines.forEachIndexed { index,line -> context.drawText(textRenderer,line,x,firstY+index*textRenderer.fontHeight,color,false) }
    }

    private fun fit(text: String, max: Int): String = when {
        max <= 0 -> ""
        else -> textRenderer.trimToWidth(text, max)
    }
    private fun button(context: DrawContext, r: Rect, label: String, x: Int, y: Int) {
        val hover = r.contains(x.toDouble(), y.toDouble())
        val bg = if (hover) CinderUiTokens.BG_HOVER else CinderUiTokens.BG_ELEVATED
        val rim = if (hover) CinderUiTokens.withAlpha(CinderUiTokens.accent(), 0xAA) else CinderUiTokens.BORDER
        if (linear) CinderGlass.card(context, r.x, r.y, r.w, r.h, 10, 0, rim, bg)
        else context.bordered(r, bg, rim, 6)
        val display = fit(label, r.w - 8)
        write(context, display, r.x + (r.w - textWidth(display)) / 2, r.y + (r.h - textRenderer.fontHeight) / 2, CinderUiTokens.TEXT_PRIMARY)
    }

    private fun tail(value: String, available: Int) =
        textRenderer.trimToWidth(value, available.coerceAtLeast(1), true)

    private fun overlay(context: DrawContext, label: String, subtitle: String, input: Boolean = false) {
        context.fill(0, 0, sw(), sh(), 0xA00D0B12.toInt())
        val w = minOf(sw() - 16, maxOf(214, textWidth(label) + 40, textWidth(subtitle) + 28))
        val h = if (input) 78 else 58
        val box = Rect((sw() - w) / 2, (sh() - h) / 2, w, h)
        context.cinderPanel(textRenderer, box, label)
        if (input) {
            CinderUiTokens.cut(context, box.x + 10, box.y + 25, w - 20, 21, CinderTheme.INSET)
            context.fill(box.x + 11, box.y + 45, box.right - 11, box.y + 46, CinderTheme.readable())
            write(context, tail(query + "_", w - 32), box.x + 16, box.y + 31, light, w - 32)
        }
        write(context, subtitle, box.x + 10, box.bottom - 21, muted, w - 20)
    }

    private fun dialogButton(confirm: Boolean) = Rect(sw() / 2 + if (confirm) 8 else -89, sh() / 2 + 5, 80, 17)

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        val gs = guiScale().toDouble()
        val x = click.x() / gs
        val y = click.y() / gs
        val right = click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT
        if (capture != null || color != null || entitiesEdit != null) return true
        reset?.let {
            if (!right && dialogButton(true).contains(x, y)) {
                it.resetSettings()
                save()
                reset = null
            } else if (!right && dialogButton(false).contains(x, y)) reset = null
            return true
        }
        if (!right && hudRect().contains(x, y)) {
            persist()
            client?.setScreen(CinderHudEditor(this, root, core.registry.get("mace_hud") as dev.cinder.visuals.MaceHudModule, save))
            return true
        }
        if (!right && configsRect().contains(x, y)) {
            openConfigs()
            return true
        }
        if (!right && themeRect().contains(x, y)) {
            persist()
            settingsEditorSize = width to height
            client?.setScreen(CinderThemeScreen(this) { rgb ->
                root.addProperty("themeColor", rgb)
                CinderTheme.commit(rgb)
                save()
            })
            return true
        }

        if (!right && pageCount > 1 && previousPageRect().contains(x,y)) { layoutPage = (layoutPage-1).coerceAtLeast(0); return true }
        if (!right && pageCount > 1 && nextPageRect().contains(x,y)) { layoutPage = (layoutPage+1).coerceAtMost(pageCount-1); return true }
        searching = searchRect().contains(x, y)
        if (searching) return true
        for (p in panels.asReversed()) {
            if (!shown(p)) continue
            val head = headerRect(p)
            val rows = rows(p)
            val body = body(p, rows.size)
            if(click.button()==GLFW.GLFW_MOUSE_BUTTON_LEFT && !p.collapsed && resizeRect(p).contains(x,y)){
                resizing=p
                active=null
                resizeOffset=y-resizeRect(p).y
                bringForward(p)
                return true
            }
            if (head.contains(x, y)) {
                if (right || x >= head.right - 16) {
                    p.collapsed = !p.collapsed
                    recoverPanels()
                }
                else beginDrag(p, x, y)
                return true
            }
            if (!Rect(head.x, head.bottom, head.w, body).contains(x, y)) continue
            val index = ((y - head.bottom + p.scroll.toInt()) / rowHeight).toInt()
            val row = rows.getOrNull(index) ?: return true
            val scrollInset = if (rows.size * rowHeight > body) 4 else 0
            if (scrollInset > 0 && x >= head.right - 5) return true
            val rect = Rect(head.x + 3, head.bottom + index * rowHeight - p.scroll.toInt(), head.w - 6 - scrollInset, rowHeight)
            activate(p, row, rect, x, right)
            return true
        }
        return super.mouseClicked(click, doubled)
    }

    private fun beginDrag(panel: Panel, x: Double, y: Double) {
        active = panel
        dragStart = Triple(panel.x,panel.y,panel.arrangedBody)
        grabX = x - panel.x
        grabY = y - displayedY(panel)
        bringForward(panel)
    }

    private fun bringForward(panel: Panel) {
        panels.remove(panel)
        panels.add(panel)
    }

    private fun activate(panel: Panel, row: Row, rect: Rect, x: Double, right: Boolean) {
        val module = row.module
        val key = row.key
        if (module == null) {
            val selected = panels.firstOrNull { it.name == row.title }
            if (selected != null) {
                selected.visible = !selected.visible
                if (selected.visible) bringForward(selected)
                recoverPanels()
                if (selected.visible) layoutPage = selected.page
            } else when (row.title) {
                "HUD editor" -> client?.setScreen(CinderHudEditor(this, root, core.registry.get("mace_hud") as dev.cinder.visuals.MaceHudModule, save))
                "Base Finding notifications" -> client?.setScreen(CinderNotificationScreen(this, save))
                "Friends" -> client?.setScreen(CinderFriendsScreen(this, core.friends, save))
                "Animations" -> preferences.addProperty("animations", !animations())
                "Background effects" -> preferences.addProperty("background", !preferences.flag("background", true))
                "Animation speed" -> preferences.addProperty("animationSpeed", if (animationSpeed() >= 2) 0.5 else animationSpeed() + 0.5)
                "GUI scale" -> {
                    val next = (guiScale() - 0.1).let { if (it < 0.5 - 0.001) 1.0 else (it * 10).roundToInt() / 10.0 }
                    preferences.addProperty("guiScale", next)
                    clampPanels()
                }
            }
            save()
            return
        }
        if (key?.startsWith("@activity:") == true) {
            val inspector = dev.cinder.basefinding.parity.compat.LegacyBridge.activityPresets()
            key.substringAfter(':').toIntOrNull()?.let { inspector.selectPreset(it) }
            return
        }
        if (key != null && module.textField(key) != null) {
            persist()
            settingsEditorSize = width to height
            client?.setScreen(CinderCosmeticTextScreen(this, module, key, fieldNames.getValue(module).getValue(key), save))
            return
        }
        if (key != null && module.espColorPicker(key)) {
            persist()
            settingsEditorSize = width to height
            client?.setScreen(CinderRgbScreen(this, module, key, fieldNames.getValue(module).getValue(key), save))
            return
        }
        if (key != null && (key == "customColor" || module.allowsNaturalColor(key))) {
            color = module to key
            val value = module.value(key) as Int
            query = if (module.isRgbSetting(key)) {
                if (value == -1) "" else "%06X".format(value)
            } else "#%08X".format(value)
            searching = true
            return
        }
        when (key) {
            null -> if (right) {
                persist()
                settingsEditorSize = width to height
                client?.setScreen(CinderModuleSettingsScreen(this,module,names.getValue(module),
                    fieldNames.getValue(module),bindings[module.id],save,animations(),animationSpeed()))
                return
            } else module.enabled = !module.enabled
            "@bind" -> capture = module
            "@reset" -> reset = module
            "entities" -> if (module.id == "aim_assist") {
                entitiesEdit = module
                query = module.value(key).toString()
                searching = true
            }
            else -> when (val value = module.value(key)) {
                is Boolean -> module.update(key, JsonPrimitive(!value))
                is Enum<*>, is String -> {
                    val modes = module.options(key)
                    val current = if (value is Enum<*>) value.name else value.toString()
                    module.update(key, JsonPrimitive(modes[Math.floorMod(modes.indexOf(current) + if (right) -1 else 1, modes.size)]))
                }
                is Number -> {
                    slider = row to rect
                    setSlider(row, rect, x)
                }
            }
        }
        if (slider == null) save()
    }

    private fun setSlider(row: Row, rect: Rect, x: Double) {
        val module = requireNotNull(row.module)
        val key = requireNotNull(row.key)
        val range = module.range(key)
        val t = ((x - rect.x - 7) / (rect.w - 12)).coerceIn(0.0, 1.0)
        val target = range.start + t * (range.endInclusive - range.start)
        val number: Number = when {
            module.id == "reach" && key.endsWith("Distance") -> (target * 4).roundToInt() / 4.0
            module.value(key) is Int -> target.roundToInt()
            module.id == "spider" && key == "climbSpeed" -> (target * 10).roundToInt() / 10.0
            module.id == "freecam" && key == "speed" -> (target * 10).roundToInt() / 10.0
            module.id == "freecam" && key == "verticalSpeed" -> (target * 20).roundToInt() / 20.0
            else -> (target * 100).roundToInt() / 100.0
        }
        module.update(key, JsonPrimitive(number))
    }

    override fun mouseDragged(click: Click, offsetX: Double, offsetY: Double): Boolean {
        val gs = guiScale().toDouble()
        val mx = click.x() / gs
        val my = click.y() / gs
        resizing?.let { resizePanel(it,my);return true }
        slider?.let {
            setSlider(it.first, it.second, mx)
            return true
        }
        val p = active ?: return super.mouseDragged(click, offsetX, offsetY)
        val oldX = p.x
        val oldY = p.y
        p.x = (mx - grabX).roundToInt()
        p.y = (my - grabY).roundToInt()
        clampPanels()
        if (!validPosition(p)) { p.x = oldX; p.y = oldY }
        if (normalPanels == null && (p.x != oldX || p.y != oldY)) {
            val preferred = preferredGeometry[p.category] ?: geometry(p)
            preferredGeometry[p.category] = preferred.copy(x=p.x,y=p.y,page=p.page)
        }
        return true
    }

    override fun mouseReleased(click: Click): Boolean {
        if (active != null || slider != null || resizing != null) {
            resizing = null
            active = null
            dragStart = null
            slider = null
            persist()
            return true
        }
        return super.mouseReleased(click)
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (capture != null || reset != null || color != null) return true
        val gs = guiScale().toDouble()
        val sx = x / gs
        val sy = y / gs
        for (p in panels.asReversed()) {
            if (!shown(p)) continue
            val head = headerRect(p)
            val count = rows(p).size
            val body = body(p, count)
            if (Rect(head.x, head.bottom, head.w, body).contains(sx, sy)) {
                p.scrollTarget = (p.scrollTarget - vertical * rowHeight * 2).coerceIn(0.0, maxOf(0, count * rowHeight - body).toDouble())
                return true
            }
        }
        return false
    }

    fun capturesKeyboard(): Boolean = searching || capture != null || reset != null || color != null || entitiesEdit != null

    override fun keyPressed(input: KeyInput): Boolean {
        val key = input.key()
        if (openBind != null && !capturesKeyboard() && openBind.matchesKey(input)) {
            close()
            return true
        }
        capture?.let {
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                bindings[it.id]?.setBoundKey(if (key == GLFW.GLFW_KEY_DELETE) InputUtil.UNKNOWN_KEY else InputUtil.fromKeyCode(input))
                KeyBinding.updateKeysByCode()
                client?.options?.write()
                save()
            }
            capture = null
            return true
        }
        if (reset != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) reset = null
            return true
        }
        if (entitiesEdit != null && key == GLFW.GLFW_KEY_ENTER) {
            if (requireNotNull(entitiesEdit).update("entities", JsonPrimitive(query))) {
                finishSearch()
                save()
            }
            return true
        }
        if (color != null && key == GLFW.GLFW_KEY_ENTER) {
            val (module, setting) = requireNotNull(color)
            val digits = query.removePrefix("#")
            val parsed = digits.toLongOrNull(16)
            val value = when {
                module.isRgbSetting(setting) && digits.isEmpty() -> -1
                module.isRgbSetting(setting) && (module.value(setting) as Int) >= 0 -> {
                    val colorSetting = dev.cinder.basefinding.setting.ColorSetting(
                        setting, "", dev.cinder.basefinding.render.Color.fromPacked(
                            (module.value(setting) as Int) or 0xFF000000.toInt()
                        )
                    )
                    val hex = query.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
                    if (hex.length in setOf(3, 6) && colorSetting.setHex(query))
                        colorSetting.get().packed() and 0xFFFFFF
                    else null
                }
                module.isRgbSetting(setting) && digits.length == 6 -> parsed?.toInt()
                !module.isRgbSetting(setting) && parsed != null && digits.length in setOf(6, 8) ->
                    (if (digits.length == 6) parsed or 0xFF000000L else parsed).toInt()
                else -> null
            }
            if (value != null && module.update(setting, JsonPrimitive(value))) {
                finishSearch()
                save()
            }
            return true
        }
        if (searching && key == GLFW.GLFW_KEY_A && input.modifiers() and GLFW.GLFW_MOD_CONTROL != 0) {
            query = ""
            filter()
            return true
        }
        when (key) {
            GLFW.GLFW_KEY_F6 -> {
                if (searching || normalPanels != null) finishSearch()
                arrangePanels()
                persist()
            }
            GLFW.GLFW_KEY_F7 -> searching = true
            GLFW.GLFW_KEY_ESCAPE -> if (searching || normalPanels != null) finishSearch() else close()
            GLFW.GLFW_KEY_BACKSPACE -> if (searching) { if (query.isNotEmpty()) query = query.substring(0, query.offsetByCodePoints(query.length, -1)); filter() } else return super.keyPressed(input)
            else -> return super.keyPressed(input)
        }
        return true
    }

    override fun charTyped(input: CharInput): Boolean {
        if (!searching || capture != null || reset != null) return false
        val codepoint = input.codepoint()
        if (!Character.isISOControl(codepoint) && query.length < (if (entitiesEdit != null) 240 else if (color == null) 60 else 9)) {
            query += String(Character.toChars(codepoint))
            filter()
        }
        return true
    }

    private fun finishSearch() {
        searching = false
        color = null
        entitiesEdit = null
        query = ""
        filter()
    }

    private fun restoreSearchLayout() {
        val original = normalPanels ?: return
        panels.clear()
        panels.addAll(original)
        normalPanels = null
        layoutPage = normalPage
        filtered = orderedModules
        recoverPanels()
    }

    private fun filter() {
        if (color != null || entitiesEdit != null) return
        val term = query.trim()
        if (term.isEmpty()) {
            restoreSearchLayout()
            return
        }
        if (normalPanels == null) {
            normalPanels = panels.toList()
            normalPage = layoutPage
        }
        filtered = orderedModules.filter {
            names.getValue(it).contains(term, true) || it.category.title.contains(term, true) ||
                it.category.panelKey.contains(term, true)
        }
        // Keystrokes must not open, move or persist the user's hidden categories.
        panels.clear()
        for (category in filtered.map { it.category }.distinct()) {
            panels.add(Panel(category, margin, minimumY, preferredWidth(category), 286, true, false))
        }
        layoutPage = 0
        arrangePanels()
    }

    private fun openConfigs() {
        persist()
        client?.setScreen(CinderConfigsScreen(profiles, animations(), animationSpeed()) {
            client?.setScreen(CinderClickGui(parent, core, bindings, save, profiles, openBind))
        })
    }

    override fun close() {
        persist()
        client?.setScreen(parent)
    }

    override fun shouldPause() = false

    companion object {
        private val versionLabel = FabricLoader.getInstance().getModContainer("cinder")
            .map { it.metadata.name }.orElse("Cinder 1.5.4")
        private val camelCase = Regex("([a-z])([A-Z])")
        private val defaultVisible = setOf(CinderCategory.COMBAT, CinderCategory.VISUALS, CinderCategory.BLATANT)
        private val acronyms = setOf("esp", "hud", "fps", "gui", "rgb", "png", "tnt", "npc", "id")
        private fun label(key: String) = camelCase.replace(key, "$1 $2").replace('_', ' ')
            .split(' ').joinToString(" ") { if (it.lowercase(Locale.ROOT) in acronyms) it.uppercase(Locale.ROOT) else it }
            .replaceFirstChar { it.uppercase() }
    }
}
