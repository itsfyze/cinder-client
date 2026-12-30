package dev.cinder.fabric

import com.google.gson.JsonObject

internal fun String?.isSprintTap() = this == "stap" || this == "wtap"

internal fun JsonObject.selectedLegacyWTap(): Boolean {
    val state = get("stap")?.takeIf { it.isJsonObject }?.asJsonObject
    val settings = state?.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject
    return !has("wtap") && settings?.get("tapType")
        ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString == "W_TAP"
}

internal fun JsonObject.separateSprintTaps(): JsonObject {
    if (!selectedLegacyWTap()) return this
    return deepCopy().apply {
        val spacing = getAsJsonObject("stap")
        add("wtap", spacing.deepCopy())
        spacing.addProperty("enabled", false)
    }
}
