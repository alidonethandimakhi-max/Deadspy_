package com.movtery.zalithlauncher.ui.screens.content

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.system.Os
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import dev.horizon.android.DeadspyEngine
import java.io.File
import kotlinx.coroutines.delay

/** First-time download of the Rust edition's game files, shown inside Deadspy. */
object DeadspyRustInstall {
    var running by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun ready(context: Context): Boolean {
        val root = File(context.filesDir, ".local/horizon-client/26.3")
        return File(root, "android-downloads-v2.json").isFile && File(root, "audio-complete.json").isFile
    }

    /** Runs on its own thread, so closing the window does not stop it. */
    fun start(context: Context) {
        if (running) return
        running = true
        error = null
        val app = context.applicationContext
        Thread {
            val failure = runCatching {
                val errorFile = File(app.filesDir, "deadspy-install-error.txt")
                errorFile.delete()
                File(app.filesDir, "deadspy-install.txt").delete()
                // The engine unpacks its own data from this archive
                val data = File(app.filesDir, "engine-data.partial")
                app.assets.open("engine-data.zip").use { input -> data.outputStream().use { input.copyTo(it) } }
                check(data.renameTo(File(app.filesDir, "engine-data.zip"))) { "Could not save the engine data" }
                Os.setenv("DEADSPY_HOME", app.filesDir.absolutePath, true)
                Os.setenv("DEADSPY_CACHE", app.cacheDir.absolutePath, true)
                if (DeadspyEngine.install() == 0) null
                else runCatching { errorFile.readText() }.getOrDefault("Download failed")
            }.getOrElse { it.message ?: "Download failed" }
            Handler(Looper.getMainLooper()).post {
                error = failure
                running = false
            }
        }.start()
    }
}

@Composable
fun DeadspyRustDownloadDialog(onClose: () -> Unit, onPlay: () -> Unit) {
    val context = LocalContext.current
    var stage by remember { mutableStateOf("") }
    var fraction by remember { mutableStateOf<Float?>(null) }
    val running = DeadspyRustInstall.running
    val ready = !running && DeadspyRustInstall.ready(context)

    val view = LocalView.current
    LaunchedEffect(running) {
        view.keepScreenOn = running
        while (running) {
            runCatching { File(context.filesDir, "deadspy-install.txt").readText().split('\t') }.getOrNull()
                ?.takeIf { it.size == 3 }
                ?.let { (name, done, total) ->
                    stage = name
                    val all = total.toFloatOrNull() ?: 0f
                    fraction = if (all > 0f) ((done.toFloatOrNull() ?: 0f) / all).coerceIn(0f, 1f) else null
                }
            delay(300)
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Rust Edition • Minecraft 26.3") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    running -> {
                        Text(stage.ifEmpty { "Starting..." })
                        val value = fraction
                        if (value == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
                            Text("${(value * 100).toInt()}%")
                        }
                        Text("Keep Deadspy open while this runs.")
                    }
                    ready -> Text("Download complete. Ready to play.")
                    else -> {
                        Text("The game files are downloaded from Mojang once, then Play starts straight away.")
                        DeadspyRustInstall.error?.let { Text("Failed: $it") }
                    }
                }
            }
        },
        confirmButton = {
            when {
                running -> {}
                ready -> TextButton(onClick = { onClose(); onPlay() }) { Text("PLAY") }
                else -> TextButton(onClick = { DeadspyRustInstall.start(context) }) {
                    Text(if (DeadspyRustInstall.error == null) "Download" else "Retry")
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(if (running) "Hide" else "Close") } }
    )
}
