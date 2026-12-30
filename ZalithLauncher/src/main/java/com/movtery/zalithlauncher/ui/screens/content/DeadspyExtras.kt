package com.movtery.zalithlauncher.ui.screens.content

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
)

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

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(onClick = { showEmotes = true }) { Text("★ Emotes") }
        FilledTonalButton(
            onClick = {
                val launch = context.packageManager.getLaunchIntentForPackage(RUST_PACKAGE)
                if (launch != null) context.tryOpen(launch) else showRust = true
            }
        ) { Text("⚙ Rust") }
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
    LaunchedEffect(auto) {
        while (auto) {
            delay(3000)
            selected = (selected + 1) % emotes.size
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
                    PetModelView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        skin = skin,
                        cape = cape,
                        arm = arm,
                        animation = emotes[selected].second,
                        tapReaction = PetTapReaction.None,
                        gazeEnabled = false
                    )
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
                        repeat(emotes.size) { i ->
                            val a = Math.toRadians(i * 45.0 - 67.5)
                            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                            drawLine(ring, center + dir * (radius * 0.36f), center + dir * radius, 1.dp.toPx())
                        }
                    }
                    emotes.forEachIndexed { i, (name, _) ->
                        val a = Math.toRadians(i * 45.0 - 90.0)
                        Surface(
                            onClick = {
                                auto = false
                                selected = i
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
                            color = if (i == selected) scheme.primaryContainer else glass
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
            }
        }
    }
}
