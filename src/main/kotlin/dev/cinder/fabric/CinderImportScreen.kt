package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.text.Text

internal class CinderImportScreen(
    private val parent: Screen,
    private val profiles: CinderProfiles,
    private val imported: (CinderProfiles.Profile) -> Unit
) : Screen(Text.literal("Import config")), dev.cinder.fabric.ui.CinderOverlay {
    private lateinit var path: TextFieldWidget
    private var preview: CinderProfiles.ImportPreview? = null
    private var message = ""
    private val panelWidth get() = minOf(width - 20, 360)
    private val left get() = (width - panelWidth) / 2
    private val panelHeight get() = if (preview == null) 122 else minOf(height - 12, 204)
    private var summary = emptyList<String>()
    private var summaryOffset = 0
    private fun summaryLines() = summary.flatMapIndexed { index, text ->
        textRenderer.wrapLines(Text.literal(text), (panelWidth - if (index == 3) 36 else 20).coerceAtLeast(1))
            .mapIndexed { line, value -> Triple(index, line, value) }
    }
    private fun summaryCapacity() = ((panelHeight - 31 - if (message.isBlank()) 36 else 50) / 11).coerceAtLeast(0)
    private val top get() = (height - panelHeight) / 2

    private val tooSmall get() = width < 180 || height < 134

    override fun init() {
        if (tooSmall) {
            addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), 0, (height - 20).coerceAtLeast(0), width.coerceAtLeast(1), minOf(20, height.coerceAtLeast(1))) { close() })
            return
        }

        if (preview != null) {
            val gap = 8
            val w = (panelWidth - 20 - gap) / 2
            val y = top + panelHeight - 30
            addDrawableChild(configAction(textRenderer, "Confirm and apply", left + 10, y, w, 20, primary = true) {
                try {
                    imported(profiles.applyImport(requireNotNull(preview)))
                    close()
                } catch (failure: Exception) {
                    report(failure)
                }
            })
            addDrawableChild(configAction(textRenderer, "Cancel", left + 10 + w + gap, y, w, 20) { close() })
            return
        }
        val draft = if (::path.isInitialized) path.text else ""
        val gap = 6
        val buttonWidth = (panelWidth - 32) / 3
        path = configField(textRenderer, left + 10, top + 36, panelWidth - 20, "Path to a Cinder .json file").apply {
            setMaxLength(4096)
            text = draft
        }
        addDrawableChild(path)
        setInitialFocus(path)
        for ((index, label) in listOf("Preview file", "Paste code", "Cancel").withIndex()) {
            addDrawableChild(configAction(textRenderer, label, left + 10 + index * (buttonWidth + gap), top + 66, buttonWidth, 20) {
                when (index) {
                    0 -> attempt(path.text, file = true)
                    1 -> attempt(requireNotNull(client).keyboard.clipboard, file = false)
                    else -> close()
                }
            })
        }
    }

    private fun attempt(value: String, file: Boolean) {
        try {
            require(value.isNotBlank()) { if (file) "Enter the path to a Cinder JSON file" else "Copy a Cinder share code first" }
            preview = if (file) profiles.previewFile(java.nio.file.Path.of(value.trim().removeSurrounding("\"")))
                else profiles.previewCode(value)
            val info = requireNotNull(preview)
            summary = buildList {
                add(info.name)
                add("Schema  ${info.schema}")
                add("${info.recognized} recognized modules · ${info.enabled} enabled")
                add("Theme  #%06X".format(info.accent and 0xFFFFFF))
                add("Unsupported settings  ${info.unsupported.size}")
                if (info.unsupported.isNotEmpty()) add(info.unsupported.take(2).joinToString(", ") +
                    if (info.unsupported.size > 2) "…" else "")
                addAll(info.warnings)
                add("Current settings will be backed up")
            }
            message = ""
            summaryOffset = 0
            clearChildren()
            init()
        } catch (failure: Exception) {
            report(failure)
        }
    }

    private fun report(failure: Exception) {
        message = when (failure) {
            is java.nio.file.AccessDeniedException -> "Access denied while reading or saving Cinder settings"
                is java.io.IOException -> "Could not read the selected file or save the imported profile"
            is java.nio.file.InvalidPathException -> "Invalid file path"
            else -> failure.message ?: "Could not import this configuration"
        }
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        if (tooSmall) {
            context.fill(0, 0, width, height, 0xD0101013.toInt())
            val hint = textRenderer.trimToWidth("Enlarge window or reduce GUI scale", (width - 8).coerceAtLeast(1))
            if (height >= 40) context.drawTextWithShadow(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, 0xFFFFFFFF.toInt())
            super.render(context, mouseX, mouseY, delta)
            return
        }

        context.fill(0, 0, width, height, 0x80000000.toInt())
        context.cinderPanel(textRenderer, Rect(left, top, panelWidth, panelHeight), title.string)
        if (preview == null) context.drawText(textRenderer, "JSON file path or share code", left + 10, top + 23, CinderTheme.MUTED, false)
        preview?.let { info ->
            val lines = summaryLines()
            val capacity = summaryCapacity()
            summaryOffset = summaryOffset.coerceIn(0, (lines.size - capacity).coerceAtLeast(0))
            for ((index, line) in lines.drop(summaryOffset).take(capacity).withIndex()) {
                val y = top + 31 + index * 11
                context.drawTextWithShadow(textRenderer, line.third, left + 10, y,
                    if (line.first == 0) CinderTheme.readable() else CinderTheme.TEXT)
                if (line.first == 3 && line.second == 0) context.fill(left + panelWidth - 24, y, left + panelWidth - 14, y + 9,
                    info.accent or 0xFF000000.toInt())
            }
            if (lines.size > capacity) {
                val hint = "Scroll"
                context.drawTextWithShadow(textRenderer, hint, left + panelWidth - 10 - textRenderer.getWidth(hint), top + 12, CinderTheme.MUTED)
            }
        }
        for ((index, line) in textRenderer.wrapLines(Text.literal(message), panelWidth - 20).take(if (preview == null) 3 else 2).withIndex()) {
            context.drawTextWithShadow(textRenderer, line, left + 10, (if (preview == null) top + 93 else top + panelHeight - 51) + index * 9, 0xFFFFA8A8.toInt())
        }
        super.render(context, mouseX, mouseY, delta)
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (!tooSmall && preview != null && x >= left && x < left + panelWidth &&
            y >= top + 31 && y < top + panelHeight - 30 && vertical != 0.0) {
            val limit = (summaryLines().size - summaryCapacity()).coerceAtLeast(0)
            summaryOffset = (summaryOffset + if (vertical < 0) 1 else -1).coerceIn(0, limit)
            return true
        }
        return super.mouseScrolled(x, y, horizontal, vertical)
    }

    override fun close() { client?.setScreen(parent) }
    override fun shouldPause() = false
}
