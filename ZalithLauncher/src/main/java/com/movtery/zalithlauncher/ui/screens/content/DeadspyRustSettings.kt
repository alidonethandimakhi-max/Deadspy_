package com.movtery.zalithlauncher.ui.screens.content

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.ui.theme.deadspyBorder
import java.io.File
import kotlin.math.roundToInt
import org.json.JSONObject

/** The Rust engine's `android-launcher.json`. Keys we don't edit are kept as they are. */
private class RustConfig(context: Context) {
    private val file = File(context.filesDir, "android-launcher.json")
    private val json = runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }

    var revision by mutableStateOf(0)
        private set

    fun string(key: String, default: String): String = revision.let { json.optString(key, default) }
    fun int(key: String, default: Int): Int = revision.let { json.optInt(key, default) }
    fun bool(key: String, default: Boolean): Boolean = revision.let { json.optBoolean(key, default) }

    fun set(vararg values: Pair<String, Any>) {
        values.forEach { (key, value) -> json.put(key, value) }
        revision++
        runCatching {
            val part = File(file.parentFile, "android-launcher.partial")
            part.writeText(json.toString(2))
            part.renameTo(file)
        }
    }
}

private val Orange = Color(0xFFFF7A2F)

/** Every Rust edition option, inside Deadspy. */
@Composable
fun DeadspyRustSettings(onClose: () -> Unit) {
    val context = LocalContext.current
    val config = remember { RustConfig(context) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color(0xF4120A06),
            contentColor = Color.White,
            border = deadspyBorder(Orange)
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "// RUST EDITION SETTINGS", Modifier.weight(1f),
                        fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = Orange
                    )
                    TextButton(onClick = onClose) { Text("DONE", color = Orange, fontWeight = FontWeight.Black) }
                }
                var tab by remember { mutableStateOf("settings") }
                Choices(
                    listOf("settings" to "Settings", "shaders" to "Shaders", "packs" to "Resource packs", "mods" to "Mods"),
                    tab
                ) { tab = it }
                val scroll = remember(tab) { ScrollState(0) }
                Column(
                    modifier = Modifier.verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tab == "shaders") Section("Shaders") { DeadspyRustShaders() }
                    if (tab == "packs") Section("Resource packs") { DeadspyRustResourcePacks() }
                    if (tab == "mods") Section("Mods") { DeadspyRustMods() }
                    if (tab == "settings") {
                    Section("World") { DeadspyRustGameOptions() }

                    Section("Player") {
                        OutlinedTextField(
                            value = config.string("name", ""),
                            onValueChange = { text ->
                                config.set("name" to text.filter { it.isLetterOrDigit() || it == '_' }.take(16))
                            },
                            label = { Text("Offline player name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.string("server", ""),
                            onValueChange = { config.set("server" to it.trim()) },
                            label = { Text("Join this server on start (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Section("Performance") {
                        val mode = when {
                            config.bool("max_fps_mode", false) -> "max_fps_mode"
                            config.bool("battery_perf_mode", false) -> "battery_perf_mode"
                            config.bool("super_perf_mode", false) -> "super_perf_mode"
                            else -> ""
                        }
                        Choices(
                            listOf(
                                "" to "Normal", "max_fps_mode" to "Max FPS",
                                "super_perf_mode" to "Super performance", "battery_perf_mode" to "Battery saver"
                            ),
                            mode
                        ) { picked ->
                            config.set(
                                "max_fps_mode" to (picked == "max_fps_mode"),
                                "super_perf_mode" to (picked == "super_perf_mode"),
                                "battery_perf_mode" to (picked == "battery_perf_mode")
                            )
                        }
                        Toggle("Android performance hints", config.bool("performance_hints", false)) {
                            config.set("performance_hints" to it)
                        }
                        Toggle("Zero latency touch", config.bool("zero_latency_touch", true)) {
                            config.set("zero_latency_touch" to it)
                        }
                        Toggle("Fast chunk upload", config.bool("fast_chunk_upload", true)) {
                            config.set("fast_chunk_upload" to it)
                        }
                    }

                    Section("Video") {
                        Text("Renderer")
                        Choices(
                            listOf("vulkan-compatibility" to "Vulkan (safe)", "vulkan" to "Vulkan fast", "open-gl" to "OpenGL ES"),
                            config.string("renderer", "vulkan-compatibility")
                        ) { config.set("renderer" to it) }
                        val scale = config.int("render_scale", 100).coerceIn(25, 100)
                        Text("Resolution: $scale%")
                        Slider(
                            value = scale.toFloat(),
                            onValueChange = { config.set("render_scale" to it.roundToInt()) },
                            valueRange = 25f..100f
                        )
                        Text("Screen refresh rate")
                        Choices(
                            listOf(0, 30, 60, 90, 120, 144).map { "$it" to if (it == 0) "Auto" else "$it Hz" },
                            "${config.int("display_hz", 0)}"
                        ) { config.set("display_hz" to it.toInt()) }
                        Toggle("Full screen (hide system bars)", config.bool("immersive", false)) {
                            config.set("immersive" to it)
                        }
                        Toggle("Game animations", !config.bool("disable_game_animations", false)) {
                            config.set("disable_game_animations" to !it)
                        }
                    }

                    Section("Controls") {
                        var result by remember { mutableStateOf("") }
                        FilledTonalButton(onClick = { result = copyControlsToRust(context) }) {
                            Text("Use my Deadspy controls")
                        }
                        Text(
                            result.ifEmpty { "Copies your key and mouse buttons into the Rust game. Do it again after editing the layout." },
                            fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    Section("Account") {
                        Text(
                            "Microsoft sign-in is built into the Rust engine itself, so it is the one " +
                                "thing that opens the engine's screen. Offline name above works without it.",
                            fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f)
                        )
                        FilledTonalButton(onClick = { onClose(); context.launchRustEdition(engineMenu = true) }) {
                            Text("Microsoft sign-in")
                        }
                        Text(
                            "Engine: Starling / Horizon Android by its community authors (MIT licence).",
                            fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f)
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Orange.copy(alpha = 0.08f), MaterialTheme.shapes.medium)
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title.uppercase(), color = Orange, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun Choices(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
