package com.movtery.zalithlauncher.ui.screens.content

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/*
 * Shaders, resource packs, mods and game options of the Rust edition, edited straight in the
 * engine's own folders and text files so no other screen is needed.
 */

/** The folder the engine plays in (its profile 0 is the app's files folder). */
private fun rustHome(context: Context): File {
    val profile = runCatching {
        JSONObject(File(context.filesDir, "android-launcher.json").readText()).optInt("profile", 0)
    }.getOrDefault(0)
    return if (profile == 0) context.filesDir else File(context.filesDir, "profiles/profile-$profile")
}

/** A `key:value` text file; lines we don't touch are kept. */
private class KeyFile(private val file: File) {
    fun get(key: String): String? = runCatching {
        file.readLines().firstOrNull { it.startsWith("$key:") }?.substring(key.length + 1)
    }.getOrNull()

    fun put(key: String, value: String) {
        runCatching {
            val lines = if (file.isFile) file.readLines().filterNot { it.startsWith("$key:") } else emptyList()
            file.parentFile?.mkdirs()
            file.writeText((lines + "$key:$value").joinToString("\n", postfix = "\n"))
        }
    }
}

private fun safeName(name: String): String? =
    File(name).name.takeIf { it.isNotBlank() && !it.startsWith(".") }

private fun displayName(context: Context, uri: Uri): String? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }

private fun importFile(context: Context, uri: Uri, folder: File, extensions: List<String>): String {
    val name = displayName(context, uri)?.let(::safeName) ?: return "Could not read that file"
    if (extensions.none { name.endsWith(it, ignoreCase = true) }) return "Pick a ${extensions.joinToString(" or ")} file"
    return runCatching {
        folder.mkdirs()
        context.contentResolver.openInputStream(uri)!!.use { input ->
            File(folder, name).outputStream().use { input.copyTo(it) }
        }
        "Added $name"
    }.getOrElse { "Import failed: ${it.message}" }
}

private class OnlinePack(val id: String, val title: String, val downloads: Int)

private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
    setRequestProperty("User-Agent", "DeadspyLauncher (github.com/alidonethandimakhi-max/Deadspy_)")
    connectTimeout = 15000
    readTimeout = 30000
}

private fun fetch(url: String): String = open(url).inputStream.bufferedReader().use { it.readText() }

private fun search(type: String, query: String): List<OnlinePack> {
    val facets = URLEncoder.encode("[[\"project_type:$type\"]]", "UTF-8")
    val words = URLEncoder.encode(query, "UTF-8")
    val hits = JSONObject(fetch("https://api.modrinth.com/v2/search?query=$words&facets=$facets&limit=15"))
        .getJSONArray("hits")
    return (0 until hits.length()).map {
        val hit = hits.getJSONObject(it)
        OnlinePack(hit.getString("project_id"), hit.getString("title"), hit.optInt("downloads"))
    }
}

/** Downloads the newest zip of a Modrinth project, preferring one made for 26.3. */
private fun download(pack: OnlinePack, folder: File): String {
    val versions = JSONArray(fetch("https://api.modrinth.com/v2/project/${pack.id}/version"))
    val all = (0 until versions.length()).map { versions.getJSONObject(it) }
    val ordered = all.sortedByDescending { version ->
        val games = version.getJSONArray("game_versions")
        (0 until games.length()).any { games.getString(it) == "26.3" }
    }
    for (version in ordered) {
        val files = version.getJSONArray("files")
        for (i in 0 until files.length()) {
            val file = files.getJSONObject(i)
            val name = safeName(file.getString("filename")) ?: continue
            if (!name.endsWith(".zip", ignoreCase = true)) continue
            folder.mkdirs()
            val part = File(folder, ".$name.part")
            try {
                open(file.getString("url")).inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
                check(part.renameTo(File(folder, name))) { "could not save the file" }
            } finally {
                part.delete()
            }
            return "Downloaded $name"
        }
    }
    error("no zip file for this project")
}

@Composable
private fun Importer(folder: File, extensions: List<String>, onDone: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            onDone(withContext(Dispatchers.IO) { importFile(context, uri, folder, extensions) })
        }
    }
    FilledTonalButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import from phone") }
}

@Composable
private fun Browser(type: String, folder: File, onDone: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OnlinePack>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    fun run(work: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { work() } }
                .onFailure { onDone("Failed: ${it.message}") }
            busy = false
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search Modrinth") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        FilledTonalButton(onClick = { run { results = search(type, query) } }) { Text("Search") }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    results.forEach { pack ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${pack.title}  •  ${pack.downloads / 1000}k", Modifier.weight(1f))
            TextButton(enabled = !busy, onClick = { run { onDone(download(pack, folder)) } }) { Text("Get") }
        }
    }
}

@Composable
private fun Status(message: String) {
    if (message.isNotEmpty()) Text(message, color = Color(0xFFFFC49A), fontSize = 12.sp)
}

private fun packs(folder: File): List<String> = folder.listFiles().orEmpty()
    .filter { !it.name.startsWith(".") && (it.isDirectory || it.extension.lowercase() in listOf("zip", "hshader")) }
    .map { it.name }
    .sortedBy { it.lowercase() }

@Composable
fun DeadspyRustShaders() {
    val context = LocalContext.current
    val home = remember { rustHome(context) }
    val folder = remember { File(home, "shaderpacks") }
    val settings = remember { KeyFile(File(home, "horizon-graphics.txt")) }
    var revision by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }

    val installed = remember(revision) { packs(folder) }
    val picked = remember(revision) { settings.get("pickedShaderPack").orEmpty() }
    fun done(text: String) {
        message = text
        revision++
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (listOf("") + installed).forEach { name ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = picked == name, onClick = { settings.put("pickedShaderPack", name); revision++ })
                Text(name.ifEmpty { "No shaders" }, Modifier.weight(1f))
                if (name.isNotEmpty()) TextButton(onClick = {
                    if (picked == name) settings.put("pickedShaderPack", "")
                    File(folder, name).deleteRecursively()
                    done("Removed $name")
                }) { Text("Delete") }
            }
        }
        Importer(folder, listOf(".zip", ".hshader"), ::done)
        Status(message)
        Browser("shader", folder, ::done)
        Text("Shader support on the Rust engine is new; some packs may not work.", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
    }
}

private fun enabledPacks(options: KeyFile): List<String> = runCatching {
    val list = JSONArray(options.get("resourcePacks"))
    (0 until list.length()).map { list.getString(it) }
}.getOrDefault(listOf("vanilla"))

@Composable
fun DeadspyRustResourcePacks() {
    val context = LocalContext.current
    val home = remember { rustHome(context) }
    val folder = remember { File(home, "resourcepacks") }
    val options = remember { KeyFile(File(home, "options.txt")) }
    var revision by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }

    val installed = remember(revision) { packs(folder) }
    val enabled = remember(revision) { enabledPacks(options) }
    fun done(text: String) {
        message = text
        revision++
    }
    fun enable(name: String, on: Boolean) {
        val id = "file/$name"
        val next = enabled.filter { it != id } + if (on) listOf(id) else emptyList()
        options.put("resourcePacks", JSONArray(next).toString())
        revision++
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (installed.isEmpty()) Text("No resource packs yet.")
        installed.forEach { name ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                TextButton(onClick = {
                    enable(name, false)
                    File(folder, name).deleteRecursively()
                    done("Removed $name")
                }) { Text("Delete") }
                Switch(checked = "file/$name" in enabled, onCheckedChange = { enable(name, it) })
            }
        }
        Importer(folder, listOf(".zip"), ::done)
        Status(message)
        Browser("resourcepack", folder, ::done)
    }
}

private val bundledMods = listOf(
    Triple("zoom", "Zoom", "Hold Z to zoom"),
    Triple("minimap", "Minimap", "Map in the screen corner"),
    Triple("recipes", "Recipes", "Item recipes beside the inventory"),
    Triple("smartf3", "SmartF3", "Configurable F3 screen"),
)

@Composable
fun DeadspyRustMods() {
    val context = LocalContext.current
    val home = remember { rustHome(context) }
    val list = remember { KeyFile(File(home, "horizon-mods.txt")) }
    val folder = remember { File(home, "horizon-mods") }
    var revision by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    val added = remember(revision) { folder.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".hmod") } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        bundledMods.forEach { (id, title, about) ->
            val on = remember(revision) { list.get("mod.$id") == "true" }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title)
                    Text(about, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                }
                Switch(checked = on, onCheckedChange = { list.put("mod.$id", it.toString()); revision++ })
            }
        }
        added.forEach { name ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                TextButton(onClick = { File(folder, name).delete(); revision++ }) { Text("Delete") }
            }
        }
        Importer(folder, listOf(".hmod")) { message = it; revision++ }
        Status(message)
        Text(
            "Added .hmod mods are switched on in the game under Options > Mods. " +
                "Forge and Fabric .jar mods cannot run on the Rust engine; use the Java edition for those.",
            fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun DeadspyRustGameOptions() {
    val context = LocalContext.current
    val options = remember { KeyFile(File(rustHome(context), "options.txt")) }
    var revision by remember { mutableIntStateOf(0) }

    @Composable
    fun Range(label: String, key: String, range: IntRange, default: Int) {
        val value = remember(revision) { options.get(key)?.toIntOrNull() ?: default }.coerceIn(range)
        Text("$label: $value")
        Slider(
            value = value.toFloat(),
            onValueChange = { options.put(key, it.roundToInt().toString()); revision++ },
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Range("Render distance", "renderDistance", 2..32, 12)
        Range("Simulation distance", "simulationDistance", 5..32, 12)
        Range("Max FPS", "maxFps", 30..260, 120)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("VSync", Modifier.weight(1f))
            val vsync = remember(revision) { options.get("enableVsync") != "false" }
            Switch(checked = vsync, onCheckedChange = { options.put("enableVsync", it.toString()); revision++ })
        }
    }
}
