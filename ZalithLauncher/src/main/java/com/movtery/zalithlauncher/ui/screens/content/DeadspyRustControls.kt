package com.movtery.zalithlauncher.ui.screens.content

import android.content.Context
import com.movtery.layer_controller.data.VisibilityType
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.zalithlauncher.game.control.ControlManager
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Copies the control layout chosen in Deadspy into the Rust engine's touch settings:
 * key and mouse buttons keep their place, size and label, and the movement stick stays.
 * Layer switching, macros and text have no equivalent in the engine and are left out.
 */
fun copyControlsToRust(context: Context): String {
    val data = ControlManager.selectedLayout.value
    if (data == null) ControlManager.checkDefaultAndRefresh(context)
    val layout = ControlManager.selectedLayout.value?.controlLayout?.pack()
        ?: return "Open Settings > Controls once, then try again"

    val metrics = context.resources.displayMetrics
    val screenWidth = maxOf(metrics.widthPixels, metrics.heightPixels).toFloat()
    val screenHeight = minOf(metrics.widthPixels, metrics.heightPixels).toFloat()

    fun placement(x: Float, y: Float, size: Float, wide: Float, visible: Boolean, inMenu: Boolean) = JSONObject()
        .put("center", JSONArray().put(x.toDouble()).put(y.toDouble()))
        .put("size", size.toDouble())
        .put("opacity", 0.65)
        .put("width_ratio", wide.toDouble())
        .put("visible_in_game", visible)
        .put("visible_in_menu", inMenu)

    val buttons = JSONArray()
    var skipped = 0
    layout.layers.filterNot { it.hide }.forEach { layer ->
        layer.normalButtons.forEach { button ->
            val tokens = button.clickEvents
                .filter { it.type == ClickEvent.Type.Key || it.type == ClickEvent.Type.LauncherEvent }
                .mapNotNull { rustToken(it.key) }
                .take(3)
            if (tokens.isEmpty()) {
                skipped++
                return@forEach
            }
            val size = button.buttonSize
            fun length(percentage: Int, dp: Float, reference: String): Float =
                if (size.type.name.equals("Percentage", ignoreCase = true)) {
                    val base = if (reference.contains("width", ignoreCase = true)) screenWidth else screenHeight
                    base * percentage / 10000f
                } else dp * metrics.density
            val width = length(size.widthPercentage, size.widthDp, size.widthReference.name)
            val height = length(size.heightPercentage, size.heightDp, size.heightReference.name)
            val x = ((screenWidth - width) * button.position.x / 10000f + width / 2f) / screenWidth
            val y = ((screenHeight - height) * button.position.y / 10000f + height / 2f) / screenHeight
            val visibility = if (layer.visibilityType != VisibilityType.ALWAYS) layer.visibilityType else button.visibilityType
            val one = placement(
                x, y, height / screenHeight, (width / height.coerceAtLeast(1f)),
                visible = visibility != VisibilityType.IN_MENU,
                inMenu = visibility != VisibilityType.IN_GAME
            )
            buttons.put(
                JSONObject()
                    .put("key", tokens[0])
                    .put("second_key", tokens.getOrElse(1) { "" })
                    .put("third_key", tokens.getOrElse(2) { "" })
                    .put("custom_label", button.text.default)
                    .put("layouts", JSONArray().put(one).put(one).put(one))
            )
        }
    }
    if (buttons.length() == 0) return "This layout has no key buttons to copy"

    // The engine's 14 built-in controls: only the movement stick (the first) stays on screen
    val builtIn = JSONArray()
    repeat(14) { i -> builtIn.put(placement(0.13f, 0.76f, if (i == 0) 0.32f else 0.1f, 1f, visible = i == 0, inMenu = false)) }

    return runCatching {
        val file = File(context.filesDir, "horizon-touch.json")
        val json = runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
        json.put("custom_buttons", buttons)
        json.put("layouts", JSONArray().put(builtIn).put(builtIn).put(builtIn))
        file.writeText(json.toString(2))
        "Copied ${buttons.length()} buttons" + if (skipped > 0) " ($skipped layer or special buttons left out)" else ""
    }.getOrElse { "Could not save: ${it.message}" }
}

/** `GLFW_KEY_LEFT_SHIFT` to the engine's `key.keyboard.left.shift`. */
private fun rustToken(key: String): String? = when {
    key == "GLFW_MOUSE_BUTTON_LEFT" -> "key.mouse.left"
    key == "GLFW_MOUSE_BUTTON_RIGHT" -> "key.mouse.right"
    key == "GLFW_MOUSE_BUTTON_MIDDLE" -> "key.mouse.middle"
    key.startsWith("GLFW_KEY_") -> "key.keyboard." + key.removePrefix("GLFW_KEY_").lowercase()
        .replace("kp_", "keypad_").replace('_', '.')
    else -> null
}
