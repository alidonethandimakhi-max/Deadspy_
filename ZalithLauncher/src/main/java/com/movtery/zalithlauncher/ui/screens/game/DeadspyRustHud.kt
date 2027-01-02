package com.movtery.zalithlauncher.ui.screens.game

import android.app.Activity
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.movtery.layer_controller.ControlBoxLayout
import com.movtery.layer_controller.data.HideLayerWhen
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import com.movtery.layer_controller.layout.EmptyControlLayout
import com.movtery.layer_controller.layout.loadLayoutFromFile
import com.movtery.layer_controller.observable.ObservableControlLayout
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.ui.activities.startEditorActivity
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN_SINGLE
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP_SINGLE
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SWITCH_IME
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SWITCH_MENU
import dev.horizon.android.DeadspyEngine
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the engine understands, in the order its own table uses. */
private val engineKeys = ('a'..'z').map { it.toString() } + ('0'..'9').map { it.toString() } + listOf(
    "space", "shift", "ctrl", "esc", "tab", "enter", "f1", "f2", "f3", "f4", "f5", "f6",
    "f11", "slash", "backspace", "pageup", "pagedown", "left", "right", "up", "down",
)

private const val KEY = 0
private const val MOUSE = 1
private const val TURN = 2
private const val RELEASE = 3
private const val SCROLL = 4
private const val HOTBAR = 5

private fun key(name: String, pressed: Boolean) {
    val index = engineKeys.indexOf(name)
    if (index >= 0) DeadspyEngine.send(KEY, index, if (pressed) 1f else 0f, 0f)
}

private fun tapKey(name: String) {
    key(name, true)
    key(name, false)
}

private fun mouse(button: Int, action: Float) = DeadspyEngine.send(MOUSE, button, action, 0f)

private fun glfwName(glfw: String): String = when (val name = glfw.removePrefix("GLFW_KEY_").lowercase()) {
    "left_shift", "right_shift" -> "shift"
    "left_control", "right_control" -> "ctrl"
    "escape" -> "esc"
    "page_up" -> "pageup"
    "page_down" -> "pagedown"
    else -> name
}

/** Keeps Compose alive in windows that belong to a plain NativeActivity. */
private class HudOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * Deadspy's control layout, FPS button and game menu over the Rust engine.
 * While a world is being played they take the touches; in the game's own menus they step aside.
 */
class DeadspyRustHud(private val activity: Activity) {
    private val windows = activity.windowManager
    private val handler = Handler(Looper.getMainLooper())
    private val owner = HudOwner()
    private val prefs = activity.getSharedPreferences("deadspy_rust_hud", Activity.MODE_PRIVATE)

    private var playing by mutableStateOf(false)
    private var fps by mutableIntStateOf(0)
    private var menuOpen by mutableStateOf(false)
    private var showFps by mutableStateOf(prefs.getBoolean("fps", true))
    private var hotbarTouch by mutableStateOf(prefs.getBoolean("hotbar", true))
    private var opacity by mutableFloatStateOf(
        prefs.getFloat("opacity", (GameUiSettings.controlsOpacity.getValue() / 100f).coerceIn(0.1f, 1f))
    )
    private var sensitivity by mutableFloatStateOf(prefs.getFloat("sensitivity", 1f))
    private var layout by mutableStateOf<ObservableControlLayout?>(null)

    private val occupied = mutableSetOf<PointerId>()
    private val moveOnly = mutableSetOf<PointerId>()

    private var controls: ComposeView? = null
    private var ball: ComposeView? = null
    private lateinit var controlsParams: WindowManager.LayoutParams
    private lateinit var ballParams: WindowManager.LayoutParams

    private val poll = object : Runnable {
        override fun run() {
            val state = DeadspyEngine.state()
            val now = state and 1 == 1
            fps = state shr 1
            if (now != playing) {
                playing = now
                if (!now) releaseAll()
                updateTouchable()
            }
            handler.postDelayed(this, 150)
        }
    }

    fun show() {
        loadLayout()
        controlsParams = params(WindowManager.LayoutParams.MATCH_PARENT)
        controls = view { Controls() }.also { windows.addView(it, controlsParams) }
        ballParams = params(WindowManager.LayoutParams.WRAP_CONTENT).apply {
            x = prefs.getInt("x", 120)
            y = prefs.getInt("y", 80)
        }
        ball = view { Ball() }.also { windows.addView(it, ballParams) }
        updateTouchable()
        DeadspyEngine.overlay(true)
        handler.post(poll)
    }

    /** Also picks up changes made in the layout editor. */
    fun resume() {
        loadLayout()
    }

    fun pause() {
        releaseAll()
    }

    fun close() {
        handler.removeCallbacks(poll)
        releaseAll()
        DeadspyEngine.overlay(false)
        listOfNotNull(controls, ball).forEach { runCatching { windows.removeViewImmediate(it) } }
        controls = null
        ball = null
        owner.destroy()
    }

    private fun releaseAll() {
        occupied.clear()
        moveOnly.clear()
        DeadspyEngine.send(RELEASE, 0, 0f, 0f)
    }

    private fun params(size: Int) = WindowManager.LayoutParams(
        size, size,
        WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        token = activity.window.decorView.windowToken
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun view(content: @Composable () -> Unit) = ComposeView(activity).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Color(0xFF34D399), surfaceContainer = Color(0xF20B1512)),
                content = content
            )
        }
    }

    private fun updateTouchable() {
        val view = controls ?: return
        val off = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        controlsParams.flags =
            if (playing || menuOpen) controlsParams.flags and off.inv() else controlsParams.flags or off
        runCatching { windows.updateViewLayout(view, controlsParams) }
    }

    private fun toggleMenu() {
        menuOpen = !menuOpen
        if (menuOpen) releaseAll()
        updateTouchable()
    }

    private fun layoutFiles(): List<File> = PathManager.DIR_CONTROL_LAYOUTS.listFiles()
        ?.filter { it.isFile && it.extension.equals("json", true) }
        ?.sortedBy { it.name }
        .orEmpty()

    private fun layoutFile(): File? {
        val chosen = prefs.getString("layout", null) ?: ControlSettings.controlLayout.getValue()
        val files = layoutFiles()
        return files.firstOrNull { it.name == chosen } ?: files.firstOrNull()
    }

    private fun loadLayout() {
        val loaded = layoutFile()?.let { runCatching { loadLayoutFromFile(it) }.getOrNull() }
        layout = ObservableControlLayout(loaded ?: EmptyControlLayout)
    }

    private val events = EventHandler { event, pressed -> onEvent(event, pressed) }

    private fun onEvent(event: ClickEvent, pressed: Boolean) {
        val name = event.key
        if (name.startsWith("GLFW_MOUSE_")) {
            val button = when {
                name.endsWith("LEFT") -> 0
                name.endsWith("RIGHT") -> 1
                else -> 2
            }
            mouse(button, if (pressed) 1f else 0f)
            return
        }
        when (event.type) {
            ClickEvent.Type.Key -> key(glfwName(name), pressed)
            ClickEvent.Type.LauncherEvent -> if (pressed) {
                when (name) {
                    LAUNCHER_EVENT_SWITCH_MENU -> toggleMenu()
                    LAUNCHER_EVENT_SWITCH_IME -> tapKey("t")
                    LAUNCHER_EVENT_SCROLL_UP, LAUNCHER_EVENT_SCROLL_UP_SINGLE -> DeadspyEngine.send(SCROLL, -1, 0f, 0f)
                    LAUNCHER_EVENT_SCROLL_DOWN, LAUNCHER_EVENT_SCROLL_DOWN_SINGLE -> DeadspyEngine.send(SCROLL, 1, 0f, 0f)
                }
            }
            else -> Unit
        }
    }

    /** Drag turns the camera, a tap uses or places, holding still attacks or mines. */
    private fun Modifier.lookPad() = pointerInput(Unit) {
        class Finger(val x: Float, val y: Float, val since: Long) {
            var moved = false
            var holding = false
            var timer: Job? = null
        }
        coroutineScope {
            val scope = this
            val fingers = HashMap<PointerId, Finger>()
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    event.changes.forEach { change ->
                        val finger = fingers[change.id]
                        if (finger == null) {
                            if (change.pressed && !change.previousPressed && change.id !in occupied) {
                                val new = Finger(change.position.x, change.position.y, change.uptimeMillis)
                                fingers[change.id] = new
                                if (change.id !in moveOnly) {
                                    new.timer = scope.launch {
                                        delay(400)
                                        if (!new.moved) {
                                            new.holding = true
                                            mouse(0, 1f)
                                        }
                                    }
                                }
                            }
                        } else if (change.pressed) {
                            if (hypot(change.position.x - finger.x, change.position.y - finger.y) > viewConfiguration.touchSlop) {
                                finger.moved = true
                            }
                            if (finger.moved) {
                                val scale = 0.18f * sensitivity
                                val dx = change.position.x - change.previousPosition.x
                                val dy = change.position.y - change.previousPosition.y
                                DeadspyEngine.send(TURN, 0, dx * scale, dy * scale)
                            }
                            change.consume()
                        } else {
                            finger.timer?.cancel()
                            if (finger.holding) {
                                mouse(0, 0f)
                            } else if (!finger.moved && change.id !in moveOnly && change.uptimeMillis - finger.since < 400) {
                                mouse(1, 2f)
                            }
                            fingers.remove(change.id)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Controls() {
        Box(Modifier.fillMaxSize()) {
            if (playing) {
                ControlBoxLayout(
                    modifier = Modifier.fillMaxSize(),
                    observedLayout = layout,
                    eventHandler = events,
                    checkOccupiedPointers = { occupied.contains(it) },
                    opacity = { opacity },
                    markPointerAsMoveOnly = { moveOnly.add(it) },
                    onOccupiedPointer = { occupied.add(it) },
                    onReleasePointer = {
                        occupied.remove(it)
                        moveOnly.remove(it)
                    },
                    isCursorGrabbing = true,
                    hideLayerWhen = HideLayerWhen.None,
                    isDark = true
                ) {
                    Box(Modifier.fillMaxSize().lookPad())
                    if (hotbarTouch) {
                        // Invisible slots over the game's hotbar
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.4f)
                                .height(34.dp)
                        ) {
                            repeat(9) { slot ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .pointerInput(slot) {
                                            detectTapGestures(onPress = { DeadspyEngine.send(HOTBAR, slot, 0f, 0f) })
                                        }
                                )
                            }
                        }
                    }
                }
            }
            if (menuOpen) Menu()
        }
    }

    @Composable
    private fun Ball() {
        Row(
            modifier = Modifier
                .background(Color(0xD904120D), RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { prefs.edit().putInt("x", ballParams.x).putInt("y", ballParams.y).apply() }
                    ) { change, amount ->
                        change.consume()
                        ballParams.x += amount.x.roundToInt()
                        ballParams.y += amount.y.roundToInt()
                        ball?.let { runCatching { windows.updateViewLayout(it, ballParams) } }
                    }
                }
                .clickable { toggleMenu() }
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(R.drawable.img_launcher), null, Modifier.size(16.dp))
            if (showFps) {
                Text(
                    " ${if (fps > 0) fps else "-"} FPS",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }

    @Composable
    private fun Menu() {
        var confirmClose by remember { mutableStateOf(false) }

        @Composable
        fun action(text: String, run: () -> Unit) {
            FilledTonalButton(onClick = run, modifier = Modifier.fillMaxWidth()) { Text(text) }
        }

        /** Closes the menu, then sends the key once the engine has the screen back. */
        fun game(name: String) {
            toggleMenu()
            tapKey(name)
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) { detectTapGestures { toggleMenu() } }
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(300.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = Color.White
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Game Menu", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    action("Resume") { toggleMenu() }
                    action("Pause menu") { game("esc") }
                    action("Inventory") { game("e") }
                    action("Chat / keyboard") { game("t") }
                    action("Debug screen (F3)") { game("f3") }

                    @Composable
                    fun switch(text: String, on: Boolean, change: (Boolean) -> Unit) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text, Modifier.weight(1f))
                            Switch(checked = on, onCheckedChange = change)
                        }
                    }
                    switch("FPS display", showFps) {
                        showFps = it
                        prefs.edit().putBoolean("fps", it).apply()
                    }
                    switch("Tap hotbar to select", hotbarTouch) {
                        hotbarTouch = it
                        prefs.edit().putBoolean("hotbar", it).apply()
                    }

                    Text("Control layout opacity ${(opacity * 100).roundToInt()}%")
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        onValueChangeFinished = { prefs.edit().putFloat("opacity", opacity).apply() },
                        valueRange = 0.1f..1f
                    )
                    Text("Camera speed ${(sensitivity * 100).roundToInt()}%")
                    Slider(
                        value = sensitivity,
                        onValueChange = { sensitivity = it },
                        onValueChangeFinished = { prefs.edit().putFloat("sensitivity", sensitivity).apply() },
                        valueRange = 0.3f..3f
                    )

                    Text("Replace control layout", color = MaterialTheme.colorScheme.primary)
                    val current = layoutFile()
                    remember { layoutFiles() }.forEach { file ->
                        val title = remember(file) {
                            runCatching { loadLayoutFromFile(file).info.name.default }.getOrDefault(file.nameWithoutExtension)
                        }
                        action(if (file.name == current?.name) "● $title" else title) {
                            prefs.edit().putString("layout", file.name).apply()
                            releaseAll()
                            loadLayout()
                            toggleMenu()
                        }
                    }
                    action("Edit control layout") {
                        val file = layoutFile() ?: return@action
                        toggleMenu()
                        startEditorActivity(activity, file)
                    }
                    action(if (confirmClose) "Tap again: unsaved progress may be lost" else "Force Close") {
                        if (confirmClose) Process.killProcess(Process.myPid()) else confirmClose = true
                    }
                }
            }
        }
    }
}
