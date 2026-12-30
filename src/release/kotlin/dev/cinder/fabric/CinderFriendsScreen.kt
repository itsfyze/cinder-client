package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import dev.cinder.visuals.CinderFriends
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.client.input.KeyInput
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW

internal class CinderFriendsScreen(
    private val previous: Screen,
    private val friends: CinderFriends,
    private val persist: () -> Unit
) : Screen(Text.literal("Cinder Friends")), dev.cinder.fabric.ui.CinderOverlay {
    private lateinit var entry: TextFieldWidget
    private var names = emptyList<String>()
    private var scroll = 0
    private var status = "Friends are excluded from Aim Assist"
    private var error = false
    private val boxWidth get() = minOf(374, width - 16)
    private val boxHeight get() = minOf(326, height - 16)
    private val left get() = (width - boxWidth) / 2
    private val top get() = (height - boxHeight) / 2
    private val listY get() = top + 82
    private val visibleCount get() = ((boxHeight - 118) / 21).coerceAtLeast(1)
    private val maxScroll get() = (names.size - visibleCount).coerceAtLeast(0)
    private fun middleClickLabel() = Text.literal("Middle click friends  " + if (friends.middleClick) "On" else "Off")

    private fun refresh() {
        names = friends.list().sortedWith(String.CASE_INSENSITIVE_ORDER)
        scroll = scroll.coerceIn(0, maxScroll)
    }

    override fun init() {
        refresh()
        val draft = if (::entry.isInitialized) entry.text else ""
        entry = configField(textRenderer, left + 10, top + 39, boxWidth - 91, "Minecraft username")
        entry.setMaxLength(32)
        entry.text = draft
        addDrawableChild(entry)
        addDrawableChild(configAction(textRenderer, "Add", left + boxWidth - 75, top + 39, 65, 20, true) { add() })
        val footer = top + boxHeight - 29
        addDrawableChild(cinderButton(textRenderer, middleClickLabel(), left + 10, footer, boxWidth - 105, 20) { button ->
            friends.middleClick = !friends.middleClick
            button.message = middleClickLabel()
            persist()
        })
        addDrawableChild(configAction(textRenderer, "Back", left + boxWidth - 89, footer, 79, 20) { close() })
    }

    private fun add() {
        val name = entry.text.trim()
        error = true
        status = when {
            !CinderFriends.validName(name) -> "Use 3–16 letters, numbers or underscores"
            friends.add(name) -> {
                persist()
                entry.text = ""
                refresh()
                val index = names.indexOf(name)
                if (index >= 0) scroll = index.coerceAtMost(maxScroll)
                error = false
                "Added $name"
            }
            friends.contains(name) -> "$name is already on the list"
            else -> "Friends list is full (500 names)"
        }
    }

    private fun removeButton(i: Int) = Rect(left + boxWidth - 74, listY + i * 21, 60, 19)

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        if (friends.size() != names.size) refresh()
        context.fill(0, 0, width, height, 0xC80D0B12.toInt())
        context.cinderPanel(textRenderer, Rect(left, top, boxWidth, boxHeight), title.string, 58)
        val total = names.size.toString() + if (names.size == 1) " friend" else " friends"
        context.drawText(textRenderer, total, left + boxWidth - 10 - textRenderer.getWidth(total), top + 7, CinderTheme.readable(), false)
        context.drawText(textRenderer, "Add a username or remove a friend", left + 10, top + 24, CinderTheme.MUTED, false)
        context.drawText(textRenderer, textRenderer.trimToWidth(status, boxWidth - 20), left + 10, top + 65,
            if (error) 0xFFFFA8A8.toInt() else CinderTheme.readable(), false)
        if (names.isEmpty()) {
            val label = "No friends yet"
            context.drawText(textRenderer, label, (width - textRenderer.getWidth(label)) / 2,
                listY + visibleCount * 10 - 4, CinderTheme.MUTED, false)
        }
        for (i in 0 until minOf(visibleCount, names.size - scroll)) {
            val remove = removeButton(i)
            val over = remove.contains(mouseX.toDouble(), mouseY.toDouble())
            val row = Rect(left + 10, remove.y, boxWidth - 24, 19)
            context.rounded(row, if (row.contains(mouseX.toDouble(), mouseY.toDouble())) CinderTheme.BG_HOVER else CinderTheme.INSET, 3)
            context.drawText(textRenderer, names[scroll + i], row.x + 6, row.y + 5, CinderTheme.TEXT, false)
            context.drawText(textRenderer, "Remove", remove.x + 10, row.y + 5, if (over) 0xFFFF969E.toInt() else CinderTheme.MUTED, false)
        }
        if (maxScroll > 0) {
            val track = visibleCount * 21 - 2
            val thumb = maxOf(7, track * visibleCount / names.size)
            val y = listY + (track - thumb) * scroll / maxScroll
            context.fill(left + boxWidth - 10, y, left + boxWidth - 8, y + thumb, CinderTheme.readable())
        }
        super.render(context, mouseX, mouseY, delta)
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        val i = ((click.y() - listY) / 21).toInt()
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && i in 0 until visibleCount &&
            removeButton(i).contains(click.x(), click.y())) {
            val name = names.getOrNull(scroll + i) ?: return false
            if (friends.remove(name)) {
                persist()
                refresh()
                error = false
                status = "Removed $name"
            }
            return true
        }
        return super.mouseClicked(click, doubled)
    }

    override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
        if (x >= left && x < left + boxWidth && y >= listY && y < listY + 21 * visibleCount && vertical != 0.0) {
            scroll = (scroll - if (vertical > 0) 1 else -1).coerceIn(0, maxScroll)
            return true
        }
        return super.mouseScrolled(x, y, horizontal, vertical)
    }

    override fun keyPressed(input: KeyInput): Boolean {
        if (focused === entry && (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            add()
            return true
        }
        return super.keyPressed(input)
    }

    override fun close() { client?.setScreen(previous) }
    override fun shouldPause() = false
}
