package dev.cinder.fabric

import com.google.gson.JsonPrimitive
import dev.cinder.dropdown.client.module.DropdownRegistry
import dev.cinder.dropdown.client.module.Module
import dev.cinder.dropdown.client.module.ModuleCategory
import dev.cinder.dropdown.client.setting.BooleanSetting
import dev.cinder.dropdown.client.setting.ChoiceSetting
import dev.cinder.dropdown.client.setting.ColorSetting
import dev.cinder.dropdown.client.setting.KeybindSetting
import dev.cinder.dropdown.client.setting.NumberSetting
import dev.cinder.dropdown.client.setting.Setting
import dev.cinder.dropdown.client.setting.StringSetting
import dev.cinder.dropdown.client.ui.DropdownScreen
import dev.cinder.visuals.VisualModule
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import net.minecraft.client.gui.screen.Screen
import org.lwjgl.glfw.GLFW
import org.slf4j.LoggerFactory
import java.util.function.BooleanSupplier

/** Converts Cinder's live registry and keybinds into the ported dropdown's UI contract. */
object CinderDropdownBridge {
    @JvmStatic
    fun install(core: CinderCore, bindings: Map<String, KeyBinding>, save: () -> Unit) {
        val grouped = linkedMapOf<ModuleCategory, MutableList<Module>>()
        for (settings in core.modules.values) {
            val categoryName = if (settings.category.name == "BLATANT") "AC_OFF" else settings.category.name
            val category = runCatching { ModuleCategory.valueOf(categoryName) }.getOrNull() ?: continue
            val module = core.registry.get(settings.id) ?: continue
            grouped.getOrPut(category) { mutableListOf() } += DropdownModule(settings, module, bindings[settings.id])
        }
        DropdownRegistry.install(grouped, save)
        LoggerFactory.getLogger("Cinder").info(
            "Dropdown registry connected: {} Cinder modules across {} categories",
            grouped.values.sumOf { it.size }, grouped.size
        )
    }

    @JvmStatic
    fun screen(parent: Screen?): Screen = DropdownScreen(parent)

    private class DropdownModule(
        private val settings: ModuleSettings,
        private val module: VisualModule,
        private val binding: KeyBinding?
    ) : Module() {
        private val label = displayName(settings.id)
        private val key = object : KeybindSetting("Bind", "Key that toggles this module", readBind(binding)) {
            override fun getValue(): Int = readBind(binding)
            override fun setValue(value: Int) {
                super.setValue(value)
                writeBind(binding, value)
            }
        }
        private val settingList = buildList {
            add(key)
            settings.keys.forEach { field ->
                makeSetting(field)?.let(::add)
            }
        }

        override fun getName() = label
        override fun getId() = settings.id
        override fun getDescription() = dev.cinder.visuals.ModuleDescriptions.module(settings.id).orEmpty()
        override fun isEnabled() = settings.enabled
        override fun setEnabled(enabled: Boolean) { settings.enabled = enabled }
        override fun getSettings(): List<Setting<*>> = settingList
        override fun getKeybindSetting() = key

        private fun makeSetting(name: String): Setting<*>? {
            val current = settings.value(name)
            val title = label(name)
            val text = settings.textField(name)
            val desc = dev.cinder.visuals.ModuleDescriptions.setting(settings.id, name) ?: ""
            val control: Setting<*> = when {
                current is Boolean -> object : BooleanSetting(title, desc, current) {
                    override fun getValue(): Boolean = settings.value(name) as Boolean
                    override fun setValue(value: Boolean) { push(name, value) }
                }
                current is Enum<*> || current is String && text == null && name != "entities" -> {
                    val choices = settings.options(name)
                    val initial = (current as? Enum<*>)?.name ?: current.toString()
                    object : ChoiceSetting(title, desc, initial, choices.toTypedArray()) {
                        override fun getValue(): String {
                            val live = settings.value(name)
                            return (live as? Enum<*>)?.name ?: live.toString()
                        }
                        override fun setValue(value: String) { push(name, value) }
                    }
                }
                current is String -> object : StringSetting(title, desc, current, text?.maxLength ?: 128000, "") {
                    override fun getValue(): String = settings.value(name) as String
                    override fun commit(value: String): Boolean = push(name, value)
                    override fun setValue(value: String) { commit(value) }
                }
                current is Int && (settings.isRgbSetting(name) || name.endsWith("color", true)) -> {
                    val rgb = settings.isRgbSetting(name)
                    object : ColorSetting(title, desc, current) {
                        override fun getValue(): Int = settings.value(name) as Int
                        override fun setValue(value: Int) {
                            val stored = if (rgb && !(value == -1 && settings.allowsNaturalColor(name)))
                                value and 0xFFFFFF else value
                            push(name, stored)
                        }
                    }
                }
                current is Number -> {
                    val range = settings.range(name)
                    val min = range.start
                    val max = range.endInclusive
                    val increment = when {
                        current is Int -> 1.0
                        max - min <= 1.0 -> 0.01
                        max - min <= 10.0 -> 0.1
                        else -> 1.0
                    }
                    object : NumberSetting(title, desc, current.toDouble(), min, max, increment, "") {
                        override fun getValue(): Double = (settings.value(name) as Number).toDouble()
                        override fun setNumber(value: Double) {
                            super.setNumber(value)
                            push(name, super.getValue())
                        }
                    }
                }
                else -> return null
            }
            control.setVisibilityCondition(BooleanSupplier { settings.visible(name) })
            return control
        }

        private fun push(name: String, value: Any): Boolean {
            val json = when (value) {
                is Boolean -> JsonPrimitive(value)
                is Number -> JsonPrimitive(value)
                else -> JsonPrimitive(value.toString())
            }
            return settings.update(name, json)
        }
    }

    private fun readBind(binding: KeyBinding?): Int {
        if (binding == null) return -1
        val key = KeyBindingHelper.getBoundKeyOf(binding)
        return if (key == InputUtil.UNKNOWN_KEY) -1 else key.code
    }

    private fun writeBind(binding: KeyBinding?, value: Int) {
        if (binding == null) return
        val key = when {
            value < 0 -> InputUtil.UNKNOWN_KEY
            value <= 7 -> InputUtil.Type.MOUSE.createFromCode(value)
            else -> InputUtil.Type.KEYSYM.createFromCode(value)
        }
        if (KeyBindingHelper.getBoundKeyOf(binding) == key) return
        while (binding.wasPressed()) { /* discard presses from the previous binding */ }
        binding.isPressed = false
        binding.setBoundKey(key)
        KeyBinding.updateKeysByCode()
        net.minecraft.client.MinecraftClient.getInstance().options.write()
    }

    private fun displayName(id: String) = when (id) {
        "stap" -> "STap"
        "wtap" -> "WTap"
        "mace_hud" -> "Mace HUD"
        "sus_chunks" -> "SusChunks"
        "chunk_finder" -> "ChunkFinder"
        "block_entity_finder" -> "BlockEntity ESP"
        "storage_finder" -> "Storage ESP"
        "suspicious_esp" -> "Suspicious ESP"
        "tunnel_hole_esp" -> "Tunnel Hole ESP"
        "bedrock_void_esp" -> "Bedrock Void ESP"
        "render_distance_toggle" -> "Render Distance Toggle"
        "player_esp" -> "Player ESP"
        "block_esp" -> "Block ESP"
        "freelook" -> "FreeLook"
        "custom_glint_v2" -> "Custom Glint V2"
        "anti_vanish" -> "Anti Vanish (Visibility)"
        else -> label(id)
    }

    private val camelCase = Regex("([a-z])([A-Z])")
    private fun label(value: String) = camelCase.replace(value) { "${it.groupValues[1]} ${it.groupValues[2]}" }.replace('_', ' ')
}
