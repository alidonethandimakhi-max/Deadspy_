package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.BuildConfig
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.getAccountTypeName
import com.movtery.zalithlauncher.game.account.wardrobe.cape.AccountCapeStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.AccountSkinStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.ResolvedAccountSkin
import com.movtery.zalithlauncher.game.account.wardrobe.skin.toArmModel
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.unit.getOrMin
import com.movtery.zalithlauncher.ui.components.PetModelView
import com.movtery.zalithlauncher.ui.screens.splash.DeadspyIntroState
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the home screen can open. */
class DeadspyNav(
    val play: () -> Unit,
    val versions: () -> Unit,
    val versionSettings: () -> Unit,
    val mods: () -> Unit,
    val worlds: () -> Unit,
    val settings: () -> Unit,
    val account: () -> Unit,
    val download: () -> Unit,
    val files: () -> Unit,
    val multiplayer: () -> Unit,
)

private val RustAccent = Color(0xFFFF7A2F)

/** The design is drawn on a fixed canvas and scaled, so nothing gets cut off on small screens. */
private const val DESIGN_WIDTH = 840f
private const val DESIGN_HEIGHT = 400f

@Composable
fun DeadspyHome(nav: DeadspyNav, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val scale = minOf(maxWidth.value / DESIGN_WIDTH, maxHeight.value / DESIGN_HEIGHT)
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * scale, density.fontScale.coerceAtMost(1.1f))
        ) {
            HomeContent(nav)
        }
    }
}

@Composable
private fun HomeContent(nav: DeadspyNav) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rust = DeadspyEdition.rust
    val accent = if (rust) RustAccent else MaterialTheme.colorScheme.primary
    var showRustSettings by remember { mutableStateOf(false) }
    var showEmotes by remember { mutableStateOf(false) }

    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val skinRevision by AccountSkinStore.revision.collectAsStateWithLifecycle()
    val wardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()
    var skin by remember { mutableStateOf<ResolvedAccountSkin?>(null) }
    var cape by remember { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(account, skinRevision, wardrobe) {
        withContext(Dispatchers.IO) {
            skin = runCatching { account?.let(AccountSkinStore::currentSkin) }.getOrNull()
            cape = runCatching { account?.let { AccountCapeStore.currentCape(it)?.bytes } }.getOrNull()
        }
    }
    val version by VersionsManager.currentVersion.collectAsStateWithLifecycle()

    // Edition switch: a coloured wave sweeps the screen, the content changes underneath it
    val wipe = remember { Animatable(0f) }
    var wipeToRust by remember { mutableStateOf(false) }
    fun switchEdition() {
        if (wipe.isRunning) return
        wipeToRust = !DeadspyEdition.rust
        scope.launch {
            wipe.snapTo(0f)
            wipe.animateTo(1f, tween(450))
            DeadspyEdition.toggle()
            wipe.animateTo(2f, tween(650))
            wipe.snapTo(0f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Header(rust, accent, nav, ::switchEdition, { showEmotes = true })

            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier.width(132.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SideItem(R.drawable.ic_home_filled, "Home", accent, selected = true) {}
                    if (rust) {
                        SideItem(R.drawable.ic_settings_filled, "Rust Settings", accent) { showRustSettings = true }
                        SideItem(R.drawable.ic_coffee_filled, "Java Edition", accent) { switchEdition() }
                    } else {
                        SideItem(R.drawable.ic_package_2_outlined, "Versions", accent, onClick = nav.versions)
                        SideItem(R.drawable.ic_extension_outlined, "Mods", accent, onClick = nav.mods)
                        SideItem(R.drawable.ic_image_outlined, "Worlds", accent, onClick = nav.worlds)
                        SideItem(R.drawable.ic_settings_filled, "Settings", accent, onClick = nav.settings)
                    }
                    Spacer(Modifier.weight(1f))
                    Glass(accent, Modifier.fillMaxWidth().height(48.dp), onClick = nav.account) {
                        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.Center) {
                            Label(if (rust) "Java account" else account?.username ?: "Add account", 13, bold = true)
                            Label(
                                account?.let { getAccountTypeName(it) } ?: "Tap to sign in",
                                10, color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Hero(
                            accent = accent,
                            skin = skin,
                            cape = cape,
                            onClick = { showEmotes = true },
                            modifier = Modifier.weight(0.85f).fillMaxHeight()
                        )
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                        ) {
                            Row {
                                Text("Ready to ", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White)
                                Text("Play", fontSize = 34.sp, fontWeight = FontWeight.Black, color = accent)
                            }
                            Label(
                                if (rust) "Rust powered. Vulkan fast." else "Your Minecraft journey awaits...",
                                13, color = Color.White.copy(alpha = 0.65f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Glass(accent, Modifier.weight(1f).height(54.dp), onClick = if (rust) ({}) else nav.versions) {
                                    Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                                        Label("Selected Version", 10, color = Color.White.copy(alpha = 0.6f))
                                        Label(
                                            if (rust) "Java 26.3 on Rust engine"
                                            else version?.getVersionName() ?: "Install a version",
                                            16, bold = true
                                        )
                                    }
                                }
                                if (!rust && version != null) {
                                    IconTile(R.drawable.ic_info_outlined, accent, 54.dp, nav.versionSettings)
                                }
                            }
                            PlayButton(accent) {
                                if (rust) context.launchRustEdition() else nav.play()
                            }
                        }
                    }

                    Row(Modifier.height(52.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        if (rust) {
                            Stat(accent, R.drawable.ic_build_filled, "Engine", "Rust", cell) { showRustSettings = true }
                            Stat(accent, R.drawable.ic_videogame_asset_outlined, "Renderer", "Vulkan", cell) { showRustSettings = true }
                            Stat(accent, R.drawable.ic_android_filled, "Needs", "Android 9+", cell) { showRustSettings = true }
                        } else {
                            val java = if (GameSettings.autoPickJavaRuntime.state) "Auto"
                                else GameSettings.javaRuntime.state.ifEmpty { "Auto" }
                            val memory = GameSettings.ramAllocation.state ?: GameSettings.ramAllocation.getOrMin()
                            Stat(accent, R.drawable.ic_coffee_filled, "Java Runtime", java, cell, nav.settings)
                            Stat(accent, R.drawable.ic_image_filled, "Graphics", "Renderer & video", cell, nav.settings)
                            Stat(accent, R.drawable.ic_dashboard_outlined, "Memory", "$memory MB", cell, nav.settings)
                        }
                    }
                }
            }

            Glass(accent, Modifier.fillMaxWidth().height(32.dp)) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(
                        "DEADSPY LAUNCHER v${BuildConfig.VERSION_NAME}" + if (rust) "  •  RUST EDITION" else "  •  JAVA EDITION",
                        11, color = accent, bold = true
                    )
                    Spacer(Modifier.weight(1f))
                    Label("More features. Better performance.", 10, color = Color.White.copy(alpha = 0.6f))
                }
            }
        }

        if (wipe.value > 0f) {
            val color = if (wipeToRust) RustAccent else MaterialTheme.colorScheme.primary
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val grow = if (wipe.value <= 1f) wipe.value else 1f
                    val fade = if (wipe.value <= 1f) 1f else 2f - wipe.value
                    val reach = size.maxDimension * 1.2f
                    drawCircle(lerp(Color.Black, color, 0.25f).copy(alpha = fade), reach * grow, center)
                    drawCircle(color.copy(alpha = fade), reach * grow, center, style = Stroke(10.dp.toPx()))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        val v = wipe.value
                        alpha = if (v <= 1f) v else (2f - v).coerceIn(0f, 1f)
                        scaleX = 0.7f + v * 0.25f
                        scaleY = 0.7f + v * 0.25f
                    }
                ) {
                    Icon(
                        painter = painterResource(
                            if (wipeToRust) R.drawable.ic_settings_filled else R.drawable.ic_coffee_filled
                        ),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(86.dp).graphicsLayer { rotationZ = wipe.value * 220f }
                    )
                    Text(
                        if (wipeToRust) "RUST EDITION" else "JAVA EDITION",
                        fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 8.sp
                    )
                }
            }
        }
    }

    if (showEmotes) {
        DeadspyEmoteWheel(skin?.bytes, cape, skin?.model?.toArmModel(), onClose = { showEmotes = false })
    }

    if (showRustSettings) {
        AlertDialog(
            onDismissRequest = { showRustSettings = false },
            title = { Text("Rust Edition settings") },
            text = {
                Text(
                    "Video, controls and sign-in are set inside the Rust game's own menu. " +
                        "It keeps its worlds and accounts separate from Java. " +
                        "Needs Android 9+, Vulkan and a Minecraft: Java Edition account. " +
                        "Forge and Fabric mods do not work here.\n\n" +
                        "Engine: Starling / Horizon Android by its community authors (MIT licence)."
                )
            },
            confirmButton = {
                TextButton(onClick = { showRustSettings = false; context.launchRustEdition() }) {
                    Text("Open Rust menu")
                }
            },
            dismissButton = { TextButton(onClick = { showRustSettings = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun Header(
    rust: Boolean,
    accent: Color,
    nav: DeadspyNav,
    onSwitch: () -> Unit,
    onEmotes: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().height(46.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(painterResource(R.drawable.img_launcher), null, Modifier.size(40.dp))
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Row {
                Text("DEADSPY ", fontSize = 19.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1)
                Text("LAUNCHER", fontSize = 19.sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
            }
            Text(
                "UNOFFICIAL MODIFIED VERSION",
                fontSize = 9.sp, letterSpacing = 3.sp, color = Color.White.copy(alpha = 0.6f), maxLines = 1
            )
        }
        Glass(accent, Modifier.width(92.dp).height(38.dp), onClick = onSwitch) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Label(if (rust) "⚙ RUST" else "☕ JAVA", 13, color = accent, bold = true)
            }
        }
        TextTile("★", accent, onEmotes)
        TextTile("◐", accent) {
            android.widget.Toast.makeText(context, nextDeadspyTheme(), android.widget.Toast.LENGTH_SHORT).show()
        }
        TextTile("⟳", accent) { DeadspyIntroState.replay++ }
        IconTile(R.drawable.ic_folder_filled, accent, 38.dp, nav.files)
        IconTile(R.drawable.ic_group_filled, accent, 38.dp, nav.multiplayer)
        IconTile(R.drawable.ic_download_2_filled, accent, 38.dp, nav.download)
        IconTile(R.drawable.ic_settings_filled, accent, 38.dp, nav.settings)
    }
}

/** The player on a glowing pad, performing the chosen emote. */
@Composable
private fun Hero(
    accent: Color,
    skin: ResolvedAccountSkin?,
    cape: ByteArray?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { time.floatValue = ((it - start) % 3_600_000L) / 1000f }
        }
    }
    val emote = DeadspyEmote.current

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time.floatValue
            val base = Offset(size.width / 2f, size.height * 0.86f)
            drawCircle(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent), base, size.width * 0.55f),
                size.width * 0.55f, base
            )
            repeat(3) { i ->
                val wide = size.width * (0.42f + i * 0.17f)
                val tall = wide * 0.2f
                drawArc(
                    accent.copy(alpha = 0.8f - i * 0.22f),
                    startAngle = t * (50f + i * 30f) * if (i % 2 == 0) 1f else -1f,
                    sweepAngle = 260f, useCenter = false,
                    topLeft = base - Offset(wide / 2f, tall / 2f), size = Size(wide, tall),
                    style = Stroke(2.dp.toPx())
                )
            }
            repeat(14) { i ->
                val seed = (i * 0.618034f) % 1f
                val rise = (t * (0.12f + seed * 0.1f) + seed) % 1f
                val x = base.x + cos(seed * 20f + t * 0.6f) * size.width * 0.36f
                drawCircle(accent.copy(alpha = 1f - rise), (1f + i % 3) * density, Offset(x, base.y - rise * size.height * 0.75f))
            }
        }
        if (emote == PetAnimation.PowerUp || emote == PetAnimation.Void || emote == PetAnimation.Galaxy) {
            DeadspyAura(emote, time.floatValue, Modifier.fillMaxSize())
        }
        val float = rememberInfiniteTransition(label = "float").animateFloat(
            0f, 6.283f, infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart), label = "f"
        )
        PetModelView(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 14.dp)
                .graphicsLayer { translationY = sin(float.value) * 3.dp.toPx() },
            skin = skin?.bytes,
            cape = cape,
            arm = skin?.model?.toArmModel(),
            yaw = if (emote == PetAnimation.Spin) time.floatValue * 7f else 0.45f,
            animation = emote,
            tapReaction = PetTapReaction.None,
            dragYaw = false,
            gazeEnabled = false,
        )
        // Catches taps above the model so a tap opens the wheel
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
        )
        Label(
            "Tap for emotes", 10,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun Glass(
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val color = lerp(Color.Black, accent, 0.14f).copy(alpha = 0.68f)
    val border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    if (onClick == null) {
        Surface(modifier = modifier, shape = shape, color = color, border = border, contentColor = Color.White) {
            Box(contentAlignment = Alignment.CenterStart) { content() }
        }
    } else {
        Surface(
            onClick = onClick, modifier = modifier, shape = shape, color = color,
            border = border, contentColor = Color.White
        ) {
            Box(contentAlignment = Alignment.CenterStart) { content() }
        }
    }
}

@Composable
private fun Label(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    bold: Boolean = false,
) {
    Text(
        text, modifier = modifier, fontSize = size.sp, color = color, maxLines = 1,
        overflow = TextOverflow.Ellipsis, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )
}

@Composable
private fun SideItem(icon: Int, text: String, accent: Color, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.3f),
        border = if (selected) BorderStroke(1.dp, accent) else null,
        contentColor = Color.White
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = if (selected) accent else Color.White)
            Label(text, 12, bold = selected)
        }
    }
}

@Composable
private fun IconTile(icon: Int, accent: Color, side: Dp, onClick: () -> Unit) {
    Glass(accent, Modifier.size(side), onClick) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(19.dp))
        }
    }
}

@Composable
private fun TextTile(symbol: String, accent: Color, onClick: () -> Unit) {
    Glass(accent, Modifier.size(38.dp), onClick) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 17.sp, maxLines = 1)
        }
    }
}

@Composable
private fun Stat(accent: Color, icon: Int, title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Glass(accent, modifier, onClick) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), tint = accent)
            Column {
                Label(title, 10, color = Color.White.copy(alpha = 0.6f))
                Label(value, 13, bold = true)
            }
        }
    }
}

/** Big glowing button with a light sweeping across it. */
@Composable
private fun PlayButton(accent: Color, onClick: () -> Unit) {
    val sweep by rememberInfiniteTransition(label = "play").animateFloat(
        -0.5f, 1.8f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "sweep"
    )
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(16.dp),
        color = lerp(Color.Black, accent, 0.75f),
        border = BorderStroke(2.dp, lerp(accent, Color.White, 0.45f)),
        shadowElevation = 14.dp,
        contentColor = Color.White
    ) {
        Box(
            Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent))),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width * sweep
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.3f), Color.Transparent),
                        startX = x, endX = x + size.width * 0.25f
                    )
                )
            }
            Text("▶  PLAY", fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        }
    }
}
