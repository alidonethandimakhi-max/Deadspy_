package com.movtery.zalithlauncher.ui.screens.content

import kotlinx.coroutines.launch
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.ui.screens.splash.DeadspyIntroState
import com.movtery.zalithlauncher.setting.LauncherSettings
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.rememberCoroutineScope
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.movtery.petlib.ArmModel
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.ui.components.PetModelView
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private val emotes = listOf(
    "6-7" to PetAnimation.SixSeven,
    "Wave" to PetAnimation.Wave,
    "Dance" to PetAnimation.Dance,
    "Walk" to PetAnimation.Walking,
    "Jump" to PetAnimation.Jump,
    "Cheer" to PetAnimation.Cheer,
    "Bow" to PetAnimation.Bow,
    "Nod" to PetAnimation.Nod,
    "Power Up" to PetAnimation.PowerUp,
    "Void" to PetAnimation.Void,
    "UI Galaxy" to PetAnimation.Galaxy,
    "Spin" to PetAnimation.Spin,
    "Dab" to PetAnimation.Dab,
    "Floss" to PetAnimation.Floss,
    "Clap" to PetAnimation.Clap,
    "Sit" to PetAnimation.Sit,
)

private const val PAGE = 8

private class DeadspyTheme(val name: String, val color: Long, val wallpaper: String)

private val themes = listOf(
    DeadspyTheme("Emerald", 0xFF10B981, "deadspy_wallpaper.jpg"),
    DeadspyTheme("Flame", 0xFFF59E0B, "deadspy_flame.jpg"),
    DeadspyTheme("Void", 0xFF8B5CF6, "deadspy_void.jpg"),
    DeadspyTheme("Galaxy", 0xFF3B82F6, "deadspy_galaxy.jpg"),
)

/** Particles drawn behind the model for the aura emotes. */
@Composable
private fun Aura(emote: PetAnimation, time: Float, modifier: Modifier) {
    val colors = when (emote) {
        PetAnimation.PowerUp -> listOf(Color(0xFFFDE047), Color(0xFFF97316))
        PetAnimation.Void -> listOf(Color(0xFFA855F7), Color(0xFF4C1D95))
        PetAnimation.Galaxy -> listOf(Color(0xFFE0E7FF), Color(0xFF38BDF8), Color(0xFFE879F9))
        else -> return
    }
    Canvas(modifier) {
        val unit = size.minDimension
        drawCircle(
            Brush.radialGradient(listOf(colors.last().copy(alpha = 0.55f), Color.Transparent), center, unit * 0.6f),
            unit * 0.6f
        )
        repeat(70) { i ->
            val seed = (i * 0.618034f) % 1f
            val color = colors[i % colors.size]
            if (emote == PetAnimation.PowerUp) {
                val p = (time * (0.8f + seed) + seed * 7f) % 1f
                val x = center.x + (seed - 0.5f) * unit * 0.8f * (1f - p * 0.6f)
                val y = size.height * (0.95f - p * 0.9f)
                drawLine(
                    color.copy(alpha = 1f - p), Offset(x, y), Offset(x, y - unit * 0.09f * (1f - p)),
                    strokeWidth = unit * 0.022f, cap = StrokeCap.Round
                )
            } else {
                val turn = if (emote == PetAnimation.Void) -1.6f else 0.8f
                val radius = unit * (0.12f + 0.42f * ((seed + time * 0.1f) % 1f))
                val angle = i * 2.39996f + time * turn
                drawCircle(
                    color.copy(alpha = 0.85f), unit * (0.006f + seed * 0.012f),
                    center + Offset(cos(angle) * radius, sin(angle) * radius * 0.6f)
                )
            }
        }
    }
}

/** Horizon Android / Starling: a separate, community-made Rust client. */
private const val RUST_PACKAGE = "dev.horizon.android"
private const val RUST_DOWNLOAD = "https://github.com/starling-client/starling/releases"

private fun Context.tryOpen(intent: Intent) {
    runCatching { startActivity(intent) }
        .onFailure { Toast.makeText(this, "Unable to open", Toast.LENGTH_SHORT).show() }
}

@Composable
fun DeadspyQuickActions(
    skin: ByteArray?,
    cape: ByteArray?,
    arm: ArmModel?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showEmotes by remember { mutableStateOf(false) }
    var showRust by remember { mutableStateOf(false) }
    val background = LocalBackgroundViewModel.current
    val scope = rememberCoroutineScope()

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(onClick = { showEmotes = true }) { Text("★", maxLines = 1) }
        FilledTonalButton(
            onClick = {
                val current = themes.indexOfFirst {
                    Color(it.color).toArgb() == LauncherSettings.launcherCustomColor.getValue()
                }
                val next = themes[(current + 1) % themes.size]
                LauncherSettings.launcherColorTheme.save(ColorThemeType.CUSTOM)
                LauncherSettings.launcherCustomColor.save(Color(next.color).toArgb())
                scope.launch {
                    runCatching { background?.importAsset(context, next.wallpaper) }
                }
                Toast.makeText(context, next.name, Toast.LENGTH_SHORT).show()
            }
        ) { Text("◐", maxLines = 1) }
        FilledTonalButton(onClick = { DeadspyIntroState.replay++ }) { Text("⟳", maxLines = 1) }
        FilledTonalButton(
            onClick = {
                val launch = context.packageManager.getLaunchIntentForPackage(RUST_PACKAGE)
                if (launch != null) context.tryOpen(launch) else showRust = true
            }
        ) { Text("⚙", maxLines = 1) }
    }

    if (showRust) {
        AlertDialog(
            onDismissRequest = { showRust = false },
            title = { Text("Rust Edition") },
            text = {
                Text(
                    "Rust Edition is a separate community app (Starling), not made by " +
                        "Mojang or Deadspy. Install its arm64 APK, then tap Rust again. " +
                        "You need to own Minecraft: Java Edition."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRust = false
                        context.tryOpen(Intent(Intent.ACTION_VIEW, RUST_DOWNLOAD.toUri()))
                    }
                ) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = { showRust = false }) { Text("Cancel") }
            }
        )
    }

    if (showEmotes) {
        EmoteWheel(skin, cape, arm, onClose = { showEmotes = false })
    }
}

@Composable
private fun EmoteWheel(
    skin: ByteArray?,
    cape: ByteArray?,
    arm: ArmModel?,
    onClose: () -> Unit,
) {
    var selected by remember { mutableStateOf(0) }
    var auto by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    var time by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { time = (it - start) / 1000f }
        }
    }
    LaunchedEffect(auto) {
        while (auto) {
            delay(3000)
            selected = (selected + 1) % emotes.size
            page = selected / PAGE
        }
    }
    val scheme = MaterialTheme.colorScheme
    val glass = scheme.surfaceContainer.copy(alpha = 0.9f)
    val edge = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f))

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.9f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = glass,
                border = edge
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("EMOTES", fontWeight = FontWeight.Black, color = scheme.primary)
                    val emote = emotes[selected].second
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Aura(emote, time, Modifier.fillMaxSize())
                        PetModelView(
                            modifier = Modifier.fillMaxSize(),
                            skin = skin,
                            cape = cape,
                            arm = arm,
                            yaw = if (emote == PetAnimation.Spin) time * 7f else 0.4f,
                            animation = emote,
                            tapReaction = PetTapReaction.None,
                            gazeEnabled = false,
                            safeArea = 0.dp
                        )
                    }
                    Text(emotes[selected].first, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { auto = true }) {
                            Text(if (auto) "● Auto" else "Auto")
                        }
                        FilledTonalButton(onClick = { auto = false }) {
                            Text(if (auto) "Loop" else "● Loop")
                        }
                    }
                }
            }
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val wheel = minOf(maxWidth, maxHeight)
                val item = wheel * 0.22f
                val ring = scheme.primary.copy(alpha = 0.3f)
                Box(
                    modifier = Modifier.size(wheel).background(glass, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.minDimension / 2f
                        drawCircle(ring, radius, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        repeat(PAGE) { i ->
                            val a = Math.toRadians(i * 45.0 - 67.5)
                            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                            drawLine(ring, center + dir * (radius * 0.36f), center + dir * radius, 1.dp.toPx())
                        }
                    }
                    emotes.drop(page * PAGE).take(PAGE).forEachIndexed { slot, (name, _) ->
                        val i = slot
                        val a = Math.toRadians(i * 45.0 - 90.0)
                        val index = page * PAGE + slot
                        Surface(
                            onClick = {
                                auto = false
                                selected = index
                            },
                            modifier = Modifier
                                .offset {
                                    val r = wheel.toPx() * 0.35f
                                    androidx.compose.ui.unit.IntOffset(
                                        (cos(a) * r).toFloat().roundToInt(),
                                        (sin(a) * r).toFloat().roundToInt()
                                    )
                                }
                                .size(item),
                            shape = CircleShape,
                            color = if (index == selected) scheme.primaryContainer else glass
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Surface(
                        onClick = onClose,
                        modifier = Modifier.size(wheel * 0.3f),
                        shape = CircleShape,
                        color = glass,
                        border = edge
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text("✕ CLOSE") }
                    }
                }
                FilledTonalButton(
                    onClick = { page = 1 - page },
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) { Text(if (page == 0) "Next ›" else "‹ Prev") }
            }
        }
    }
}
