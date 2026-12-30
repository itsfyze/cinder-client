package dev.cinder.fabric

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import dev.cinder.visuals.CinderFriends
import java.util.UUID

/** Only pre-split snapshots used sus_chunks for the activity evidence flags. */
private val relocatedKeys = setOf("simulationDistance", "sensitivity", "height", "fillIntensity", "followMyHeight",
    "color", "colorAlpha", "customEvidence", "holeFilter", "holeDistance") +
    listOf("countKelp", "countCaveVines", "countWeepingVines", "countBamboo", "countSugarCane", "countCactus", "countCocoa",
        "countSweetBerries", "countNetherWart", "countCrops", "countStems", "countAmethyst", "countVines", "countLeaves",
        "countPropagules", "countSoil", "countEyeblossoms", "countSnow", "countIce")

internal fun JsonObject.usesLegacyActivityChunks(): Boolean {
    if (has("activity_chunks")) return false
    val old = get("sus_chunks")?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
    val settings = old.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
    return relocatedKeys.any(settings::has) && !settings.has("scanChunks")
}

internal fun CinderCore.profileSnapshot(
    source: JsonObject, legacyLive: Boolean = false, recover: ((String) -> Unit)? = null
): JsonObject {
    val completeness = source.get("profileSchema")
    require(completeness == null || completeness.isJsonPrimitive && completeness.asJsonPrimitive.isNumber &&
        completeness.asString == "1") { "Unsupported Cinder profile version" }
    val schema = source.get("schema")
    require(schema == null || schema.isJsonPrimitive && schema.asJsonPrimitive.isNumber &&
        schema.asString in setOf("1", "2")) { "Unsupported Cinder settings version" }
    val partialLegacy = legacyLive && completeness == null && (schema == null || schema.asString == "1")
    val modulesData = source.requiredObject("modules", "module states").separateSprintTaps()
    val moveActivity = modulesData.usesLegacyActivityChunks()
    val layout = if (partialLegacy && !source.has("layout")) JsonObject() else source.requiredObject("layout", "GUI and HUD layout")
    val friends = if (partialLegacy && !source.has("friends")) JsonArray() else source.get("friends")
    require(friends?.isJsonArray == true && friends.asJsonArray.size() <= 500) { "Invalid Cinder friends list" }
    val friendIds = hashSetOf<String>()
    for (element in friends.asJsonArray) {
        val name = if (element.isJsonObject) element.asJsonObject.get("name") else element
        require(name.isString() && CinderFriends.validName(name.asString)) { "Invalid name in the Cinder friends list" }
        val id = if (element.isJsonObject) {
            val uuid = element.asJsonObject.get("uuid")
            require(uuid.isString() && runCatching { UUID.fromString(uuid.asString).toString() == uuid.asString }.getOrDefault(false)) {
                "Invalid UUID in the Cinder friends list"
            }
            uuid.asString
        } else name.asString.trim().lowercase(java.util.Locale.ROOT)
        require(friendIds.add(id)) { "Duplicate entry in the Cinder friends list" }
    }
    val result = JsonObject().apply {
        copyUnknown(source, "profileSchema", "schema", "middleClickFriends", "friends", "modules", "layout", "cinderKeybinds")
    }
    if (completeness != null) result.add("profileSchema", completeness)
    if (schema != null) result.add("schema", schema)
    val middleClick = source.get("middleClickFriends")
    require((completeness == null && middleClick == null) || middleClick.isBoolean()) { "Invalid middle-click friends setting" }
    result.addProperty("middleClickFriends", middleClick?.asBoolean ?: true)
    result.add("friends", JsonArray().apply {
        for (friend in friends.asJsonArray) {
            if (friend.isJsonObject) add(JsonObject().apply {
                add("name", friend.asJsonObject.get("name"))
                add("uuid", friend.asJsonObject.get("uuid"))
            }) else add(friend)
        }
    })
    result.add("modules", JsonObject().apply {
        for ((id, value) in modulesData.entrySet()) {
            if (id in modules || id in setOf("forge_clicker", "bridge_assist")) continue
            val opaque = value.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            // Preserve well-shaped future module records as inert data; never instantiate them.
            if (opaque.get("enabled").isBoolean() && opaque.get("settings")?.isJsonObject == true)
                add(id, opaque.deepCopy())
        }
        for ((id, module) in modules) {
            if (moveActivity && id == "sus_chunks") continue
            val relocating = moveActivity && id == "activity_chunks"
            val savedId = if (id == "left_clicker" && modulesData.has("forge_clicker")) "forge_clicker" else id
            val inputId = if (relocating) "sus_chunks" else savedId
            if (!modulesData.has(inputId)) {
                require(completeness == null || id.isSprintTap() || id in CinderCore.compatibleMissingModules) {
                    "Missing module state for $id"
                }
                continue
            }
            val state = modulesData.requiredObject(inputId, "$id state")
            val enabled = state.get("enabled") ?: if (partialLegacy) JsonPrimitive(module.defaultEnabled) else null
            require(enabled.isBoolean()) { "Invalid $id toggle" }
            val settings = if (partialLegacy && !state.has("settings")) JsonObject() else state.requiredObject("settings", "$id settings")
            val fields = JsonObject()
            // Some dropdown builds wrote an empty activity record. Only defaults are recoverable.
            val emptyActivity = id == "activity_chunks" && settings.size() == 0
            val obsolete = if (id.isSprintTap()) setOf("minHold","maxHold","cooldown","requireForward","tapType") else emptySet()
            for ((key, value) in settings.entrySet())
                if (key !in module.keys && key !in obsolete) fields.add(key, value.deepCopy())
            for (key in module.keys) {
                val value = settings.get(key)
                if (value == null) {
                    // Beta.1/2 profiles and CND141 codes predate the optional XP-bottle toggle.
                    // Migrate exactly these new fields to OFF without relaxing other schema checks.
                    if (key == "experienceBottles" && id in setOf("fast_place", "right_clicker")) {
                        fields.addProperty(key, false)
                        continue
                    }
                    if ((key == "customColor" && id in setOf("item_esp", "enchantment_shader", "fire")) ||
                        (key == "waterColor" && id == "ambience")) {
                        fields.addProperty(key, -1)
                        continue
                    }
                    if (key == "opacity" && id == "fire") {
                        fields.addProperty(key, .9f)
                        continue
                    }
                    if (id == "player_esp" && (key == "friendColorEnabled" || key == "friendColor")) {
                        when (val fallback = module.defaultValue(key)) {
                            is Boolean -> fields.addProperty(key, fallback)
                            is Number -> fields.addProperty(key, fallback)
                            else -> error("Unexpected Player ESP setting type for $key")
                        }
                        continue
                    }
                    if (id == "block_effects" && key in setOf("blockOutline", "outlineColor", "useThemeColor",
                        "outlineWidth", "outlineOpacity", "fillEnabled", "fillOpacity", "smoothTransition")) {
                        when (val fallback = module.defaultValue(key)) {
                            is Boolean -> fields.addProperty(key, fallback)
                            is Number -> fields.addProperty(key, fallback)
                        }
                        continue
                    }
                    if (id == "trident_boost" && key == "dryRiptide") {
                        fields.addProperty(key, false)
                        continue
                    }
                    if (id == "auto_jump" && key == "jumpIf") {
                        fields.addProperty(key, "ALWAYS")
                        continue
                    }
                    if (id == "aim_assist" && key == "mobSelection") {
                        val raw = settings.get("entities")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString ?: "minecraft:player"
                        val ids = dev.cinder.visuals.AimAssistModule.selectedEntityIds(raw)
                        fields.addProperty(key, if (ids == listOf("minecraft:player")) "ALL_MOBS" else "SELECTED_TYPES")
                        continue
                    }
                    if (id == "fly" && key == "mode") {
                        fields.addProperty(key, "LegacyGranted")
                        continue
                    }
                    if (id == "fast_break" && key == "noBreakDelay") {
                        fields.addProperty(key, false)
                        continue
                    }
                    if (id == "fast_break" && key == "mode") {
                        fields.addProperty(key, "Damage")
                        continue
                    }
                    if (id == "fly" && key == "flySpeed" || id == "fast_break" && key == "haste") {
                        fields.addProperty(key, module.defaultValue(key) as Number)
                        continue
                    }
                    if (id == "speed" && key == "mode") {
                        fields.addProperty(key, "LegacyAttribute")
                        continue
                    }
                    if (id == "reach" && key == "mode") {
                        fields.addProperty(key, "LegacyCap")
                        continue
                    }
                    if ((id == "speed" && key in setOf("vanillaSpeed","strafeSpeed","inLiquids","whenSneaking","onlyOnGround")) ||
                        (id == "reach" && key in setOf("entityExtra","blockExtra"))) {
                        when (val fallback = module.defaultValue(key)) {
                            is Boolean -> fields.addProperty(key, fallback)
                            is Number -> fields.addProperty(key, fallback)
                            else -> error("Unexpected donor movement setting " + key)
                        }
                        continue
                    }
                    if (id.isSprintTap() || id in setOf("xray", "freecam", "freelook")) {
                        // Older profiles have no new Xray/Freecam/FreeLook fields or original STap fields.
                        // Supply NEW defaults rather than interpreting old values as ticks.
                        when (val fallback = module.defaultValue(key)) {
                            is Boolean -> fields.addProperty(key, fallback)
                            is Number -> fields.addProperty(key, fallback)
                            is Enum<*> -> fields.addProperty(key, fallback.name)
                            is String -> fields.addProperty(key, fallback)
                            else -> error("Unexpected STap setting type for $key")
                        }
                        continue
                    }
                    if (completeness != null) {
                        // A module new in this release carries no record in older files, so its saved
                        // fields are simply absent; open its defaults instead of warning about each one.
                        if (relocating || emptyActivity) continue
                        if (id in CinderCore.compatibleMissingModules && !modulesData.has(savedId)) continue
                        require(recover != null) { "Missing setting $id.$key" }
                        recover("Missing setting $id.$key")
                    }
                    continue
                }
                if (!module.accepts(key, value)) {
                    require(recover != null) { "Invalid setting $id.$key" }
                    recover("Invalid setting $id.$key")
                    continue
                }
                fields.add(key, value)
            }
            if (id.isSprintTap()) {
                for ((minKey, maxKey) in listOf("minDelay" to "maxDelay", "minHoldTicks" to "maxHoldTicks",
                    "cooldownMin" to "cooldownMax")) {
                    val min = fields.get(minKey)?.asInt ?: module.defaultValue(minKey) as Int
                    val max = fields.get(maxKey)?.asInt ?: module.defaultValue(maxKey) as Int
                    if (min <= max) continue
                    require(recover != null) { "Invalid setting range $id.$minKey/$maxKey" }
                    if (module.accepts(maxKey, settings.get(maxKey) ?: JsonPrimitive(false))) {
                        fields.addProperty(minKey, max)
                        recover("Adjusted $id.$minKey to match $maxKey")
                    } else {
                        fields.addProperty(maxKey, min)
                        recover("Adjusted $id.$maxKey to match $minKey")
                    }
                }
            }
            add(savedId, JsonObject().apply {
                copyUnknown(state, "enabled", "settings")
                add("enabled", enabled)
                add("settings", fields)
            })
        }
    })
    result.add("layout", profileLayout(layout))
    return result
}

private fun CinderCore.profileLayout(layout: JsonObject): JsonObject = JsonObject().apply {
    copyUnknown(layout, "themeColor", "style", "old", "beta", "hudSnapping", "hud", "baseFindingNotifications")
    if (layout.has("baseFindingNotifications")) {
        val settings = layout.requiredObject("baseFindingNotifications", "notification settings")
        add("baseFindingNotifications", JsonObject().apply {
            copyUnknown(settings, "sound", "bottomRight", "liquidGlass", "shimmer", "moduleCounters", "displayTime", "volume", "glassTint", "panelOpacity")
            copyFlags(settings, "sound", "bottomRight", "liquidGlass", "shimmer", "moduleCounters")
            copyNumber(settings, "displayTime", 15.0..150.0)
            copyNumber(settings, "volume", 5.0..100.0)
            copyNumber(settings, "glassTint", 0.0..100.0)
            copyNumber(settings, "panelOpacity", 10.0..100.0)
        })
    }
    val theme = layout.get("themeColor")
    val rgb = if (theme == null) dev.cinder.fabric.ui.CinderTheme.DEFAULT_RGB else {
        val value = if (theme.isJsonPrimitive && theme.asJsonPrimitive.isNumber)
            runCatching { theme.asBigDecimal.intValueExact() }.getOrNull() else null
        require(value != null && value in 0..0xFFFFFF) { "Invalid theme color" }
        value
    }
    addProperty("themeColor", rgb)

    layout.get("style")?.let {
        require(it.isString() && it.asString in setOf("old", "dropdown", "beta", "linear", "panel")) { "Invalid ClickGUI style" }
        val style = when (it.asString) { "beta", "linear", "panel" -> "old"; "dropdown" -> "old"; else -> it.asString }
        addProperty("style", style)
    }
    for (style in listOf("old", "panel", "linear", "beta")) {
        if (!layout.has(style)) continue
        val preferences = layout.requiredObject(style, "$style GUI preferences")
        val target = when (style) { "beta", "linear" -> "panel"; else -> style }
        val existing = get(target)?.takeIf { e -> e.isJsonObject }?.asJsonObject ?: JsonObject()
        add(target, existing.apply {
            copyUnknown(preferences, "animations", "background", "animationSpeed", "panels")
            copyFlags(preferences, "animations", "background")
            copyNumber(preferences, "animationSpeed", 0.5..2.0)
            if (preferences.has("panels")) {
                val panels = preferences.requiredObject("panels", "$style panels")
                val records = get("panels")?.takeIf { e -> e.isJsonObject }?.asJsonObject ?: JsonObject().apply { copyUnknown(panels, *categories.map { it.panelKey }.toTypedArray()) }
                for (category in categories) {
                    val name = category.panelKey
                    if (!panels.has(name)) continue
                    val panel = panels.requiredObject(name, "$name panel")
                    records.add(name, JsonObject().apply {
                        copyUnknown(panel, "visible", "collapsed", "manualHeight", "x", "y", "width", "arrangedBody", "page", "height")
                        copyFlags(panel, "visible", "collapsed", "manualHeight")
                        copyNumber(panel, "x", 0.0..1_000_000.0)
                        copyNumber(panel, "y", 0.0..1_000_000.0)
                        copyNumber(panel, "width", 1.0..4096.0)
                        copyNumber(panel, "arrangedBody", 0.0..10000.0)
                        copyNumber(panel, "page", 0.0..categories.size.toDouble())
                        copyNumber(panel, "height", 1.0..10000.0)
                    })
                }
                add("panels", records)
            }
        })
    }
    if (layout.has("hudSnapping")) {
        val snapping = layout.requiredObject("hudSnapping", "HUD snapping")
        add("hudSnapping", JsonObject().apply {
            copyUnknown(snapping, "enabled", "grid", "guides", "distance", "gridSize")
            copyFlags(snapping, "enabled", "grid", "guides")
            copyNumber(snapping, "distance", 1.0..16.0)
            copyNumber(snapping, "gridSize", 2.0..32.0)
        })
    }
    if (layout.has("hud")) {
        val hud = layout.requiredObject("hud", "HUD layout")
        add("hud", JsonObject().apply {
            copyUnknown(hud, "watermark", "mace", "baseFindingCounters")
            for (key in listOf("watermark", "mace", "baseFindingCounters")) {
                if (!hud.has(key)) continue
                val widget = hud.requiredObject(key, "$key layout")
                add(key, JsonObject().apply {
                    copyUnknown(widget, "visible", "x", "y", "scale")
                    copyFlags(widget, "visible")
                    copyNumber(widget, "x", 0.0..1.0)
                    copyNumber(widget, "y", 0.0..1.0)
                    copyNumber(widget, "scale", 0.6..2.0)
                })
            }
        })
    }
}

private fun JsonObject.copyUnknown(source: JsonObject, vararg known: String) {
    for ((key,value) in source.entrySet()) if (key !in known) add(key,value.deepCopy())
}

private fun JsonObject.copyFlags(source: JsonObject, vararg keys: String) {
    for (key in keys) {
        val value = source.get(key) ?: continue
        require(value.isBoolean()) { "Invalid layout setting $key" }
        add(key, value)
    }
}

private fun JsonObject.copyNumber(source: JsonObject, key: String, range: ClosedFloatingPointRange<Double>) {
    val value = source.get(key) ?: return
    require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber && value.asDouble in range) {
        "Invalid layout value $key"
    }
    add(key, value)
}

internal fun JsonObject.requiredObject(key: String, label: String): JsonObject {
    val value = get(key)
    require(value?.isJsonObject == true) { "Missing or invalid $label" }
    return value.asJsonObject
}

internal fun JsonElement?.isString(): Boolean = this?.isJsonPrimitive == true && asJsonPrimitive.isString
private fun JsonElement?.isBoolean(): Boolean = this?.isJsonPrimitive == true && asJsonPrimitive.isBoolean

/** Names of modules whose saved fields in an older config were filled with defaults, if any were. */
internal fun CinderCore.missingLegacyModules(snapshot: JsonObject): List<String> {
    val stored = snapshot.getAsJsonObject("modules")
    // Files this release wrote already carry their defaults for anything added since.
    if (snapshot.has("profileSchema")) return emptyList()
    return modules.keys.filter { id ->
        val module = modules.getValue(id)
        val savedId = if (id == "left_clicker" && stored.has("forge_clicker")) "forge_clicker" else id
        if (!stored.has(savedId)) false
        else {
            val fields = stored.getAsJsonObject(savedId)?.getAsJsonObject("settings")
            fields == null || module.keys.any { !fields.has(it) }
        }
    }
}

internal fun CinderCore.missingLegacySettings(snapshot: JsonObject): Boolean = missingLegacyModules(snapshot).isNotEmpty()
