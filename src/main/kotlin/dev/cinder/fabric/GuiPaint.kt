package dev.cinder.fabric

import com.google.gson.JsonObject
import net.minecraft.client.gl.RenderPipelines
import net.minecraft.client.gui.DrawContext
import net.minecraft.util.Identifier
import kotlin.math.roundToInt

internal fun JsonObject.section(key: String): JsonObject {
    val value = get(key)
    if (value?.isJsonObject == true) return value.asJsonObject
    return JsonObject().also { add(key, it) }
}

internal fun JsonObject.number(key: String, fallback: Double): Double =
    runCatching { get(key).asDouble }.getOrDefault(fallback).takeIf { it.isFinite() } ?: fallback

internal fun JsonObject.flag(key: String, fallback: Boolean): Boolean =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean ?: fallback

internal fun JsonObject.string(key: String, fallback: String): String =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString ?: fallback

internal data class Rect(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right get() = x + w
    val bottom get() = y + h
    fun contains(px: Double, py: Double) = px >= x && px < right && py >= y && py < bottom
}

internal fun DrawContext.paint(r: Rect, color: Int) = fill(r.x, r.y, r.right, r.bottom, color)

internal fun DrawContext.rounded(r: Rect, color: Int, radius: Int = 4) {
    val rad = radius.coerceAtMost(minOf(r.w, r.h) / 2).coerceAtLeast(0)
    if (rad <= 1 || r.w < 4 || r.h < 4) {
        paint(r, color)
        return
    }
    val c = rad.coerceIn(2, 6)
    if (c * 2 >= minOf(r.w, r.h)) { paint(r, color); return }
    // 4px corner approximation for crisp, subtle rounding
    fill(r.x + c, r.y, r.right - c, r.y + 1, color)
    fill(r.x + c / 2, r.y + 1, r.right - c / 2, r.y + 2, color)
    fill(r.x + 1, r.y + 2, r.right - 1, r.y + c, color)
    fill(r.x, r.y + c, r.right, r.bottom - c, color)
    fill(r.x + 1, r.bottom - c, r.right - 1, r.bottom - 2, color)
    fill(r.x + c / 2, r.bottom - 2, r.right - c / 2, r.bottom - 1, color)
    fill(r.x + c, r.bottom - 1, r.right - c, r.bottom, color)
}

internal fun DrawContext.bordered(r: Rect, fill: Int, border: Int, radius: Int = 4) {
    rounded(r, border, radius)
    if (r.w > 2 && r.h > 2) rounded(Rect(r.x + 1, r.y + 1, r.w - 2, r.h - 2), fill, (radius - 1).coerceAtLeast(0))
}

private val flame = Identifier.of("cinder", "branding/flame.png")

internal fun DrawContext.flame(x: Int, y: Int, size: Int) {
    drawTexture(RenderPipelines.GUI_TEXTURED, flame, x, y, 0f, 0f, size, size, size, size)
}

internal fun blend(from: Int, to: Int, amount: Double): Int {
    var result = 0
    for (shift in 0..24 step 8) {
        val a = (from ushr shift) and 255
        val b = (to ushr shift) and 255
        result = result or ((a + (b - a) * amount).roundToInt().coerceIn(0, 255) shl shift)
    }
    return result
}

