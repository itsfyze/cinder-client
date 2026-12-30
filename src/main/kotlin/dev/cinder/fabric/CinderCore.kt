package dev.cinder.fabric

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dev.cinder.visuals.VisualContext
import dev.cinder.visuals.VisualEvent
import dev.cinder.visuals.VisualModule
import dev.cinder.visuals.VisualRenderer
import dev.cinder.visuals.VisualRegistry
import dev.cinder.visuals.CinderFriends
import dev.cinder.visuals.AimAssistModule
import dev.cinder.visuals.PlayerEspModule
import com.google.gson.JsonArray
import java.lang.reflect.Modifier
import java.nio.file.Path
import java.util.UUID

class CinderCore {
    internal companion object {
        val compatibleMissingModules = setOf("creamy_keys","step_tiles","clear_view","anti_vanish","animated_typing","custom_glint_v2","fly_speed", "entity_speed", "no_jump_delay", "trident_boost", "speed", "high_jump", "step", "fast_break", "no_fall", "fast_use", "spider", "jesus", "boat_no_clip", "vehicle_fly", "elytra_fly",
            "xray", "freecam", "freelook", "skin_changer", "other_player_skin_changer",
            "name_changer", "other_player_name_changer", "fly", "reach", "mace_hud", "trajectory_preview", "block_entity_finder", "storage_finder", "spawner_beam", "block_discovery", "block_survey", "light_survey", "shaft_survey", "coord_snapper", "fps_optimizer", "weather_notifier", "chunk_finder", "light_finder", "seed_chunk_finder", "tunnel_hole_esp", "block_notifier", "block_esp", "light_debug", "motion_scanner", "suspicious_esp", "chunk_scanner", "sus_chunks", "activity_chunks", "activity_inspector", "bedrock_void_esp", "render_distance_toggle", "aspect", "cave_analyzer", "cave_sus")
    }

    internal val registry = VisualRegistry.create()
    val friends = CinderFriends()
    init {
        (registry.get("aim_assist") as AimAssistModule).setFriends(friends)
        (registry.get("player_esp") as PlayerEspModule).setFriends(friends)
        (registry.get("tracers") as dev.cinder.visuals.TracersModule).setFriends(friends)
        dev.cinder.basefinding.parity.compat.ParityHost.setFriends(friends)
    }
    val modules = registry.all().associate { it.id() to ModuleSettings(it, CinderCategory.forVisualModule(it.id()), registry) }
    val categories = CinderCategory.entries.toList()
    private val categoryModules = modules.values.groupBy { it.category }

    fun modulesIn(category: CinderCategory): List<ModuleSettings> =
        if (category == CinderCategory.BASE_FINDER) CinderCategory.baseFindingOrder.map(modules::getValue)
        else categoryModules[category].orEmpty()

    var layout = JsonObject()
        private set
    private var document = JsonObject()

    fun load(path: Path) {
        if (!java.nio.file.Files.exists(path)) return
        applySnapshot(CinderConfigFiles.parse(CinderConfigFiles.read(path)))
    }

    /** Apply a validated profile to the same live instances used by HUD, GUI and visual modules. */
    fun applySnapshot(parsed: JsonObject) {
        val states = parsed.get("modules")?.takeIf { it.isJsonObject }?.asJsonObject?.separateSprintTaps()
        // Fabric.13 persisted defaults that looked like broken modules. Migrate only
        // unchanged legacy presets; leave any customized combinations untouched.
        if ((parsed.get("schema")?.takeIf { it.isJsonPrimitive }?.asInt ?: 1) < 2) {
            fun fields(id: String) = states?.get(id)?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject
            fun legacyInt(id: String, field: String, old: Int, replacement: Int) {
                val state = fields(id) ?: return
                if (state.get(field)?.takeIf { it.isJsonPrimitive }?.asInt == old) state.addProperty(field, replacement)
            }
            legacyInt("no_slow", "slowPercent", 80, 0)
            val safe = fields("safe_walk")
            if (safe != null && listOf("blocksOnly", "lookDown", "backwardOnly").all {
                    safe.get(it)?.takeIf { value -> value.isJsonPrimitive }?.asBoolean == true
                }) {
                listOf("blocksOnly", "lookDown", "backwardOnly").forEach { safe.addProperty(it, false) }
            }
            val keep = fields("keep_sprint")
            if (keep?.get("slowPercent")?.asInt == 40 && keep.get("stopSprint")?.asBoolean == true) {
                keep.addProperty("slowPercent", 0)
                keep.addProperty("stopSprint", false)
            }
            val invMove = fields("inv_move")
            if (invMove?.get("onlyClickGui")?.asBoolean == true) invMove.addProperty("onlyClickGui", false)
        }
        for ((id, settings) in modules) {
            // Fabric.56: Forge Clicker is now the only Left Clicker.
            // Prefer its old settings over the removed legacy left-clicker settings.
            val original = if (id == "left_clicker")
                states?.get("forge_clicker")?.takeIf { it.isJsonObject } ?: states?.get(id)
            else states?.get(id)
            val state = original?.takeIf { it.isJsonObject }?.asJsonObject
            val enabled = state?.get("enabled")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean ?: settings.defaultEnabled
            if (!enabled) settings.enabled = false
            settings.resetSettings(false)
            if (state != null) settings.restore(state)
            else dev.cinder.basefinding.parity.compat.LegacyBridge.settingsChanged(id)
            settings.enabled = enabled
        }
        friends.replace(parsed.get("friends")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { value ->
                when {
                    value.isJsonPrimitive && value.asJsonPrimitive.isString -> CinderFriends.Entry(value.asString, null)
                    value.isJsonObject -> {
                        val entry = value.asJsonObject
                        val name = entry.get("name")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
                        val uuid = entry.get("uuid")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
                            ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                        if (name != null && uuid != null) CinderFriends.Entry(name, uuid) else null
                    }
                    else -> null
                }
            }.orEmpty())
        friends.middleClick = parsed.get("middleClickFriends")?.takeIf {
            it.isJsonPrimitive && it.asJsonPrimitive.isBoolean
        }?.asBoolean ?: true
        val incoming = parsed.get("layout")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        mergeJson(layout, incoming)
        dev.cinder.basefinding.parity.gui.ParityNotificationHud.ensureDefaults()
        document = parsed.deepCopy()
    }

    private fun mergeJson(current: JsonObject, incoming: JsonObject) {
        for (key in current.keySet().toList()) if (!incoming.has(key)) current.remove(key)
        for ((key, value) in incoming.entrySet()) {
            val previous = current.get(key)
            if (value.isJsonObject && previous != null && previous.isJsonObject)
                mergeJson(previous.asJsonObject, value.asJsonObject)
            else current.add(key, value.deepCopy())
        }
    }

    /** Capture every Cinder setting without touching the player's existing config file. */
    fun snapshot(): JsonObject {
        val result = document.deepCopy()
        val states = result.get("modules")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        for ((id, settings) in modules) {
            val state = states.get(id)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
            settings.write(state)
            states.add(id, state)
        }
        // Removed module ID must not reappear in saved settings.
        states.remove("forge_clicker")
        states.remove("bridge_assist")
        result.addProperty("schema", 2)
        result.add("modules", states)
        val friendNames = JsonArray()
        for (entry in friends.snapshot()) {
            if (entry.uuid() == null) friendNames.add(entry.name())
            else friendNames.add(JsonObject().apply {
                addProperty("name", entry.name())
                addProperty("uuid", entry.uuid().toString())
            })
        }
        result.addProperty("middleClickFriends", friends.middleClick)
        result.add("friends", friendNames)
        result.add("layout", layout.deepCopy())
        return result
    }

    internal fun defaultsSnapshot(): JsonObject = JsonObject().apply {
        addProperty("schema", 2)
        addProperty("middleClickFriends", true)
        add("friends", JsonArray())
        add("layout", JsonObject().apply { add("baseFindingNotifications", dev.cinder.basefinding.parity.gui.ParityNotificationHud.defaults()) })
        add("modules", JsonObject().apply {
            for ((id, module) in modules) add(id, JsonObject().also { module.write(it, useDefaults = true) })
        })
    }

    fun save(path: Path) {
        CinderConfigFiles.write(path, snapshot().toString())
    }

    fun tick(context: VisualContext, renderer: VisualRenderer) = registry.tick(context, renderer)
    fun render(context: VisualContext, renderer: VisualRenderer) = registry.frame(context, renderer)
    fun dispatch(event: VisualEvent, context: VisualContext, renderer: VisualRenderer) = registry.event(event, context, renderer)
    fun resetWorld() = registry.reset()
}

class ModuleSettings internal constructor(private val module: VisualModule, val category: CinderCategory,
    private val registry: VisualRegistry) {
    private val fields = module.javaClass.fields.filter {
        !Modifier.isStatic(it.modifiers) && !Modifier.isFinal(it.modifiers) &&
            (it.type == Boolean::class.javaPrimitiveType || it.type == Int::class.javaPrimitiveType ||
                it.type == Float::class.javaPrimitiveType || it.type == Double::class.javaPrimitiveType || it.type.isEnum || it.type == String::class.java) &&
            it.name != "targetEntityId" && it.name != "suggestedKey"
    }.associateBy { it.name }
    internal val defaultEnabled = module.enabled()
    private val defaults = fields.mapValues { it.value.get(module) }
    val keys: Set<String> get() = fields.keys
    internal fun defaultValue(name: String): Any = defaults.getValue(name)
    val id: String get() = module.id()
    var enabled: Boolean
        get() = module.enabled()
        set(value) { module.setEnabled(value) }

    fun reset() {
        enabled = false
        (module as? dev.cinder.visuals.SprintTapModule)?.clear()
        resetSettings()
    }

    fun resetSettings(synchronize: Boolean = true) {
        defaults.forEach { (name, value) -> fields.getValue(name).set(module, value) }
        if (synchronize) dev.cinder.basefinding.parity.compat.LegacyBridge.settingsChanged(id)
    }

    fun options(name: String): List<String> {
        val current = value(name)
        return when (current) {
            is Enum<*> -> fields.getValue(name).type.enumConstants.map { (it as Enum<*>).name }
            is String -> if (textField(name) == null) listOf("Low", "Balanced", "High") else emptyList()
            else -> emptyList()
        }
    }

    fun range(name: String): ClosedFloatingPointRange<Double> {
        val base = (defaults.getValue(name) as Number).toDouble()
        if (id == "particle_multiplier" && name == "multiplier") return 1.0..5.0
        effectiveBounds(name)?.let { return it }
        if(id=="creamy_keys") when(name) { "cooldown"->return 0.0..300.0; "volume"->return 10.0..100.0 }
        if(id=="step_tiles" && name=="duration")return 300.0..5000.0
        if(id=="animated_typing") when(name) { "speed"->return 60.0..500.0; "slide"->return 0.0..10.0 }
        if(id=="custom_glint_v2") when(name) {
            "glintSpeed","glintStrength"->return 0.0..100.0
            "itemWidth"->return 1.0..8.0
            "itemGlow"->return 0.0..10.0
        }
        if (name in setOf("chunkAlpha", "colorAlpha", "busyAlpha") || dev.cinder.basefinding.parity.compat.LegacyBridge.owns(id) && name.endsWith("ColorAlpha") || dev.cinder.basefinding.parity.compat.LegacyBridge.owns(id) && name.startsWith("color") && name.endsWith("Alpha")) return 0.0..255.0
        if (id == "player_esp") when (name) {
            "cooldown" -> return 0.0..300.0
            "distance" -> return 1.0..224.0
            "lineWidth" -> return 1.0..5.0
            "fillOpacity" -> return 0.0..1.0
            "outlineWidth" -> return 1.0..10.0
        }
        if (id == "tracers") when (name) {
            "distance" -> return 0.0..256.0
            "distanceOffscreen" -> return 0.0..500.0
            "sizeOffscreen" -> return 2.0..50.0
            "blinkOffscreenSpeed" -> return 1.0..15.0
        }
        if (id in setOf("block_entity_finder", "storage_finder") && name == "range") return 16.0..256.0
        if (id == "storage_finder" && name == "maxYLevel") return -64.0..319.0
        if (id == "storage_finder" && name == "highlightAlpha") return 0.0..255.0
        if (id in setOf("spawner_beam", "bedrock_void_esp") && name == "beamHeight") return 10.0..320.0
        if (id == "spawner_beam" && name == "beamWidth") return 1.0..10.0
        if (id == "chunk_scanner" && name == "spreadRadius") return 0.0..16.0
        if (id == "chunk_scanner" && name == "sensitivity") return 2.0..5.0
        if (id == "activity_chunks") when (name) {
            "holeDistance" -> return 0.0..8.0
            "sensitivity" -> return 1.0..500.0
            "simulationDistance" -> return 2.0..16.0
            "height" -> return -64.0..320.0
            "fillIntensity" -> return 5.0..100.0
        }
        if (id == "sus_chunks") when (name) {
            "belowY" -> return -48.0..128.0
            "threshold" -> return 2.0..40.0
            "areaSize", "serverArea", "fuzz" -> return 0.0..4.0
            "markerY", "yLevel" -> return -64.0..320.0
            "maxDistance" -> return 4.0..128.0
            "beamHeight" -> return 8.0..320.0
            "boxHeight" -> return 1.0..64.0
            "opacity" -> return 10.0..100.0
            "lineWidth" -> return 0.5..6.0
        }
        if (id == "activity_inspector") when (name) {
            "remember", "window" -> return 1.0..30.0
            "trailLength" -> return 5.0..120.0
            "belowY" -> return -64.0..64.0
            "minHits" -> return 2.0..100.0
            "ownRadius" -> return 0.0..6.0
            "renderY" -> return -64.0..320.0
            "beamCount" -> return 1.0..10.0
        }
        if (id == "motion_scanner") {
            when (name) {
                "sensitivity" -> return 2.0..80.0
                "memory" -> return 10.0..600.0
                "ignoreNearMe" -> return 0.0..96.0
                "cooldown" -> return 10.0..900.0
            }
        }
        if (id == "suspicious_esp") {
            when (name) {
                "deepslateMinY", "deepslateMaxY" -> return -64.0..320.0
                "kelpThreshold" -> return 1.0..50.0
            }
        }
        if (id == "light_debug" && name == "minLight") return 1.0..15.0
        if (id == "light_debug" && name == "renderRadius") return 1.0..16.0
        if (id == "chunk_scanner" && name == "spreadRadius") return 0.0..16.0
        if (id == "chunk_scanner" && name == "sensitivity") return 2.0..5.0
        if (id == "activity_chunks") when (name) {
            "holeDistance" -> return 0.0..8.0
            "sensitivity" -> return 1.0..500.0
            "simulationDistance" -> return 2.0..16.0
            "height" -> return -64.0..320.0
            "fillIntensity" -> return 5.0..100.0
        }
        if (id == "sus_chunks") when (name) {
            "belowY" -> return -48.0..128.0
            "threshold" -> return 2.0..40.0
            "areaSize", "serverArea", "fuzz" -> return 0.0..4.0
            "markerY", "yLevel" -> return -64.0..320.0
            "maxDistance" -> return 4.0..128.0
            "beamHeight" -> return 8.0..320.0
            "boxHeight" -> return 1.0..64.0
            "opacity" -> return 10.0..100.0
            "lineWidth" -> return 0.5..6.0
        }
        if (id == "activity_inspector") when (name) {
            "remember", "window" -> return 1.0..30.0
            "trailLength" -> return 5.0..120.0
            "belowY" -> return -64.0..64.0
            "minHits" -> return 2.0..100.0
            "ownRadius" -> return 0.0..6.0
            "renderY" -> return -64.0..320.0
            "beamCount" -> return 1.0..10.0
        }
        if (id == "motion_scanner") {
            when (name) {
                "sensitivity" -> return 2.0..80.0
                "memory" -> return 10.0..600.0
                "ignoreNearMe" -> return 0.0..96.0
                "cooldown" -> return 10.0..900.0
            }
        }
        if (id == "suspicious_esp") {
            when (name) {
                "deepslateMinY", "deepslateMaxY" -> return -64.0..320.0
                "kelpThreshold" -> return 1.0..50.0
            }
        }
        if (id == "light_debug" && name == "minLight") return 1.0..15.0
        if (id == "light_debug" && name == "fillOpacity") return 0.0..100.0
        if (id == "block_esp" && name == "range") return 16.0..2048.0
        if (id == "block_esp" && name == "lineWidth") return 0.5..5.0
        if (id == "block_esp" && name == "boxSize") return 0.1..2.0
        if (id == "block_esp" && name == "fillAlpha") return 0.0..1.0
        if (id == "block_notifier" && name == "minCount") return 1.0..64.0
        if (id == "seed_chunk_finder" && name == "renderY") return -64.0..320.0
        if (id == "tunnel_hole_esp" && name == "minDepth") return 1.0..20.0
        if (id == "cave_analyzer") return when (name) {
            "wallsFromY", "wallsDownToY" -> -64.0..320.0
            "wallAlpha", "opacity" -> 5.0..100.0
            "wallRangeChunks" -> 2.0..32.0
            "radius" -> 32.0..96.0
            "belowY" -> -60.0..320.0
            "smallest", "closestFrom" -> 1.0..7.0
            "most" -> 1.0..16.0
            "shortest" -> 8.0..40.0
            "beamRange" -> 32.0..512.0
            "labelRange" -> 16.0..256.0
            "scale" -> 0.5..2.0
            else -> 0.0..maxOf(2.0, base * 3)
        }
        if (id == "chunk_finder" && name == "mergeRadius") return 1.0..8.0
        if (id == "cave_sus") return when (name) {
            "belowY" -> -60.0..7.0
            "minLength" -> 6.0..40.0
            "minShaft" -> 5.0..40.0
            "clusterRatio" -> 40.0..100.0
            "dripLength" -> 3.0..12.0
            "soundTime" -> 5.0..120.0
            "threshold" -> 2.0..40.0
            "range" -> 2.0..64.0
            "opacity" -> 10.0..100.0
            else -> 0.0..maxOf(2.0, base * 3)
        }
        if (id == "light_finder") return when (name) {
            "maxY" -> -64.0..320.0
            "minLight" -> 1.0..15.0
            "range" -> 1.0..32.0
            "maxBlocks" -> 100.0..100000.0
            "updateInterval" -> 1.0..200.0
            else -> 0.0..16777215.0
        }
        if (usesBaseFinderSettingRules() && name == "range") return 16.0..128.0
        if (id == "block_discovery" && name == "surveyChunksPerTick") return 1.0..4.0
        if (id == "block_discovery" && name == "notificationIntervalTicks") return 1.0..200.0
        if (id.isSprintTap()) return when (name) {
            "minDelay", "maxDelay" -> 0.0..2000.0
            "minHoldTicks", "maxHoldTicks" -> 1.0..20.0
            "cooldownMin", "cooldownMax" -> 0.0..10000.0
            "chance" -> 0.0..100.0
            "maxRange" -> 1.0..6.0
            "targetConeDeg" -> 1.0..360.0
            "minSpeed" -> 0.0..1.0
            "minSprintTicks" -> 0.0..100.0
            else -> error("Unknown STap slider: $name")
        }
        if (id == "freelook") return when (name) {
            "distance" -> 1.0..50.0
            "smoothness" -> 0.0..10.0
            else -> error("Unknown Freelook slider: $name")
        }
        if (id == "freecam") return when (name) {
            "speed" -> 0.1..50.0
            "verticalSpeed" -> 0.2..5.0
            "chunkDistance" -> 2.0..32.0
            else -> error("Unknown Freecam slider: $name")
        }
        if (id == "fly_speed") return when (name) {
            "elytraSpeed" -> 15.0..150.0
            "acceleration" -> 1.0..30.0
            "creativeSpeed" -> 100.0..1000.0
            else -> base..base
        }
        if (id == "entity_speed" && name == "horizontalSpeed") return 0.0..50.0
        if (id == "no_jump_delay") return if (name == "variance") 0.0..4.0 else 0.0..9.0
        if (id == "speed" && name == "vanillaSpeed") return 0.0..20.0
        if (id == "speed" && name == "strafeSpeed") return 0.0..3.0
        if (id == "reach" && name in setOf("entityExtra","blockExtra")) return 0.0..30.0
        if (id == "fly" && name == "flySpeed") return 0.0..10.0
        if (id == "fly") return when (name) {
            "smoothingStrength" -> 0.0..1.0
            else -> 0.25..3.0
        }
        if (id == "fps_optimizer" && name == "scanBudgetMs") return 0.5..8.0
        if (id == "reach") return 0.5..16.0
        if (id == "trident_boost" && name == "boost") return 0.1..10.0
        if (id == "spider" && name == "climbSpeed") return 0.0..10.0
        if (id == "jesus" && name.endsWith("DipFallHeight")) return 1.0..255.0
        if (id == "boat_no_clip") return when (name) {
            "verticalSpeed" -> 0.0..20.0
            "fallSpeed" -> 0.0..10.0
            else -> 0.0..50.0
        }
        if (id == "vehicle_fly") return if (name == "verticalSpeed") 1.0..60.0 else 1.0..100.0
        if (id == "elytra_fly") return when (name) {
            "fallMultiplier" -> 0.0..2.0
            "accelerationStep" -> 0.1..5.0
            "crashLookAhead" -> 1.0..15.0
            "pitch40LowerBounds", "pitch40UpperBounds" -> -128.0..360.0
            "pitch40RotateSpeedUp" -> 1.0..20.0
            "pitch40RotateSpeedDown" -> 0.5..2.0
            "yaw" -> 0.0..360.0
            "pitch" -> 0.0..90.0
            "restartDelay" -> 0.0..20.0
            "replaceDurability" -> 1.0..431.0
            "replenishSlot" -> 1.0..9.0
            "fireworkDelay" -> 1.0..20.0
            "minimumHeight" -> -128.0..260.0
            else -> 0.0..10.0
        }
        if (id == "fast_break") return if (name == "haste") 1.0..4.0 else 100.0..300.0
        if (id in setOf("speed", "high_jump", "step") && name == "multiplier") return 1.0..3.0
        if (id == "mace_hud" && name == "scale") return 0.6..2.0
        if (name in setOf("pathOpacity", "outlineOpacity")) return 0.0..1.0
        if (name == "maxPreviewDistance") return 8.0..96.0
        if (id == "trajectory_preview" && name == "lineWidth") return 1.0..6.0
        if (id == "bedrock_void_esp" && name == "opacity") return 0.0..255.0
        if (id == "render_distance_toggle" && name == "lowDistance") return 2.0..32.0
        if (id == "render_distance_toggle" && name == "resetY") return -64.0..320.0
        if (id == "xray" && name == "opacity") return 0.0..100.0
        return when (name) {
            "minCps", "maxCps" -> 1.0..60.0
            "fov" -> if (id == "aim_assist") 0.0..360.0 else 10.0..360.0
            "speed" -> if (id == "aim_assist") 0.0..30.0 else 0.0..maxOf(2.0, base * 3)
            "strength" -> if (id == "aim_assist") 0.0..100.0 else 0.0..maxOf(2.0, base * 3)
            "speedYaw", "speedPitch" -> 5.0..100.0
            "complimentYaw", "complimentPitch" -> 2.0..97.0
            "smoothness" -> 1.0..100.0
            "pitchOffset", "verticalOffset" -> -2.0..2.0
            "switchCooldownMs" -> 0.0..500.0
            "visibilityGraceMs" -> 0.0..600.0
            "rightClickDelayMs" -> 0.0..500.0
            "hitSelectHurtTick" -> 1.0..10.0
            "aimPointVariation" -> 0.0..0.45
            "aimPointIntervalMs" -> 100.0..2500.0
            "jitterYawDegrees", "jitterPitchDegrees" -> 0.0..0.75
            "jitterIntervalMs" -> 50.0..2000.0
            "fadeTimeSeconds" -> 1.0..10.0
            "hudScale" -> 0.5..2.0
            "backgroundOpacity" -> 0.0..1.0
            "x", "y" -> 0.0..2000.0
            "scale" -> if (id in setOf("name_tags", "tnt_timer", "armor_status", "bedwars_team_hud")) 0.5..2.5 else 0.0..maxOf(2.0, base * 3)
            "motion" -> if (id == "fall_speed") 0.0..8.0 else 0.0..maxOf(2.0, base * 3)
            "customLowering" -> 0.0..60.0
            "maxDelayMs", "restoreDelayMs" -> 0.0..2000.0
            "delayTicks" -> if (id == "auto_place") 1.0..30.0 else 0.0..4.0
            "projectileDelayTicks" -> 0.0..4.0
            "cooldownTicks" -> 0.0..40.0
            "outlineWidth" -> 1.0..10.0
            "lineWidth" -> if (id == "hand_shader") 0.2..9.0 else 0.0..maxOf(2.0, base * 3)
            "fillOpacity" -> 0.0..1.0
            "glowMultiplier" -> 0.0..10.0
            "waitMs" -> 0.0..5000.0
            "glideMs" -> 1.0..5000.0
            "assistRange" -> 1.0..40.0
            "minShiftMs", "maxShiftMs" -> 0.0..280.0
            "slowPercent" -> 0.0..100.0
            "minimumPitch", "maximumPitch" -> 0.0..90.0
            "opacity" -> if (id == "low_fire") 0.0..100.0 else 0.0..maxOf(base, 1.0)
            "timeTicks", "customTime" -> 0.0..23999.0
            "durationMs" -> 50.0..5000.0
            "distance" -> if (id == "aim_assist") 1.0..10.0 else 1.0..512.0
            "fogEnd", "fadeDistance", "range" -> if (id == "aim_assist" && name == "range") 0.0..10.0 else 1.0..512.0
            "density" -> 0.0..2000.0
            "amount", "limit" -> 1.0..200.0
            "fill", "stars", "skySoftness", "waterOpacity", "nearFade", "surfaceFade" -> 0.0..maxOf(base, 1.0)
            else -> 0.0..maxOf(2.0, base * 3)
        }
    }

    private fun effectiveBounds(name: String): ClosedFloatingPointRange<Double>? = when (id) {
        "aspect" -> if (name == "ratio") 0.5..8.0 else null
        "tnt_timer" -> if (name == "distance") 1.0..128.0 else null
        "item_alert" -> when (name) {
            "distance" -> 1.0..128.0
            "durationMs" -> 500.0..5000.0
            else -> null
        }
        "armor_status", "bedwars_team_hud" -> if (name == "scale") 0.5..2.0 else null
        "breadcrumbs" -> when (name) {
            "lineWidth" -> 0.5..6.0
            "maxPoints" -> 50.0..1500.0
            "fadeTime" -> 1.0..15.0
            else -> null
        }
        else -> null
    }

    private fun previousBounds(name: String): ClosedFloatingPointRange<Double>? = when (id) {
        "tnt_timer", "item_alert" -> when (name) {
            "distance" -> 1.0..512.0
            "durationMs" -> if (id == "item_alert") 50.0..5000.0 else null
            else -> null
        }
        "armor_status", "bedwars_team_hud" -> if (name == "scale") 0.5..2.5 else null
        "breadcrumbs" -> when (name) {
            "lineWidth" -> 0.0..6.0
            "maxPoints" -> 0.0..1500.0
            "fadeTime" -> 0.0..15.0
            else -> null
        }
        else -> null
    }
    private fun usesBaseFinderSettingRules() =
        category == CinderCategory.BASE_FINDER && id != "player_esp" && id != "tracers"

    fun allowsNaturalColor(name: String) = id == "xray" && name.endsWith("Color")

    fun isRgbSetting(name: String) = (id=="step_tiles" && name=="color") || (id=="custom_glint_v2" && name=="itemColor") || allowsNaturalColor(name) || id == "player_esp" && name == "friendColor" ||
        id == "block_effects" && name == "outlineColor" || id == "mace_hud" && name == "hudColor" ||
        id == "trajectory_preview" && name == "pathColor" || usesBaseFinderSettingRules() && (name.endsWith("color", ignoreCase = true) || (name.startsWith("color") && !name.endsWith("Alpha")))

    fun textField(name: String): dev.cinder.visuals.IdentityCosmetics.Field? =
        dev.cinder.visuals.IdentityCosmetics.field(module, name)

    fun visible(name: String): Boolean {
        if (module is PlayerEspModule) {
            val box = module.mode == PlayerEspModule.Mode.BOX
            val wire = module.mode == PlayerEspModule.Mode.WIREFRAME
            val twoD = module.mode == PlayerEspModule.Mode.TWO_D
            val shader = module.mode == PlayerEspModule.Mode.SHADER
            val glow = module.mode == PlayerEspModule.Mode.GLOW
            return when (name) {
                "showName", "showHealth" -> false // Retained legacy fields; labels are not dispatched by these modes.
                "outlineWidth", "glowMultiplier" -> shader
                "shapeMode" -> !glow
                "fillOpacity" -> !glow && module.shapeMode != PlayerEspModule.ShapeMode.LINES
                "lineWidth" -> (box || wire) && module.shapeMode != PlayerEspModule.ShapeMode.SIDES
                "distanceColor", "tracers" -> box
                "throughWalls" -> box || wire || twoD
                "friendColor" -> module.friendColorEnabled
                "cooldown" -> module.notify
                else -> true
            }
        }
        if(id=="creamy_keys" && name=="movementKeys")return value("inGame")==true
        if(id=="step_tiles" && name in setOf("color","colorAlpha"))return value("colorMode")==dev.cinder.expansion.source.StepTiles.ColorMode.Custom
        if(id=="custom_glint_v2") {
            if(name in setOf("matchSky","itemWidth","itemGlow"))return value("itemAura")==true
            if(name=="itemRainbow")return value("itemAura")==true && value("matchSky")==false
            if(name in setOf("itemColor","itemColorAlpha"))return value("itemAura")==true && value("matchSky")==false && value("itemRainbow")==false
        }
        if(id=="auto_jump" && name=="cooldownTicks") return value("cooldownMode")==dev.cinder.visuals.AutoJumpModule.CooldownMode.TICKS
        if(id=="bridger") when(name) {
            "minShiftMs","maxShiftMs" -> return value("mode")==dev.cinder.visuals.BridgerModule.Mode.LEGACY
            "minimumPitch","maximumPitch" -> return value("lookDown")==true
            "selection","restoreSlot" -> return value("autoSwitch")==true
            "countMode" -> return value("showBlockCount")==true
        }
        if(id=="aim_assist" && name=="mobSelection")return value("targetMobs")==true
        if (id == "fly" && name == "flySpeed") return value("mode") != dev.cinder.visuals.FlyModule.Mode.LegacyGranted
        if (id == "fly" && name == "velocityNoSneak") return value("mode") == dev.cinder.visuals.FlyModule.Mode.Velocity
        if (id == "fly" && name == "smoothingStrength" && value("smoothMovement") != true) return false
        if (id == "fly" && name in setOf("horizontalSpeed","verticalSpeed","sprintMultiplier","smoothMovement","smoothingStrength"))
            return value("mode") == dev.cinder.visuals.FlyModule.Mode.LegacyGranted
        if (id == "fast_break" && name == "haste") return value("mode") == dev.cinder.visuals.LocalAttributeModules.FastBreak.Mode.Haste
        if (id == "fast_break" && name == "speedPercent") return value("mode") == dev.cinder.visuals.LocalAttributeModules.FastBreak.Mode.Damage
        if (id == "fly_speed" && name in setOf("elytraSpeed","acceleration","holdForward")) return value("elytraBoost") == true
        if (id == "fly_speed" && name == "creativeSpeed") return value("creativeFlight") == true
        if (id == "speed") {
            val mode = value("mode") as dev.cinder.visuals.LocalAttributeModules.Speed.Mode
            val legacy = mode == dev.cinder.visuals.LocalAttributeModules.Speed.Mode.LegacyAttribute
            when (name) {
                "multiplier" -> return legacy
                "vanillaSpeed", "onlyOnGround" -> return mode == dev.cinder.visuals.LocalAttributeModules.Speed.Mode.Vanilla
                "strafeSpeed" -> return mode == dev.cinder.visuals.LocalAttributeModules.Speed.Mode.Strafe
                "inLiquids", "whenSneaking" -> return !legacy
            }
        }
        if (id == "reach" && name in setOf("entityExtra","blockExtra","entityInteractionDistance","blockInteractionDistance"))
            return (name in setOf("entityExtra","blockExtra")) == (value("mode") == dev.cinder.visuals.ReachModule.Mode.Extra)

        if (id == "freecam" && name == "scrollResets") return value("scrollSpeed") == true
        if (id == "block_entity_finder" && name in setOf("color","throughWalls")) return false
        if (id == "storage_finder" && name in setOf("color","throughWalls","perTypeColors","openedColor")) return false
        if (id == "spawner_beam" && name == "range") return false
        if (id in setOf("block_esp","light_debug","block_notifier") && name == "shapeMode") return false
        if (id == "tracers" && name in setOf("origin","lineWidth","throughWalls","rainbow","redshiftWithDistance")) return false
        dev.cinder.basefinding.parity.compat.LegacyBridge.settingVisible(id, name)?.let { return it }
        if (id == "block_entity_finder") {
            if (name == "color" || name == "throughWalls") return false
            val group = name.removeSuffix("Alpha").removeSuffix("Color")
            if (name != group && group in setOf("storage","utility","furnaces","signs","beds","banners","heads","workshop","natural")) return value(group) == true
        }
        if (id == "storage_finder") {
            if (name in setOf("color", "throughWalls", "perTypeColors", "openedColor")) return false
            val group = name.removeSuffix("Color")
            if (name != group && group in setOf("chest","trappedChest","enderChest","shulkerBox","barrel","spawner","hopper","furnace")) return value(group) == true
        }
        if (id == "spawner_beam" && name == "range") return false
        if (id == "bedrock_void_esp" && name == "beamHeight") return value("beam") == true
        if (id == "block_esp" && name == "shapeMode") return false
        if (id == "activity_inspector") {
            if (name in setOf("ignoreNpcs","remember","boxes","trails","lastSeenBeams","notifyPlayers","playerColor","playerColorAlpha","approachingColor","approachingColorAlpha")) return value("players") == true
            if (name == "trailLength") return value("players") == true && value("trails") == true
            if (name == "beamCount") return value("underground") == true && value("beams") == true
            if (name in setOf("belowY","minHits","window","ownRadius","ignoreOwnAreas","notifyUnderground","squares","renderY","beams","lowColor","lowColorAlpha","highColor","highColorAlpha")) return value("underground") == true
        }
        if (id == "motion_scanner" && name in setOf("cooldown","chat")) return value("notify") == true
        if (id == "activity_chunks") {
            if (name.startsWith("count")) return value("customEvidence") == true
            if (name == "holeDistance") return value("holeFilter") == true
            if (name == "height") return value("followMyHeight") != true
        }
        if (id == "chunk_scanner") {
            if (name == "seed" || name == "advancedScanner") return false
            if (name == "sound") return value("notifications") == true
        }
        if (module is dev.cinder.visuals.TracersModule) {
            val lines = module.style == dev.cinder.visuals.TracersModule.Style.Lines
            when (name) {
                "origin", "target", "stem", "lineWidth", "throughWalls" -> return lines
                "distanceOffscreen", "sizeOffscreen", "blinkOffscreen" -> return !lines
                "blinkOffscreenSpeed" -> return !lines && module.blinkOffscreen
                "friendOverride" -> return module.distanceColors && !module.ignoreFriends
                "friendColor" -> return !module.ignoreFriends
                "teamColors" -> return module.players && !module.distanceColors
                "animalsColor" -> return module.animals
                "waterAnimalsColor" -> return module.waterAnimals
                "monstersColor" -> return module.monsters
                "ambientColor" -> return module.ambient
                "miscColor" -> return module.misc
            }
        }
        if (module is dev.cinder.visuals.ElytraFlyModule) {
            val vanilla = module.mode == dev.cinder.visuals.ElytraFlyModule.Mode.Vanilla
            val pitch40 = module.mode == dev.cinder.visuals.ElytraFlyModule.Mode.Pitch40
            val bounce = module.mode == dev.cinder.visuals.ElytraFlyModule.Mode.Bounce
            return when (name) {
                "autoTakeOff", "fallMultiplier", "horizontalSpeed", "verticalSpeed", "acceleration", "autoPilot" -> vanilla
                "accelerationStep", "accelerationStart" -> vanilla && module.acceleration
                "stopInWater", "autoHover", "noCrash" -> !bounce
                "crashLookAhead" -> !bounce && module.noCrash
                "pitch40LowerBounds", "pitch40UpperBounds", "pitch40RotateSpeedUp", "pitch40RotateSpeedDown" -> pitch40
                "autoJump", "yawLock", "pitchLock", "restart", "sprintConstantly", "manualTakeoff" -> bounce
                "yaw" -> bounce && module.yawLock == dev.cinder.visuals.ElytraFlyModule.YawLock.Simple
                "pitch" -> bounce && module.pitchLock
                "restartDelay" -> bounce && module.restart
                "replaceDurability" -> module.elytraReplace
                "replenishSlot" -> module.replenishFireworks
                "useFireworks", "minimumHeight" -> vanilla && module.autoPilot
                "fireworkDelay" -> vanilla && module.autoPilot && module.useFireworks
                else -> true
            }
        }
        if (module is dev.cinder.visuals.JesusModule) {
            val solid = dev.cinder.visuals.JesusModule.FluidMode.Solid
            when (name) {
                "dipIfBurning", "waterDipOnSneak", "waterDipOnFall" -> return module.waterMode == solid
                "waterDipFallHeight" -> return module.waterMode == solid && module.waterDipOnFall
                "dipIfResistant", "lavaDipOnSneak", "lavaDipOnFall" -> return module.lavaMode == solid
                "lavaDipFallHeight" -> return module.lavaMode == solid && module.lavaDipOnFall
            }
        }
        if (module is dev.cinder.visuals.SkinChangerModule) when (name) {
            "skinFile" -> return module.skinSource == dev.cinder.visuals.SkinChangerModule.Source.LocalPng
            "skinUsername" -> return module.skinSource == dev.cinder.visuals.SkinChangerModule.Source.Username
        }
        if (name == "selectedPlayers") return value("applyTo") == dev.cinder.visuals.IdentityCosmetics.Scope.SelectedPlayers
        if (allowsNaturalColor(name)) return value(name.removeSuffix("Color")) == true
        if (id == "render_optimizer" && name == "shortenLoadingScreen") {
            return dev.cinder.fabric.mixin.CinderMixinPlugin.ownsLoadingFade()
        }
        if (module is dev.cinder.visuals.AmbienceModule) {
            return when (name) {
                "waterWaves", "waterSpeed", "waterReflection", "waterRefraction",
                "waterQuality" -> false
                "waterOpacity", "waterColor", "waterClarity", "waterFoam" -> module.water
                else -> true
            }
        }
        if (module is dev.cinder.visuals.PassiveChunkDetector.BlockEsp && name == "boxSize") return module.individualBoxes
        if (id == "cave_analyzer") {
            val walls = value("walls") == true
            val seedSource = value("wallSource") == dev.cinder.basefinding.cave.CaveAnalyzerModule.WallSource.SEED
            return when (name) {
                "worldSeed" -> walls && seedSource
                "wallSource", "wallBehindRock", "wallsFromY", "wallsDownToY", "wallAlpha",
                "wallRangeChunks", "wallTopColor", "wallBottomColor", "wallFluids" -> walls
                "shortest", "tunnelChat", "tunnelPath" -> value("tunnels") == true
                "beamRange", "closestColor", "caveColor", "tunnelColor" -> value("beams") == true
                "labelRange", "scale", "opacity" -> value("labels") == true
                else -> true
            }
        }
        if (id == "cave_sus") {
            return when (name) {
                "minLength", "wideTunnels" -> value("tunnels") == true
                "minShaft" -> value("shafts") == true
                "clusterRatio" -> value("amethyst") == true
                "dripLength" -> value("dripstone") == true
                "soundTime", "soundColor" -> value("sounds") == true
                "tunnelColor" -> value("showSegments") == true
                else -> true
            }
        }
        return true
    }

    fun value(name: String): Any = fields.getValue(name).get(module)

    private fun convert(name: String, value: JsonElement): Any? {
        val field = fields[name] ?: return null
        if (!value.isJsonPrimitive) return null
        val primitive = value.asJsonPrimitive
        return try {
            when (field.type) {
                Boolean::class.javaPrimitiveType -> primitive.takeIf { it.isBoolean }?.asBoolean
                Int::class.javaPrimitiveType -> primitive.takeIf { it.isNumber }?.asBigDecimal?.intValueExact()
                    ?.takeIf { !isRgbSetting(name) || it in 0..0xFFFFFF || it == -1 && allowsNaturalColor(name) }
                Float::class.javaPrimitiveType -> primitive.takeIf { it.isNumber }?.asFloat?.takeIf { it.isFinite() }
                Double::class.javaPrimitiveType -> primitive.takeIf { it.isNumber }?.asDouble?.takeIf { it.isFinite() }
                String::class.java -> primitive.takeIf { it.isString }?.asString?.takeIf {
                    if (id == "aim_assist" && name == "entities") dev.cinder.visuals.AimAssistModule.validEntityIds(it)
                    else textField(name)?.accepts(it) ?: (it in options(name))
                }
                else -> if (primitive.isString) field.type.enumConstants.firstOrNull { (it as Enum<*>).name == primitive.asString } else null
            }
        } catch (_: NumberFormatException) { null }
        catch (_: ArithmeticException) { null }
    }

    internal fun accepts(name: String, value: JsonElement): Boolean {
        val converted = convert(name, value) ?: return false
        if (id == "creamy_keys" && name == "volume" && converted is Number && converted.toDouble() in 10.0..250.0) return true
        if (id == "player_esp" && converted is Number) {
            if (name == "distance" && converted.toDouble() in 1.0..512.0) return true
            if (name == "lineWidth" && converted.toDouble() in 0.0..5.0) return true
        }
        if (converted !is Number || (name.endsWith("color", ignoreCase = true) || (name.startsWith("color") && !name.endsWith("Alpha")))) return true
        val limits = previousBounds(name) ?: range(name)
        val default = (defaults.getValue(name) as Number).toDouble()
        return converted.toDouble() in (minOf(default, limits.start) - 0.005)..(maxOf(default, limits.endInclusive) + 0.005)
    }

    fun update(name: String, value: JsonElement): Boolean {
        if (!accepts(name, value)) return false
        val raw = convert(name, value) ?: return false
        val converted = normalizeEffective(name, raw)
        if (module is dev.cinder.visuals.SprintTapModule && converted is Number) {
            if (!accepts(name, value)) return false
            val adjusted = when (name) {
                "minDelay" -> minOf(converted.toInt(), module.maxDelay)
                "maxDelay" -> maxOf(converted.toInt(), module.minDelay)
                "minHoldTicks" -> minOf(converted.toInt(), module.maxHoldTicks)
                "maxHoldTicks" -> maxOf(converted.toInt(), module.minHoldTicks)
                "cooldownMin" -> minOf(converted.toInt(), module.cooldownMax)
                "cooldownMax" -> maxOf(converted.toInt(), module.cooldownMin)
                else -> converted
            }
            fields.getValue(name).set(module, adjusted)
        } else fields.getValue(name).set(module, converted)
        dev.cinder.basefinding.parity.compat.LegacyBridge.settingsChanged(id)
        return true
    }

    private fun normalizeEffective(name: String, raw: Any): Any = when {
        id == "creamy_keys" && name == "volume" && raw is Int -> raw.coerceAtMost(100)
        id == "player_esp" && name == "distance" && raw is Float -> raw.coerceIn(1f, 224f)
        id == "player_esp" && name == "lineWidth" && raw is Float -> raw.coerceIn(1f, 5f)
        id == "trident_boost" && name == "boost" && raw is Float -> snapToDonorGrid(name, raw, 0.1f)
        id == "spider" && name == "climbSpeed" && raw is Float -> snapToDonorGrid(name, raw, 0.1f)
        id == "entity_speed" && name == "horizontalSpeed" && raw is Float -> snapToDonorGrid(name, raw, 0.5f)
        id == "speed" && name in setOf("vanillaSpeed", "strafeSpeed") && raw is Float ->
            snapToDonorGrid(name, raw, 0.1f)
        id == "boat_no_clip" && raw is Float -> when (name) {
            "speed", "speedInsideBlocks", "verticalSpeed" -> snapToDonorGrid(name, raw, 0.5f)
            "fallSpeed" -> snapToDonorGrid(name, raw, 0.1f)
            else -> raw
        }
        id == "activity_chunks" && name == "fillIntensity" && raw is Int ->
            snapToDonorGrid(name, raw.toFloat(), 5f).toInt()
        id == "block_esp" && raw is Float -> when (name) {
            "boxSize" -> snapToDonorGrid(name, raw, 0.1f)
            "fillAlpha" -> snapToDonorGrid(name, raw, 0.05f)
            "lineWidth" -> snapToDonorGrid(name, raw, 0.5f)
            "range" -> snapToDonorGrid(name, raw, 1f)
            else -> raw
        }
        else -> {
            val bounds = effectiveBounds(name)
            when {
                bounds == null -> raw
                raw is Float -> raw.coerceIn(bounds.start.toFloat(), bounds.endInclusive.toFloat())
                raw is Int -> raw.coerceIn(bounds.start.toInt(), bounds.endInclusive.toInt())
                else -> raw
            }
        }
    }

    private fun snapToDonorGrid(name: String, value: Float, step: Float): Float {
        val limits = range(name)
        val min = limits.start.toFloat()
        val max = limits.endInclusive.toFloat()
        val index = Math.round((value - min) / step)
        return (min + index * step).coerceIn(min, max)
    }

    internal fun restore(state: JsonObject) {
        val stored = state.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject
        if (module is dev.cinder.visuals.SprintTapModule) {
            module.clear() // profile load resets pending input and stale candidate identity
            stored?.entrySet()?.forEach { (key, value) ->
                if (fields.containsKey(key) && accepts(key, value)) {
                    fields.getValue(key).set(module, convert(key, value))
                }
            }
            module.minDelay = minOf(module.minDelay, module.maxDelay)
            module.minHoldTicks = minOf(module.minHoldTicks, module.maxHoldTicks)
            module.cooldownMin = minOf(module.cooldownMin, module.cooldownMax)
        } else stored?.entrySet()?.forEach { (key, value) ->
            if (fields.containsKey(key) && accepts(key, value)) {
                val restored = convert(key, value)
                if (restored != null) fields.getValue(key).set(module, normalizeEffective(key, restored))
            }
        }
        dev.cinder.basefinding.parity.compat.LegacyBridge.settingsChanged(id)
        state.get("enabled")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.let { enabled = it.asBoolean }
    }

    internal fun write(state: JsonObject, useDefaults: Boolean = false) {
        state.addProperty("enabled", if (useDefaults) defaultEnabled else enabled)
        val settings = state.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        if (id.isSprintTap()) {
            // Never write obsolete millisecond hold/cooldown or optional W keys.
            for (old in listOf("minHold", "maxHold", "cooldown", "requireForward", "tapType")) settings.remove(old)
        }
        for (key in keys) when (val value = if (useDefaults) defaults.getValue(key) else value(key)) {
            is Boolean -> settings.addProperty(key, value)
            is Number -> settings.addProperty(key, value)
            is String -> settings.addProperty(key, value)
            is Enum<*> -> settings.addProperty(key, value.name)
        }
        state.add("settings", settings)
    }
}







