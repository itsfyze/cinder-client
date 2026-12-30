package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.client.input.KeyInput
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW
import org.slf4j.LoggerFactory
import kotlin.math.abs
import kotlin.math.roundToInt

internal class CinderConfigsScreen(
    private val profiles: CinderProfiles,
    private val animate: Boolean,
    private val animationSpeed: Double,
    private val back: () -> Unit
) : Screen(Text.literal("Cinder Config Manager")), dev.cinder.fabric.ui.CinderOverlay {
    private lateinit var search: TextFieldWidget
    private lateinit var order: ButtonWidget
    private var recent = true
    private var allItems = emptyList<CinderProfiles.Profile>()
    private val dateFormat = java.time.format.DateTimeFormatter.ofPattern("MMM d, yy")
        .withZone(java.time.ZoneId.systemDefault())
    private val dates = mutableMapOf<Long, String>()
    private lateinit var nameField: TextFieldWidget
    private val needsProfile = mutableListOf<ButtonWidget>()
    private val needsName = mutableListOf<ButtonWidget>()
    private var items = emptyList<CinderProfiles.Profile>()
    private var selected: String? = null
    private var scroll = 0.0
    private var scrollTarget = 0.0
    private var message = ""
    private var error = false
    private var openedAt = System.nanoTime()
    private var lastFrame = openedAt
    private var closingAt = 0L
    private var offeredWarning: String? = null
    private val selectedProfile get() = items.firstOrNull { it.id == selected }
    private val activeProfile get() = allItems.firstOrNull { it.id == profiles.activeId }
    private val accent get() = CinderTheme.readable()
    private val inset get() = CinderTheme.INSET
    private val line get() = CinderTheme.BORDER
    private val primary get() = CinderTheme.TEXT
    private val muted get() = CinderTheme.MUTED
    private val boxW get() = minOf(620, width - 16)
    private val boxH get() = minOf(376, height - 12)
    private val left get() = (width - boxW) / 2
    private val top get() = (height - boxH) / 2
    private val right get() = left + boxW
    private val bottom get() = top + boxH
    private val listX get() = left + 10
    private val listW get() = (boxW - 28) * 43 / 100
    private val detailsX get() = listX + listW + 8
    private val detailsW get() = right - 10 - detailsX
    private val listY get() = top + 93
    private val shareY get() = bottom - 53
    private val listEnd get() = shareY - 7
    private val rowHeight = 46
    private val maxScroll get() = (items.size * rowHeight - (listEnd - listY)).coerceAtLeast(0).toDouble()
    private val nameText get() = nameField.text.trim()

    private val tooSmall get() = width < 300 || height < 236

    override fun init() {
        if (tooSmall) {
            addDrawableChild(cinderButton(textRenderer, Text.literal("Back"), 0, (height - 20).coerceAtLeast(0), width.coerceAtLeast(1), minOf(20, height.coerceAtLeast(1))) { back() })
            return
        }

        super.init()
        val draft = if (::nameField.isInitialized) nameField.text else ""
        val query = if (::search.isInitialized) search.text else ""
        search = configField(textRenderer, listX + 4, top + 44, listW - 8, "Search configurations").apply {
            setMaxLength(48)
            text = query
        }
        addDrawableChild(search)
        order = button(if (recent) "Recent first" else "Name A–Z", listX + 4, top + 67, listW - 8) {
            recent = !recent
            order.message = Text.literal(if (recent) "Recent first" else "Name A–Z")
            filter()
        }
        search.setChangedListener { filter() }
        needsProfile.clear()
        needsName.clear()
        nameField = configField(textRenderer, detailsX + 7, top + 78, detailsW - 14, "Configuration name").apply {
            setMaxLength(48)
            text = draft
            setChangedListener { updateButtons() }
        }
        addDrawableChild(nameField)

        val innerX = detailsX + 7
        val innerW = detailsW - 14
        val first = (innerW - 4) / 2
        val secondX = innerX + first + 4
        val second = innerW - first - 4
        fun pair(y: Int, leftLabel: String, leftAction: () -> Unit, rightLabel: String, rightAction: () -> Unit) {
            needsProfile.add(button(leftLabel, innerX, y, first, action = leftAction))
            needsProfile.add(button(rightLabel, secondX, y, second, action = rightAction))
        }
        needsName.add(button("Create config", innerX, top + 102, first, action = ::create))
        val rename = button("Rename", secondX, top + 102, second, action = ::rename)
        needsName.add(rename)
        needsProfile.add(rename)
        needsProfile.add(button("Apply", innerX, top + 124, first, action = ::load))
        button("Save config", secondX, top + 124, second, action = ::save)
        pair(top + 146, "Duplicate", ::duplicate, "Delete", ::delete)

        val shareWidth = (boxW - 28) / 3
        needsProfile.add(button("Export config", listX, shareY + 11, shareWidth, action = ::export))
        button("Import config", listX + shareWidth + 4, shareY + 11, shareWidth, action = ::openImport)
        button("Reset setup", listX + (shareWidth + 4) * 2, shareY + 11,
            right - 10 - (listX + (shareWidth + 4) * 2), action = ::reset)
        button("Back", right - 52, top + 5, 42, action = ::close)
        refresh()
        revealSelection()
    }

    private fun button(label: String, x: Int, y: Int, w: Int, action: () -> Unit): ButtonWidget =
        addDrawableChild(configAction(textRenderer, label, x, y, w, primary = label == "Apply", action = action))

    private fun refresh() {
        dates.clear()
        allItems = try {
            profiles.list()
        } catch (failure: Exception) {
            reportFailure(failure)
            emptyList()
        }
        filter(keepScroll = true)
        val warning = profiles.warning
        if (warning != null && offeredWarning != warning) {
            offeredWarning = warning
            status(warning, true)
        }
    }

    private fun filter(keepScroll: Boolean = false) {
        val filtered = allItems.filter { it.name.contains(search.text.trim(), ignoreCase = true) }
        items = if (recent) filtered.sortedByDescending { it.updated } else filtered
        selected = selected?.takeIf { id -> items.any { it.id == id } }
            ?: activeProfile?.id?.takeIf { id -> items.any { it.id == id } } ?: items.firstOrNull()?.id
        if (!keepScroll) { scroll = 0.0; scrollTarget = 0.0 }
        scroll = scroll.coerceIn(0.0, maxScroll)
        scrollTarget = scrollTarget.coerceIn(0.0, maxScroll)
        updateButtons()

    }

    private fun updateButtons() {
        val hasSelection = selected != null
        for (button in needsProfile) button.active = hasSelection
        for (button in needsName) button.active = nameText.isNotBlank() && (button !in needsProfile || hasSelection)
    }

    private fun status(value: String, failed: Boolean = false) {
        message = value
        error = failed
    }

    private fun reportFailure(failure: Exception) {
        if (failure !is IllegalArgumentException) LoggerFactory.getLogger("Cinder").warn("Config Manager operation failed", failure)
        status(when (failure) {
            is java.nio.file.AccessDeniedException -> "Cinder could not write to the config folder"
            is java.nio.file.AtomicMoveNotSupportedException -> "The config folder does not support atomic saves"
            is java.io.IOException -> "Could not read or write the Cinder config files"
            else -> failure.message ?: "Config operation failed"
        }, true)
    }

    private fun run(action: () -> Unit) {
        try {
            action()
        } catch (failure: Exception) {
            reportFailure(failure)
        }
        refresh()
        revealSelection()
    }

    private fun selectedId() = requireNotNull(selected) { "Select a configuration first" }

    private fun create() = run {
        val created = profiles.create(nameText)
        selected = created.id
        nameField.text = ""
        status("Created and activated ${created.name}")
    }

    private fun save() = run {
        val saved = profiles.saveCurrent()
        status(if (saved == null) "Saved current settings" else "Saved ${saved.name}")
    }

    private fun load() = run {
        val loaded = profiles.load(selectedId())
        status("Loaded ${loaded.name}")
    }

    private fun rename() = run {
        val renamed = profiles.rename(selectedId(), nameText)
        nameField.text = ""
        status("Renamed to ${renamed.name}")
    }

    private fun duplicate() = run {
        val duplicate = profiles.duplicate(selectedId())
        selected = duplicate.id
        status("Created ${duplicate.name}")
    }

    private fun confirm(title: String, detail: String, action: String, callback: () -> Unit) {
        val minecraft = requireNotNull(client)
        minecraft.setScreen(CinderConfirmation(title, detail, action) { accepted ->
            minecraft.setScreen(this)
            if (accepted) run(callback)
        })
    }

    private fun delete() {
        val profile = selectedProfile ?: return
        confirm("Delete ${profile.name}?", "Your current settings stay in place.", "Delete") {
            profiles.delete(profile.id)
            status("Deleted ${profile.name}")
        }
    }

    private fun reset() {
        confirm("Reset the current setup?", "Restore Cinder defaults for modules, keybinds, layouts and friends. This also updates the active profile.", "Reset") {
            profiles.reset()
            status("Restored Cinder defaults")
        }
    }

    private fun export() = run {
        val code = profiles.export(selectedId())
        requireNotNull(client).keyboard.clipboard = code
        status("Copied ${code.length} characters to the clipboard")
    }

    private fun openImport() {
        client?.setScreen(CinderImportScreen(this, profiles) { imported ->
            selected = imported.id
            status("Imported and loaded ${imported.name}")
        })
    }

    private fun styled(value: String): Text = Text.literal(value)

    private fun fitted(value: String, maxWidth: Int): String {
        val text = styled(value)
        if (textRenderer.getWidth(text) <= maxWidth) return value
        val room = (maxWidth - textRenderer.getWidth(styled("…"))).coerceAtLeast(0)
        return textRenderer.trimToWidth(text, room).string + "…"
    }

    private fun revealSelection() {
        val index = items.indexOfFirst { it.id == selected }
        if (index < 0) return
        val row = index * rowHeight
        val viewport = listEnd - listY
        val maximum = row.toDouble()
        val minimum = (row + rowHeight - viewport).coerceAtLeast(0).toDouble().coerceAtMost(maximum)
        scrollTarget = scrollTarget.coerceIn(minimum, maximum).coerceIn(0.0, maxScroll)
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        if (tooSmall) {
            context.fill(0, 0, width, height, 0xD0101013.toInt())
            val hint = textRenderer.trimToWidth("Enlarge window or reduce GUI scale", (width - 8).coerceAtLeast(1))
            if (height >= 40) context.drawTextWithShadow(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, 0xFFFFFFFF.toInt())
            super.render(context, mouseX, mouseY, delta)
            return
        }

        val now = System.nanoTime()
        val frameSeconds = ((now - lastFrame) / 1e9).coerceIn(0.0, 0.1)
        lastFrame = now
        scroll = if (animate && abs(scroll - scrollTarget) > 0.5)
            scroll + (scrollTarget - scroll) * (1 - kotlin.math.exp(-25 * frameSeconds)) else scrollTarget
        val duration = 145_000_000.0 / animationSpeed
        val phase = if (!animate) 1.0 else if (closingAt != 0L)
            1 - ((now - closingAt) / duration).coerceIn(0.0, 1.0)
        else ((now - openedAt) / duration).coerceIn(0.0, 1.0)
        val transition = 1 - (1 - phase) * (1 - phase)
        context.fill(0, 0, width, height, ((205 * transition).toInt() shl 24) or 0x0D0B10)
        drawPanel(context, mouseX, mouseY)
        super.render(context, mouseX, mouseY, delta)
        if (transition < 1) context.fill(left, top, right, bottom, ((135 * (1 - transition)).toInt() shl 24) or 0x100D14)
    }

    private fun drawPanel(context: DrawContext, mouseX: Int, mouseY: Int) {
        context.cinderPanel(textRenderer, Rect(left, top, boxW, boxH), "Config Manager", 54)
        val active = activeProfile?.let { "Active · ${it.name} · Autosave on" } ?: "No active profile"
        draw(context, active, listX, top + 26, boxW - 78, accent)
        context.fill(listX, top + 42, listX + listW, listEnd, inset)
        context.fill(detailsX, top + 42, detailsX + detailsW, listEnd, inset)
        
        val entry = selectedProfile
        draw(context, entry?.name ?: "New profile", detailsX + 7, top + 47, detailsW - 14, primary)
        draw(context, when {
            entry == null -> "Name your setup below"
            entry.id == profiles.activeId -> "Active profile"
            else -> "Saved profile"
        }, detailsX + 7, top + 61, detailsW - 14, muted)
        if (entry != null) {
            if (top + 185 < listEnd) draw(context, "${entry.enabledCount} enabled · ${date(entry)}", detailsX + 7, top + 174, detailsW - 14, muted)
            if (entry.description.isNotBlank() && top + 203 < listEnd) draw(context, entry.description, detailsX + 7, top + 190, detailsW - 14, primary)
        }
        drawList(context, mouseX, mouseY)
        draw(context, "Share codes include your Cinder friends list.", listX, shareY, boxW - 20, muted)
        if (message.isNotEmpty()) {
            val lines = textRenderer.wrapLines(styled(message), boxW - 20)
            for ((index, entryLine) in lines.take(2).withIndex()) {
                context.drawTextWithShadow(textRenderer, entryLine, listX, shareY + 33 + index * 10,
                    if (error) 0xFFFFA8A8.toInt() else 0xFFBAE9C5.toInt())
            }
        }
    }

    private fun draw(context: DrawContext, value: String, x: Int, y: Int, maxWidth: Int, color: Int) {
        context.drawText(textRenderer, styled(fitted(value, maxWidth)), x, y, color, true)
    }

    private fun date(profile: CinderProfiles.Profile) =
        dates.getOrPut(profile.updated) { dateFormat.format(java.time.Instant.ofEpochMilli(profile.updated)) }

    private fun drawList(context: DrawContext, mouseX: Int, mouseY: Int) {
        context.enableScissor(listX, listY, listX + listW, listEnd)
        try {
            val offset = scroll.roundToInt()
            val first = offset / rowHeight
            val last = ((offset + listEnd - listY) / rowHeight).coerceAtMost(items.lastIndex)
            for (index in first..last) {
                val profile = items[index]
                val y = listY + index * rowHeight - offset
                val chosen = profile.id == selected
                val hovered = mouseX in listX until listX + listW && mouseY in maxOf(y, listY) until minOf(y + rowHeight, listEnd)
                val active = profile.id == profiles.activeId
                context.rounded(Rect(listX + 4, y + 1, listW - 11, rowHeight - 4),
                    if (chosen || hovered) CinderTheme.selection() else CinderTheme.PANEL)
                if (chosen) context.fill(listX + 5, y + 8, listX + 7, y + 35, accent)
                context.rounded(Rect(listX + 11, y + 10, 14, 14), profile.accent or 0xFF000000.toInt())
                draw(context, profile.name, listX + 32, y + 8, listW - if (active) 84 else 44, primary)
                if (active) draw(context, "Active", listX + listW - 49, y + 8, 39, accent)
                draw(context, "${profile.enabledCount} enabled · ${date(profile)}",
                    listX + 32, y + 23, listW - 44, if (active) accent else muted)
            }
            if (items.isEmpty()) draw(context, if (search.text.isBlank()) "No saved profiles" else "No results", listX + 7, listY + 9, listW - 14, muted)
        } finally {
            context.disableScissor()
        }
        if (maxScroll > 0) {
            val view = listEnd - listY
            val thumb = maxOf(8, view * view / (items.size * rowHeight))
            val y = listY + ((view - thumb) * scroll / maxScroll).roundToInt()
            context.fill(listX + listW - 3, y, listX + listW - 1, y + thumb, accent)
        }
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        if (tooSmall) return super.mouseClicked(click, doubled)

        if (closingAt != 0L) return true
        if (click.button() == 0 && click.x() >= listX && click.x() < listX + listW &&
            click.y() >= listY && click.y() < listEnd) {
            val index = ((click.y() - listY + scroll.roundToInt()) / rowHeight).toInt()
            val item = items.getOrNull(index) ?: return false
            selected = item.id
            focused = null
            updateButtons()
            return true
        }
        return super.mouseClicked(click, doubled)
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (tooSmall) return super.mouseScrolled(x, y, horizontal, vertical)

        if (closingAt == 0L && x >= listX && x < listX + listW && y >= listY && y < listEnd) {
            scrollTarget = (scrollTarget - vertical * rowHeight).coerceIn(0.0, maxScroll)
            if (!animate) scroll = scrollTarget
            return true
        }
        return super.mouseScrolled(x, y, horizontal, vertical)
    }

    override fun keyPressed(input: KeyInput): Boolean {
        if (tooSmall) return super.keyPressed(input)

        if (closingAt != 0L) return true
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close()
            return true
        }
        if (focused !== nameField && focused !== search && items.isNotEmpty() && input.key() in setOf(GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN)) {
            val current = items.indexOfFirst { it.id == selected }
            val step = if (input.key() == GLFW.GLFW_KEY_UP) -1 else 1
            selected = items[(current + step).coerceIn(items.indices)].id
            updateButtons()
            revealSelection()
            return true
        }
        return super.keyPressed(input)
    }

    override fun tick() {
        if (closingAt != 0L && System.nanoTime() - closingAt >= 145_000_000.0 / animationSpeed) back()
    }

    override fun close() {
        if (!animate) back()
        else if (closingAt == 0L) closingAt = System.nanoTime()
    }

    override fun shouldPause() = false

}

private class CinderConfirmation(
    heading: String, private val detail: String, private val action: String,
    private val answer: (Boolean) -> Unit
) : Screen(Text.literal(heading)), dev.cinder.fabric.ui.CinderOverlay {
    private lateinit var box: Rect
    private var lines = emptyList<net.minecraft.text.OrderedText>()
    private var answered = false

    override fun init() {
        val w = minOf(318, width - 16)
        val question = if (textRenderer.getWidth(title) > w - 34) title.string + "\n" + detail else detail
        lines = textRenderer.wrapLines(Text.literal(question), w - 24)
        val h = 67 + 12 * lines.size
        box = Rect((width - w) / 2, (height - h) / 2, w, h)
        val half = (w - 26) / 2
        val cancel = addDrawableChild(configAction(textRenderer, "Cancel", box.x + 10, box.bottom - 29, half, 20) { close() })
        addDrawableChild(configAction(textRenderer, action, box.right - 10 - half, box.bottom - 29, half, 20) { finish(true) })
        setInitialFocus(cancel)
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0, 0, width, height, 0xD00E0C14.toInt())
        val heading = if (textRenderer.getWidth(title) > box.w - 34) action + " profile" else title.string
        context.cinderPanel(textRenderer, box, heading)
        lines.forEachIndexed { i, text ->
            context.drawText(textRenderer, text, box.x + 12, box.y + 26 + 12 * i, CinderTheme.MUTED, false)
        }
        super.render(context, mouseX, mouseY, delta)
    }

    private fun finish(accepted: Boolean) {
        if (answered) return
        answered = true
        answer(accepted)
    }

    override fun getNarratedTitle(): Text = title.copy().append(". ").append(detail)
    override fun close() = finish(false)
    override fun shouldPause() = false
}
