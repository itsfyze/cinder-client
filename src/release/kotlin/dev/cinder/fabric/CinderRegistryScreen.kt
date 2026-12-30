package dev.cinder.fabric

import com.google.gson.JsonPrimitive
import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.block.Block
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gl.RenderPipelines
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.entity.EntityType
import net.minecraft.entity.SpawnGroup
import net.minecraft.entity.SpawnReason
import net.minecraft.entity.mob.Angerable
import net.minecraft.entity.mob.MobEntity
import net.minecraft.item.ItemStack
import net.minecraft.item.SpawnEggItem
import net.minecraft.registry.Registries
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import kotlin.math.ceil

internal enum class RegistrySelection { BLOCK, ENTITY, PALETTE }

internal fun ModuleSettings.registrySelection(key: String): RegistrySelection? = when {
    id == "aim_assist" && key == "entities" -> RegistrySelection.ENTITY
    textField(key) == dev.cinder.visuals.IdentityCosmetics.Field.BLOCK_IDS -> RegistrySelection.BLOCK
    textField(key) == dev.cinder.visuals.IdentityCosmetics.Field.BLOCK_COLORS -> RegistrySelection.PALETTE
    else -> null
}

internal class CinderRegistryScreen(
    private val parent: Screen, private val module: ModuleSettings, private val setting: String,
    private val kind: RegistrySelection, label: String, private val save: () -> Unit
) : Screen(Text.literal(label)), dev.cinder.fabric.ui.CinderOverlay {
    private data class Entry(val id: String, val name: String, val group: String,
                             val icon: ItemStack = ItemStack.EMPTY, val block: Block? = null)
    private val selected = linkedMapOf<String, String>()
    private var entries: List<Entry> = emptyList()
    private var visible: List<Entry> = emptyList()
    private var term = ""
    private var group = "All"
    private var groups = listOf("All")
    private var onlySelected = false
    private var target = 0.0
    private var scroll = 0.0
    private var lastFrame = System.nanoTime()
    private var left = 0
    private var panelWidth = 0
    private var top = 0
    private var bottom = 0
    private val rowHeight = 28
    private lateinit var search: TextFieldWidget
    private lateinit var selectedButton: ButtonWidget
    private lateinit var categoryButton: ButtonWidget
    private var error = ""
    private var built = false
    private var registeredCount = 0
    private val palette get() = kind == RegistrySelection.PALETTE

    init {
        module.value(setting).toString().split(',').map(String::trim).filter(String::isNotEmpty).forEach { raw ->
            val key = if (palette) raw.substringBefore('=') else raw
            val id = Identifier.tryParse(key)?.toString() ?: key
            selected[id] = if (palette) raw.substringAfter('=', "#FFFFFF") else ""
        }
    }

    private fun entityCategory(type: EntityType<*>, egg: SpawnEggItem?): String {
        if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) return "Boss"
        // Probe classification only. No entity is added to the world or ticked.
        val world = MinecraftClient.getInstance().world
        val probe = if (world != null && (egg != null || type.spawnGroup == SpawnGroup.MISC))
            runCatching { type.create(world, SpawnReason.COMMAND) }.getOrNull() else null
        if (probe is Angerable) return "Neutral"
        return when (type.spawnGroup) {
            SpawnGroup.MONSTER -> "Hostile"
            SpawnGroup.CREATURE -> "Passive"
            SpawnGroup.AMBIENT -> "Ambient"
            SpawnGroup.AXOLOTLS, SpawnGroup.UNDERGROUND_WATER_CREATURE,
            SpawnGroup.WATER_CREATURE, SpawnGroup.WATER_AMBIENT -> "Aquatic"
            else -> if (probe is MobEntity || egg != null) "Neutral" else "Other entities"
        }
    }

    private fun buildEntries() {
        if (built) return
        built = true
        val list = if (kind == RegistrySelection.ENTITY) Registries.ENTITY_TYPE.map { type ->
            val egg = SpawnEggItem.forEntity(type)
            Entry(Registries.ENTITY_TYPE.getId(type).toString(), type.name.string,
                entityCategory(type, egg), egg?.defaultStack ?: ItemStack.EMPTY)
        } else Registries.BLOCK.map { block ->
            Entry(Registries.BLOCK.getId(block).toString(), block.name.string, "Blocks",
                block.asItem().defaultStack, block)
        }
        registeredCount = list.size
        val known = list.mapTo(hashSetOf()) { it.id }
        entries = (list + selected.keys.filterNot { it in known }.map {
            Entry(it, it, "Unavailable")
        }).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { e: Entry -> e.name }.thenBy { it.id })
        groups = listOf("All") + entries.map { it.group }.distinct().sorted()
    }

    override fun init() {
        buildEntries()
        panelWidth = minOf(560, width - 16).coerceAtLeast(1)
        left = (width - panelWidth) / 2
        val compact = panelWidth < 330
        top = if (compact) 101 else 80
        bottom = (height - 33).coerceAtLeast(top + 1)
        val searchWidth = panelWidth - 16
        search = addDrawableChild(TextFieldWidget(textRenderer, left + 8, 26, searchWidth, 20, Text.literal("Search")))
        search.setMaxLength(120)
        search.text = term
        search.setSuggestion(if (term.isEmpty()) "Search name or registry ID..." else "")
        search.setChangedListener { term = it; search.setSuggestion(if (it.isEmpty()) "Search name or registry ID..." else ""); refresh(true) }
        val gap = 3
        val columns = if (compact) 2 else 4
        val bw = (panelWidth - 16 - gap * (columns-1)) / columns
        fun button(index: Int, name: String, action: () -> Unit): ButtonWidget =
            addDrawableChild(cinderButton(textRenderer, Text.literal(name), left + 8 + index % columns * (bw + gap), 51 + index / columns * 22, bw, 20) { action() })
        button(0, "Select all") { entries.filter { it.group != "Unavailable" }.forEach { selected.putIfAbsent(it.id, defaultColor()) }; refresh(false) }
        button(1, "Clear all") { selected.clear(); refresh(false) }
        selectedButton = button(2, if (onlySelected) "Selected" else "Show all") {
            onlySelected = !onlySelected
            selectedButton.message = Text.literal(if (onlySelected) "Selected" else "Show all")
            refresh(true)
        }
        categoryButton = button(3, group) {
            group = groups[(groups.indexOf(group) + 1) % groups.size]
            categoryButton.message = Text.literal(group)
            refresh(true)
        }
        val half = (panelWidth - 20) / 2
        addDrawableChild(cinderButton(textRenderer, Text.literal("Apply"), left + 8, height - 26, half, 20, primary = true) { apply() })
        addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), left + 12 + half, height - 26, half, 20) { close() })
        refresh(false)
        setInitialFocus(search)
    }

    private fun defaultColor(): String = if (palette) "#FFFFFF" else ""
    private fun refresh(reset: Boolean) {
        visible = entries.filter {
            (!onlySelected || selected.containsKey(it.id)) && (group == "All" || it.group == group) &&
                (it.name.contains(term.trim(), true) || it.id.contains(term.trim(), true))
        }
        if (reset) { target = 0.0; scroll = 0.0 }
        target = target.coerceIn(0.0, maxScroll())
        scroll = scroll.coerceIn(0.0, maxScroll())
        error = ""
    }
    private fun maxScroll() = maxOf(0, visible.size * rowHeight - (bottom - top)).toDouble()

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val now = System.nanoTime()
        scroll += (target - scroll) * (1 - kotlin.math.exp(-24.0 * ((now - lastFrame) / 1e9).coerceIn(0.0, .05)))
        lastFrame = now
        context.fill(0, 0, width, height, 0xD0101018.toInt())
        val count = selected.size.toString() + " selected / " + registeredCount
        val countWidth = textRenderer.getWidth(count)
        context.cinderPanel(textRenderer, Rect(left, 4, panelWidth, height - 8), title.string, countWidth + 5)
        context.drawText(textRenderer, count, left + panelWidth - 8 - countWidth, 11, CinderTheme.readable(), false)
        context.enableScissor(left + 6, top, left + panelWidth - 6, bottom)
        var hovered: Entry? = null
        try {
            val first = (scroll / rowHeight).toInt()
            val end = minOf(visible.size, ceil((scroll + bottom - top) / rowHeight).toInt())
            for (i in first until end) {
                val e = visible[i]
                val y = top + i * rowHeight - scroll.toInt()
                val r = Rect(left + 8, y + 1, panelWidth - 20, rowHeight - 2)
                val on = selected.containsKey(e.id)
                val hover = r.contains(mouseX.toDouble(), mouseY.toDouble()) && mouseY in top until bottom
                if (hover) hovered = e
                context.rounded(r, if (on) CinderTheme.selection() else if (hover) 0x30FFFFFF else CinderTheme.INSET)
                if (on) context.fill(r.x, r.y + 4, r.x + 2, r.bottom - 4, CinderTheme.readable())
                if (!e.icon.isEmpty) context.drawItem(e.icon, r.x + 5, r.y + 5)
                else if (e.block != null) {
                    val sprite = MinecraftClient.getInstance().blockRenderManager.getModel(e.block.defaultState).particleSprite()
                    context.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, sprite, r.x + 5, r.y + 5, 16, 16)
                } else context.drawText(textRenderer, if (e.group == "Unavailable") "?" else "E", r.x + 10, r.y + 9, CinderTheme.MUTED, false)
                val reserve = if (palette && on) 54 else 22
                context.drawText(textRenderer, textRenderer.trimToWidth(e.name, r.w - 28 - reserve), r.x + 28, r.y + 4, CinderTheme.TEXT, false)
                context.drawText(textRenderer, textRenderer.trimToWidth(e.id, r.w - 28 - reserve), r.x + 28, r.y + 15, CinderTheme.MUTED, false)
                if (palette && on) {
                    val rgb = selected[e.id]?.removePrefix("#")?.toIntOrNull(16) ?: 0xFFFFFF
                    context.fill(r.right - 49, r.y + 5, r.right - 33, r.bottom - 5, rgb or 0xFF000000.toInt())
                    context.drawText(textRenderer, "Edit", r.right - 29, r.y + 9, CinderTheme.TEXT, false)
                } else {
                    val chip = Rect(r.right - 19, r.y + (r.h - 10)/2, 10, 10)
                    context.bordered(chip, if (on) CinderTheme.accent() else CinderTheme.BG_PRIMARY,
                        if (on || hover) CinderTheme.readable() else 0xFF605B6A.toInt(), 2)
                    if (on) {
                        val ink = CinderTheme.accentText()
                        for (n in 0..2) context.fill(chip.x + 2 + n, chip.y + 4 + n, chip.x + 3 + n, chip.y + 6 + n, ink)
                        for (n in 0..3) context.fill(chip.x + 4 + n, chip.y + 6 - n, chip.x + 5 + n, chip.y + 8 - n, ink)
                    }
                }
            }
        } finally { context.disableScissor() }
        if (visible.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, "No matching entries", width / 2, top + 8, CinderTheme.MUTED)
        if (maxScroll() > 0) {
            val h = bottom - top
            val thumb = (h * h / (visible.size * rowHeight)).coerceIn(8.coerceAtMost(h), h)
            val y = top + ((h - thumb) * scroll / maxScroll()).toInt()
            context.fill(left + panelWidth - 8, y, left + panelWidth - 5, y + thumb, CinderTheme.readable())
        }
        if (error.isNotEmpty()) context.drawText(textRenderer, error, left + 8, bottom - 10, 0xFFFFA0A0.toInt(), false)
        super.render(context, mouseX, mouseY, delta)
        hovered?.let { context.drawTooltip(textRenderer, listOf(Text.literal(it.name), Text.literal(it.id), Text.literal(it.group)), mouseX, mouseY) }
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        if (super.mouseClicked(click, doubled)) return true
        val x = click.x(); val y = click.y()
        if (x < left + 8 || x >= left + panelWidth - 12 || y < top || y >= bottom) return false
        val index = ((y - top + scroll.toInt()) / rowHeight).toInt()
        val e = visible.getOrNull(index) ?: return false
        val rowY = top + index * rowHeight - scroll.toInt()
        if (y < rowY + 1 || y >= rowY + rowHeight - 1) return false
        if (palette && selected.containsKey(e.id) && (click.button() == 1 || x > left + panelWidth - 66)) {
            MinecraftClient.getInstance().setScreen(CinderValueScreen(this, Text.literal(e.name), selected.getValue(e.id), 7,
                "Enter a 6-digit RGB hex color.") { value ->
                val hex = value.trim().removePrefix("#")
                if (!hex.matches(Regex("[0-9a-fA-F]{6}"))) false
                else { selected[e.id] = "#" + hex.uppercase(); true }
            })
        } else {
            if (selected.containsKey(e.id)) selected.remove(e.id) else selected[e.id] = defaultColor()
            refresh(false)
        }
        return true
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (y >= top && y < bottom) {
            target = (target - vertical * rowHeight * 3).coerceIn(0.0, maxScroll())
            return true
        }
        return super.mouseScrolled(x, y, horizontal, vertical)
    }

    private fun apply() {
        val csv = selected.entries.joinToString(",") { if (palette) it.key + "=" + it.value else it.key }
        if (module.update(setting, JsonPrimitive(csv))) {
            if(module.id=="aim_assist" && setting=="entities") module.update("mobSelection",JsonPrimitive("SELECTED_TYPES"))
            save(); close()
        }
        else error = "Selection exceeds the supported format or size."
    }
    override fun close() { MinecraftClient.getInstance().setScreen(parent) }
    override fun shouldPause() = false
}
