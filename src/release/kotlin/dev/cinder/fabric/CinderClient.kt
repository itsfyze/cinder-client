package dev.cinder.fabric

import dev.cinder.fabric.effects.FabricVisualRuntime
import dev.cinder.fabric.ui.CinderOverlay
import dev.cinder.fabric.ui.CinderNotifications
import dev.cinder.basefinding.parity.gui.Notifications
import dev.cinder.visuals.InvMoveModule
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.MinecraftClient
import net.minecraft.client.option.KeyBinding
import net.minecraft.util.Identifier
import org.lwjgl.glfw.GLFW
import org.slf4j.LoggerFactory

class CinderClient : ClientModInitializer {
    override fun onInitializeClient() {
        net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.resource.ResourceType.CLIENT_RESOURCES)
            .registerReloader(Identifier.of("cinder", "glint_lifecycle"),
                net.minecraft.resource.SynchronousResourceReloader {
                    MinecraftClient.getInstance().execute { dev.cinder.expansion.ExpansionBridge.onResourceReload() }
                })
        val core = CinderCore()
        (core.registry.get("chat_logger") as dev.cinder.visuals.ChatLoggerModule).register()
        (core.registry.get("cave_sus") as dev.cinder.basefinding.cave.CaveSus).register()
        try {
            dev.cinder.basefinding.parity.compat.ParitySupport.initialize(core.registry)
        } catch (failure: RuntimeException) {
            LoggerFactory.getLogger("Cinder").error("Could not start base-finding parity modules", failure)
        }
        dev.cinder.basefinding.parity.gui.ParityNotificationHud.attach(core.layout)
        dev.cinder.fabric.effects.LocalAttributeRuntime.register(core.registry)
        dev.cinder.fabric.effects.LocalMovementParityRuntime.register(core.registry)
        dev.cinder.fabric.effects.LocalSpiderRuntime.register(core.registry.get("spider") as dev.cinder.visuals.SpiderModule)
        dev.cinder.fabric.effects.LocalJesusRuntime.register(core.registry.get("jesus") as dev.cinder.visuals.JesusModule)
        dev.cinder.fabric.effects.LocalElytraRuntime.register(core.registry.get("elytra_fly") as dev.cinder.visuals.ElytraFlyModule)
        dev.cinder.fabric.effects.IdentityCosmeticRuntime.install(core.registry, core.friends)
        ClientTickEvents.END_CLIENT_TICK.register { dev.cinder.fabric.effects.IdentityCosmeticRuntime.tick(it) }
        val config = FabricLoader.getInstance().configDir.resolve("cinder-fabric.json")
        val logger = LoggerFactory.getLogger("Cinder")
        val category = KeyBinding.Category.create(Identifier.of("cinder", "visuals"))
        dev.cinder.fabric.effects.LocalVehicleRuntime.register(
            core.registry.get("boat_no_clip") as dev.cinder.visuals.BoatNoClipModule,
            core.registry.get("vehicle_fly") as dev.cinder.visuals.VehicleFlyModule, category
        )
        val open = KeyBindingHelper.registerKeyBinding(KeyBinding("key.cinder.open_gui", GLFW.GLFW_KEY_RIGHT_SHIFT, category))
        dev.cinder.visuals.FreelookModule.holdKey = KeyBindingHelper.registerKeyBinding(KeyBinding("key.cinder.freelook_hold", GLFW.GLFW_KEY_LEFT_ALT, category))
        val bindings = core.modules.mapValues { (id, _) ->
            KeyBindingHelper.registerKeyBinding(KeyBinding("key.cinder.$id", when (id) {
                "inspect" -> GLFW.GLFW_KEY_Z
                "xray" -> GLFW.GLFW_KEY_X
                "freecam" -> GLFW.GLFW_KEY_U
                else -> GLFW.GLFW_KEY_UNKNOWN
            }, category))
        }
        // Mods such as OneConfig reset foreign keybindings during their init. Remember what we registered
        // so the bindings can be re-asserted once every mod has initialized.
        val registeredKeys = (bindings.values.asSequence() + sequenceOf(open,
            requireNotNull(dev.cinder.visuals.FreelookModule.holdKey)))
            .associateWith { KeyBindingHelper.getBoundKeyOf(it) }
        val profiles = CinderProfiles(core, config,
            bindings + mapOf("__open_gui" to open, "__freelook" to requireNotNull(dev.cinder.visuals.FreelookModule.holdKey)))
        val save: () -> Unit = {
            runCatching { profiles.autoSave() }.onFailure {
                logger.error("Could not save Cinder configuration", it)
                val client = MinecraftClient.getInstance()
                client.inGameHud?.setOverlayMessage(net.minecraft.text.Text.literal("Could not save Cinder settings"), false)
            }
        }
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register {
            // Re-assert the keys we registered; another mod may have reset them during its own init.
            var reasserted = 0
            for ((binding, key) in registeredKeys) {
                if (KeyBindingHelper.getBoundKeyOf(binding) != key) {
                    while (binding.wasPressed()) { /* discard presses queued for the old binding */ }
                    binding.isPressed = false
                    binding.setBoundKey(key)
                    reasserted++
                }
            }
            if (reasserted > 0) {
                KeyBinding.updateKeysByCode()
                logger.info("Re-asserted {} Cinder key binding(s) reset during startup", reasserted)
            }
            profiles.start()
            runCatching { dev.cinder.fabric.update.CinderUpdates.start() }
                .onFailure { logger.info("Cinder update checker did not start", it) }
        }
        CinderDropdownBridge.install(core, bindings, save)

        fun dropdown(parent: Screen?): Screen {
            val screen = dev.cinder.dropdown.client.ui.DropdownScreen(
                parent,
                { CinderClickGui(parent, core, bindings, save, profiles, open) },
                {
                    val preferences = core.layout.section("old")
                    CinderConfigsScreen(profiles, preferences.flag("animations", true),
                        preferences.number("animationSpeed", 1.0).coerceIn(0.5, 2.0)) {
                        MinecraftClient.getInstance().setScreen(dropdown(parent))
                    }
                },
                { back: Screen ->
                    CinderHudEditor(back, core.layout,
                        core.registry.get("mace_hud") as dev.cinder.visuals.MaceHudModule, save)
                },
                { back: Screen ->
                    CinderThemeScreen(back) { rgb ->
                        core.layout.addProperty("themeColor", rgb)
                        dev.cinder.fabric.ui.CinderTheme.commit(rgb)
                        save()
                    }
                })
            screen.setConfigsSource(dev.cinder.fabric.CinderConfigsSource(profiles))
            return screen
        }

        fun capturingInput(screen: Screen) = when (screen) {
            is CinderClickGui -> screen.capturesKeyboard()
            is dev.cinder.dropdown.client.ui.DropdownScreen -> screen.capturingBinding()
            else -> false
        }

        fun dismissOverlay(client: MinecraftClient, screen: Screen) {
            if (screen is CinderClickGui || screen is dev.cinder.dropdown.client.ui.DropdownScreen) {
                screen.close()
            } else {
                save()
                client.setScreen(null)
            }
        }

        ScreenEvents.AFTER_INIT.register { client, screen, _, _ ->
            if (screen is CinderOverlay) {
                ScreenKeyboardEvents.allowKeyPress(screen).register { current, input ->
                    if (client.currentScreen !== current || !open.matchesKey(input)) true
                    else if (capturingInput(current)) true
                    else {
                        dismissOverlay(client, current)
                        false
                    }
                }
                ScreenMouseEvents.allowMouseClick(screen).register { current, click ->
                    if (client.currentScreen !== current || !open.matchesMouse(click)) true
                    else if (capturingInput(current)) true
                    else {
                        dismissOverlay(client, current)
                        false
                    }
                }
            }
        }
        MiddleClickFriends.onPress = { client ->
            val target = (client.crosshairTarget as? net.minecraft.util.hit.EntityHitResult)?.entity
                as? net.minecraft.entity.player.PlayerEntity
            if (core.friends.middleClick && client.world != null && client.player != null &&
                client.currentScreen == null && client.overlay == null && client.mouse.isCursorLocked &&
                target != null && target !== client.player && target.isAlive && target.entityWorld === client.world) {
                val name = target.gameProfile.name()
                val message = when (core.friends.toggle(target.uuid, name)) {
                    dev.cinder.visuals.CinderFriends.Change.ADDED -> "Added $name to friends"
                    dev.cinder.visuals.CinderFriends.Change.REMOVED -> "Removed $name from friends"
                    dev.cinder.visuals.CinderFriends.Change.FULL -> "Friends list is full"
                    dev.cinder.visuals.CinderFriends.Change.INVALID -> null
                }
                if (message != null) {
                    save()
                    client.inGameHud.setOverlayMessage(net.minecraft.text.Text.literal(message), false)
                }
            }
        }
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register {
            try { dev.cinder.fabric.effects.EspShaderRuntime.close() }
            finally { try { FabricVisualRuntime.stop() } finally { save() } }
        }
        val watermark = WatermarkLayout(core.layout)
        val maceLayout = WatermarkLayout(core.layout, "mace")
        val counterLayout = WatermarkLayout(core.layout, "baseFindingCounters")
        val mace = core.registry.get("mace_hud") as dev.cinder.visuals.MaceHudModule
        val reach = core.registry.get("reach") as dev.cinder.visuals.ReachModule
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "mace")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            if (mace.enabled() && maceLayout.visible && CinderOverlay.visible(mc)) {
                CinderMaceHud.draw(context, mc, mace, CinderMaceHud.bounds(mc, maceLayout, mace))
            }
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "reach")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            val player = mc.player
            if (reach.enabled() && reach.displayConfiguredDistance && player != null &&
                CinderOverlay.visible(mc) && mc.currentScreen == null) {
                val text = "Reach · B ${"%.1f".format(player.blockInteractionRange)} / E ${"%.1f".format(player.entityInteractionRange)} blocks"
                val x = 6
                val y = mc.window.scaledHeight - 18
                val width = mc.textRenderer.getWidth(text) + 12
                dev.cinder.fabric.ui.CinderGlass.card(context, x, y - 3, width, 15, 6, 0x50000000,
                    dev.cinder.fabric.ui.CinderTheme.BORDER, dev.cinder.fabric.ui.CinderTheme.PANEL)
                dev.cinder.fabric.ui.CinderGlass.pill(context, x + 2, y, 2, 9,
                    dev.cinder.fabric.ui.CinderTheme.readable())
                context.drawTextWithShadow(mc.textRenderer, text, x + 6, y,
                    dev.cinder.fabric.ui.CinderTheme.TEXT)
            }
        }
        var nextAutoSave = System.nanoTime() + 5_000_000_000L
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val now = System.nanoTime()
            CinderNotifications.tick(client.world, now)
            Notifications.tick(client.world, now)
            if (now >= nextAutoSave) {
                nextAutoSave = now + 5_000_000_000L
                if (client.currentScreen !is CinderClickGui &&
                    client.currentScreen !is dev.cinder.dropdown.client.ui.DropdownScreen &&
                    client.currentScreen !is CinderHudEditor && client.currentScreen !is CinderConfigsScreen) save()
            }
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "watermark")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            if (mc.world != null && CinderOverlay.visible(mc) && watermark.visible) {
                val text = CinderWatermark.label(mc)
                val box = CinderWatermark.bounds(mc, watermark, mc.window.scaledWidth, mc.window.scaledHeight, text)
                CinderWatermark.draw(context, mc, text, box)
            }
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "bridger_count")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            val bridger = core.registry.get("bridger") as dev.cinder.visuals.BridgerModule
            if (bridger.enabled() && bridger.showBlockCount && bridger.active() && !core.registry.get("block_counter").enabled() && mc.currentScreen == null && CinderOverlay.visible(mc)) {
                val text = "${bridger.blockCount()} blocks"
                val x = (mc.window.scaledWidth - mc.textRenderer.getWidth(text)) / 2
                val y = mc.window.scaledHeight / 2 + 14
                val width = mc.textRenderer.getWidth(text) + 12
                dev.cinder.fabric.ui.CinderGlass.card(context, x - 6, y - 3, width, 15, 6, 0x50000000,
                    dev.cinder.fabric.ui.CinderTheme.BORDER, dev.cinder.fabric.ui.CinderTheme.PANEL)
                dev.cinder.fabric.ui.CinderGlass.pill(context, x - 4, y, 2, 9,
                    dev.cinder.fabric.ui.CinderTheme.readable())
                context.drawTextWithShadow(mc.textRenderer, text, x, y, dev.cinder.fabric.ui.CinderTheme.TEXT)
            }
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "esp_2d")) { context, _ ->
            if (!CinderOverlay.visible(MinecraftClient.getInstance())) return@attachElementAfter
            dev.cinder.fabric.effects.EspShaderRuntime.composite()
            dev.cinder.basefinding.parity.gui.OverlayCanvas.renderProviders(context)
            dev.cinder.fabric.effects.EspScreenRenderer.draw(context, core.registry.get("player_esp") as dev.cinder.visuals.PlayerEspModule)
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "bedwars_hud")) { context, _ ->
            if (CinderOverlay.visible(MinecraftClient.getInstance()))
                dev.cinder.fabric.effects.BedwarsHudOverlay.draw(context, core.registry)
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("cinder", "basefinder_counters")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            if (CinderOverlay.visible(mc)) CinderCounterHud.render(context, mc, counterLayout)
            else dev.cinder.basefinding.parity.gui.BaseFindingCounters.clear()
        }
        HudElementRegistry.addLast(Identifier.of("cinder", "basefinder_notifications")) { context, _ ->
            val mc = MinecraftClient.getInstance()
            if (CinderOverlay.visible(mc) && (CinderNotifications.hasEntries() || Notifications.hasEntries())) {
                var top = 6
                if (watermark.visible) {
                    val width = mc.window.scaledWidth
                    val box = CinderWatermark.bounds(mc, watermark, width, mc.window.scaledHeight, CinderWatermark.label(mc))
                    if (box.y <= 40 && box.x < width / 2 + 110 && box.x + box.w > width / 2 - 110)
                        top = maxOf(top, box.y + box.h + 5)
                }
                CinderNotifications.draw(context, top)
                dev.cinder.basefinding.parity.gui.ParityNotificationHud.setTopClearance(kotlin.math.ceil(top / dev.cinder.basefinding.parity.gui.ParityNotificationHud.uiScale(context)).toInt())
                Notifications.render(context,
                    dev.cinder.basefinding.parity.gui.ParityNotificationHud.bottomRight() || CinderNotifications.hasEntries())
            }
        }
        ClientTickEvents.START_CLIENT_TICK.register { dev.cinder.fabric.effects.AttackInputTracker.beginTick() }
        val runtime = FabricVisualRuntime(core.registry)
        ClientTickEvents.END_CLIENT_TICK.register { dev.cinder.fabric.effects.EspShaderRuntime.tick() }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (client.currentScreen?.javaClass == net.minecraft.client.gui.screen.TitleScreen::class.java) {
                client.setScreen(dev.cinder.fabric.menu.CinderTitleScreen())
            }
            while (open.wasPressed()) {
                val current = client.currentScreen
                when {
                    current is CinderOverlay -> if (!capturingInput(current)) dismissOverlay(client, current)
                    current == null || client.world != null -> client.setScreen(dropdown(current))
                }
            }
            for ((id, binding) in bindings) {
                val settings = core.modules.getValue(id)
                while (binding.wasPressed()) {
                    if (client.currentScreen == null && client.world != null) {
                        if (id == "inspect") runtime.triggerInspect()
                        else settings.enabled = !settings.enabled
                    }
                }
            }
            val captures = when (val screen = client.currentScreen) {
                is CinderClickGui -> screen.capturesKeyboard()
                is dev.cinder.dropdown.client.ui.DropdownScreen -> screen.capturesKeyboard()
                else -> null
            }
            InvMoveModule.setClickGuiMovementAllowed(captures == false)
            runtime.tick(client)
        }
        LoggerFactory.getLogger("Cinder").info("Cinder initialized with {} modules", core.modules.size)
    }
}

