package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import com.google.gson.JsonPrimitive
import dev.cinder.fabric.effects.IdentityCosmeticRuntime
import dev.cinder.visuals.IdentityCosmetics
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.client.input.KeyInput
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW

internal class CinderCosmeticTextScreen(
    private val parent: Screen,
    private val module: ModuleSettings,
    private val setting: String,
    label: String,
    private val save: () -> Unit
) : Screen(Text.literal(label)), dev.cinder.fabric.ui.CinderOverlay {
    private val editor = requireNotNull(module.textField(setting))
    private var draft = module.value(setting).toString()
    private lateinit var field: TextFieldWidget
    private lateinit var apply: ButtonWidget
    private var left = 0
    private var top = 0
    private var panelWidth = 0
    private var panelHeight = 0

    private val tooSmall get() = width < 200 || height < 144

    override fun init() {
        if (tooSmall) {
            addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), 0, (height - 20).coerceAtLeast(0), width.coerceAtLeast(1), minOf(20, height.coerceAtLeast(1))) { close() })
            return
        }

        panelWidth = minOf(330, width - 20)
        panelHeight = if (editor == IdentityCosmetics.Field.PLAYERS) 150 else 130
        left = (width - panelWidth) / 2
        top = (height - panelHeight) / 2
        field = addDrawableChild(TextFieldWidget(textRenderer, left + 10, top + 51, panelWidth - 20, 20, title))
        field.setMaxLength(editor.maxLength)
        field.text = draft
        field.setChangedListener {
            draft = it
            apply.active = editor.accepts(it)
        }
        apply = addDrawableChild(cinderButton(textRenderer, Text.literal("Apply"), left + 10, top + panelHeight - 29, (panelWidth - 24) / 2, 20, primary = true) { applyValue() })
        apply.active = editor.accepts(draft)
        addDrawableChild(cinderButton(textRenderer, Text.literal("Cancel"), left + panelWidth / 2 + 2, top + panelHeight - 29, (panelWidth - 24) / 2, 20) { close() })
        if (editor == IdentityCosmetics.Field.PLAYERS) {
            var index = 0
            val onlinePlayers = client?.networkHandler?.playerList.orEmpty().map { it.profile }.sortedBy { it.name() }
            val add = addDrawableChild(cinderButton(textRenderer, Text.literal("Add online player"), left + 10, top + 93, panelWidth - 78, 20) {
                val id = onlinePlayers[index].id().toString()
                if (id !in draft) {
                    val next = listOf(draft, id).filter(String::isNotEmpty).joinToString(",")
                    if (editor.accepts(next)) field.text = next
                }
            })
            if (onlinePlayers.isEmpty()) {
                add.active = false
            } else {
                add.message = Text.literal("Add " + onlinePlayers[index].name())
                addDrawableChild(cinderButton(textRenderer, Text.literal("Next"), left + panelWidth - 64, top + 93, 54, 20) {
                    index = (index + 1) % onlinePlayers.size
                    add.message = Text.literal("Add " + onlinePlayers[index].name())
                }).active = onlinePlayers.size > 1
            }
        }
        setInitialFocus(field)
        field.setCursorToEnd(false)
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        if (tooSmall) {
            context.fill(0, 0, width, height, 0xD0101013.toInt())
            val hint = textRenderer.trimToWidth("Enlarge window or reduce GUI scale", (width - 8).coerceAtLeast(1))
            if (height >= 40) context.drawTextWithShadow(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, 0xFFFFFFFF.toInt())
            super.render(context, mouseX, mouseY, delta)
            return
        }

        context.fill(0, 0, width, height, 0xC0101013.toInt())
        context.cinderPanel(textRenderer, Rect(left, top, panelWidth, panelHeight), title.string)
        context.drawWrappedText(textRenderer, Text.literal(editor.hint), left + 10, top + 25,
            panelWidth - 20, CinderTheme.MUTED, false)
        val status = when {
            !apply.active -> Text.literal("Check the format above")
            draft == module.value(setting) -> IdentityCosmeticRuntime.skinStatus(setting, draft)
            else -> Text.empty()
        }
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(status.string, panelWidth - 20),
            left + 10, top + 77, if (apply.active) 0xFFD3CFDC.toInt() else 0xFFFFA9A9.toInt())
        super.render(context, mouseX, mouseY, delta)
    }

    override fun keyPressed(input: KeyInput): Boolean {
        if (tooSmall) return super.keyPressed(input)

        if (field.isFocused && (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            if (apply.active) applyValue()
            return true
        }
        return super.keyPressed(input)
    }

    private fun applyValue() {
        if (module.update(setting, JsonPrimitive(draft))) {
            save()
            close()
        }
    }

    override fun shouldPause() = false

    override fun close() {
        client?.setScreen(parent)
    }
}
