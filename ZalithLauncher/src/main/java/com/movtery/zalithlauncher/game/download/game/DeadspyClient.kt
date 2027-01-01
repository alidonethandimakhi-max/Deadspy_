package com.movtery.zalithlauncher.game.download.game

import android.content.Context
import com.movtery.zalithlauncher.coroutine.Task
import java.io.File
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject

/**
 * Specter Client: Fabric plus the FPS, PvP and survival mods the player picks, from Modrinth,
 * and a resource pack that gives the game's menus the launcher's look.
 * Every mod is picked for the Minecraft version being installed; ones without a build for it are left out.
 */
object DeadspyClient {
    private const val PACK_NAME = "SpecterClient.zip"

    /** One switch on the client's feature list; [slugs] are its Modrinth projects. */
    class Feature(
        val id: String,
        val group: String,
        val name: String,
        val about: String,
        val slugs: List<String>,
        val default: Boolean = true,
    )

    val features = listOf(
        Feature("speed", "FPS", "FPS boost", "Sodium, Lithium and culling mods", listOf("sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "moreculling")),
        Feature("idle", "FPS", "Battery saver", "Lower FPS while the game is not in use", listOf("dynamic-fps")),
        Feature("video", "FPS", "Extra video settings", "More switches in the video menu", listOf("sodium-extra", "reeses-sodium-options")),
        Feature("pvp", "PvP", "PvP HUD and menu", "AxolotlClient: keystrokes, CPS, FPS, ping, armor, potions, crosshair, zoom, fullbright", listOf("axolotlclient")),
        Feature("bright", "PvP", "Fullbright", "Gamma Utils: press G to see in the dark", listOf("gamma-utils")),
        Feature("zoom", "PvP", "Zoomify", "Only needed if you turn the PvP menu off", listOf("zoomify"), default = false),
        Feature("map", "Survival", "Minimap and world map", "Xaero's maps with waypoints", listOf("xaeros-minimap", "xaeros-world-map")),
        Feature("look", "Survival", "Block and mob info", "Jade shows what you are looking at", listOf("jade")),
        Feature("food", "Survival", "Food values", "AppleSkin hunger and saturation", listOf("appleskin")),
        Feature("inventory", "Survival", "Inventory helpers", "Mouse Tweaks and shulker box preview", listOf("mouse-tweaks", "shulkerboxtooltip")),
        Feature("f3", "Survival", "Clean F3 screen", "BetterF3", listOf("betterf3")),
    )

    private fun prefs(context: Context) = context.getSharedPreferences("deadspy_client", Context.MODE_PRIVATE)

    fun isOn(context: Context, feature: Feature) = prefs(context).getBoolean(feature.id, feature.default)

    fun setOn(context: Context, feature: Feature, on: Boolean) {
        prefs(context).edit().putBoolean(feature.id, on).apply()
    }

    private fun selected(context: Context) =
        listOf("fabric-api", "modmenu") + features.filter { isOn(context, it) }.flatMap { it.slugs }

    private fun fetch(url: String): String = open(url).inputStream.bufferedReader().use { it.readText() }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", "DeadspyLauncher (github.com/alidonethandimakhi-max/Deadspy_)")
        connectTimeout = 15000
        readTimeout = 30000
    }

    /** The newest version of a project for [gameVersion] on Fabric, releases first. */
    private fun versionFor(project: String, gameVersion: String): JSONObject? {
        val loaders = URLEncoder.encode("[\"fabric\"]", "UTF-8")
        val games = URLEncoder.encode("[\"$gameVersion\"]", "UTF-8")
        val list = JSONArray(fetch("https://api.modrinth.com/v2/project/$project/version?loaders=$loaders&game_versions=$games"))
        val all = (0 until list.length()).map { list.getJSONObject(it) }
        return all.firstOrNull { it.optString("version_type") == "release" } ?: all.firstOrNull()
    }

    /** Downloads the mods into [modsDir]. Jars already there (a hand picked Fabric API) are kept. */
    fun modsTask(context: Context, gameVersion: String, modsDir: File, hasFabricApi: Boolean) = Task.runTask(
        id = "DeadspyClient.Mods",
        dispatcher = Dispatchers.IO,
        task = { task ->
            modsDir.mkdirs()
            val queue = ArrayDeque(selected(context).filterNot { hasFabricApi && it == "fabric-api" })
            val done = mutableSetOf<String>()
            if (hasFabricApi) done += "P7dR8mSH" // Fabric API's Modrinth id
            var handled = 0
            while (queue.isNotEmpty()) {
                ensureActive()
                val project = queue.removeFirst()
                task.updateProgress(handled.toFloat() / (handled + queue.size + 1))
                handled++
                // A project Modrinth does not know is left out, like one without a build for this version
                val version = try {
                    versionFor(project, gameVersion)
                } catch (_: FileNotFoundException) {
                    null
                } ?: continue
                if (!done.add(version.getString("project_id"))) continue

                val required = version.optJSONArray("dependencies")
                for (i in 0 until (required?.length() ?: 0)) {
                    val dependency = required!!.getJSONObject(i)
                    val id = dependency.optString("project_id")
                    if (dependency.optString("dependency_type") == "required" && id.isNotEmpty() && id != "null" && id !in done) {
                        queue.add(id)
                    }
                }

                val files = version.getJSONArray("files")
                val file = (0 until files.length()).map { files.getJSONObject(it) }
                    .let { all -> all.firstOrNull { it.optBoolean("primary") } ?: all.first() }
                val target = File(modsDir, File(file.getString("filename")).name)
                if (target.exists()) continue
                val part = File(modsDir.parentFile, target.name + ".part")
                try {
                    open(file.getString("url")).inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
                    check(part.renameTo(target)) { "Could not save ${target.name}" }
                } finally {
                    part.delete()
                }
            }
        }
    )

    /**
     * Puts the Deadspy look into a freshly installed, isolated version folder.
     * The pack format and data version are read from the game's own jar.
     */
    fun installLook(context: Context, versionDir: File) {
        val jar = versionDir.listFiles()?.firstOrNull { it.extension == "jar" } ?: return
        val info = ZipFile(jar).use { zip ->
            val entry = zip.getEntry("version.json") ?: return
            JSONObject(zip.getInputStream(entry).bufferedReader().readText())
        }
        val version = info.optJSONObject("pack_version") ?: return
        val format = version.optInt("resource_major", version.optInt("resource", 0))
        if (format == 0) return

        val pack = JSONObject().put("description", "Specter Client")
        // 25w31a (format 65) replaced pack_format with a range
        if (format >= 65) pack.put("min_format", format).put("max_format", format)
        else pack.put("pack_format", format)

        val folder = File(versionDir, "resourcepacks").apply { mkdirs() }
        ZipOutputStream(File(folder, PACK_NAME).outputStream().buffered()).use { zip ->
            fun write(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
            fun asset(name: String) = context.assets.open("deadspy_client/$name").use { it.readBytes() }

            write("pack.mcmeta", JSONObject().put("pack", pack).toString().toByteArray())
            write("pack.png", asset("pack.png"))
            val gui = "assets/minecraft/textures/gui"
            for (i in 0..5) {
                write("$gui/title/background/panorama_$i.png", asset("title/background/panorama_$i.png"))
            }
            // Single-image logo and button sprites exist from 1.20.2 (format 18)
            if (format >= 18) {
                write("$gui/title/minecraft.png", asset("title/minecraft.png"))
                listOf("button", "button_highlighted", "button_disabled", "slider", "slider_highlighted").forEach { name ->
                    write("$gui/sprites/widget/$name.png", asset("widget/$name.png"))
                    val scaling = JSONObject().put("type", "nine_slice").put("width", 200).put("height", 20).put("border", 5)
                    write(
                        "$gui/sprites/widget/$name.png.mcmeta",
                        JSONObject().put("gui", JSONObject().put("scaling", scaling)).toString().toByteArray()
                    )
                }
            }
        }

        // Switch the pack on, without touching options a player already has
        val options = File(versionDir, "options.txt")
        if (!options.exists()) {
            val world = info.optInt("world_version", 0)
            if (world > 0) {
                options.writeText("version:$world\nresourcePacks:[\"vanilla\",\"fabric\",\"file/$PACK_NAME\"]\n")
            }
        }
    }
}
