package com.movtery.zalithlauncher.ui.screens.content

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.setting.launcherMMKV
import java.io.File

/** Which edition the home screen shows. */
object DeadspyEdition {
    private const val KEY = "deadspyRustEdition"

    var rust by mutableStateOf(launcherMMKV().getBoolean(KEY, false))
        private set

    fun toggle() {
        rust = !rust
        launcherMMKV().putBoolean(KEY, rust)
    }
}

/**
 * Starts the bundled Rust engine (Starling / Horizon Android, MIT) in its own process.
 * [engineMenu] shows the engine's own screen, needed only for Microsoft sign-in.
 */
fun Context.launchRustEdition(engineMenu: Boolean = false) {
    val message = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.P -> "Rust edition needs Android 9 or newer"
        !File(applicationInfo.nativeLibraryDir, "libhorizon_android.so").exists() ->
            "This build does not include the Rust engine (arm64 only)"
        else -> null
    }
    if (message != null) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        return
    }
    // The engine reads this file and goes straight into the game instead of showing its own launcher.
    val autoplay = File(filesDir, "deadspy-autoplay")
    runCatching { if (engineMenu) autoplay.delete() else autoplay.writeText("1") }
    runCatching {
        startActivity(Intent().setClassName(this, "dev.horizon.android.HorizonActivity"))
    }.onFailure {
        Toast.makeText(this, "Rust edition failed to start: ${it.message}", Toast.LENGTH_LONG).show()
    }
}
