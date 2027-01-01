package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.petlib.ArmModel
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.ui.components.PetModelView
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private class Emote(val name: String, val icon: String, val animation: PetAnimation, val color: Long)

private val wheelEmotes = listOf(
    Emote("6-7", "🤲", PetAnimation.SixSeven, 0xFF22D3EE),
    Emote("Wave", "👋", PetAnimation.Wave, 0xFFFBBF24),
    Emote("Dance", "🕺", PetAnimation.Dance, 0xFFF472B6),
    Emote("Walk", "🚶", PetAnimation.Walking, 0xFF34D399),
    Emote("Jump", "🦘", PetAnimation.Jump, 0xFFA3E635),
    Emote("Cheer", "🎉", PetAnimation.Cheer, 0xFFFB923C),
    Emote("Bow", "🙇", PetAnimation.Bow, 0xFF93C5FD),
    Emote("Nod", "👍", PetAnimation.Nod, 0xFF4ADE80),
    Emote("Power Up", "⚡", PetAnimation.PowerUp, 0xFFFDE047),
    Emote("Void", "🌀", PetAnimation.Void, 0xFFA855F7),
    Emote("UI Galaxy", "🌌", PetAnimation.Galaxy, 0xFF60A5FA),
    Emote("Spin", "🌪", PetAnimation.Spin, 0xFF2DD4BF),
    Emote("Dab", "😎", PetAnimation.Dab, 0xFFE879F9),
    Emote("Floss", "🔥", PetAnimation.Floss, 0xFFF87171),
    Emote("Clap", "👏", PetAnimation.Clap, 0xFFFCD34D),
    Emote("Sit", "🪑", PetAnimation.Sit, 0xFFC4B5FD),
)

private const val PAGE = 8

/**
 * Full screen emote wheel: slide a finger round the ring and let go, or tap a slice.
 */
@Composable
fun DeadspyEmoteWheel(
    skin: ByteArray?,
    cape: ByteArray?,
    arm: ArmModel?,
    onClose: () -> Unit,
) {
    var selected by remember {
        mutableIntStateOf(wheelEmotes.indexOfFirst { it.animation == DeadspyEmote.current }.coerceAtLeast(0))
    }
    var page by remember { mutableIntStateOf(selected / PAGE) }
    var hover by remember { mutableIntStateOf(-1) }
    var auto by remember { mutableStateOf(false) }
    var time by remember { mutableFloatStateOf(0f) }
    var pickedAt by remember { mutableFloatStateOf(-10f) }
    val open = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current

    fun pick(index: Int) {
        selected = index
        page = index / PAGE
        pickedAt = time
        DeadspyEmote.current = wheelEmotes[index].animation
    }

    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { time = (it - start) / 1000f }
        }
    }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(250)) }
    LaunchedEffect(page) {
        open.snapTo(0f)
        open.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(auto) {
        while (auto) {
            delay(3000)
            pick((selected + 1) % wheelEmotes.size)
        }
    }

    val emote = wheelEmotes[selected]
    val shown = if (hover >= 0) wheelEmotes[hover] else emote
    val accent = Color(shown.color)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fade.value }
                .background(Brush.radialGradient(listOf(Color(0xF2102A2A), Color(0xF5030712))))
        ) {
            // Slow star field behind everything
            Canvas(Modifier.fillMaxSize()) {
                repeat(110) { i ->
                    val x = ((i * 0.618034f + time * 0.006f * (1 + i % 3)) % 1f) * size.width
                    val y = ((i * 0.381966f) % 1f) * size.height
                    val twinkle = 0.35f + 0.35f * sin(time * 2f + i)
                    drawCircle(Color.White.copy(alpha = twinkle), (0.6f + i % 3 * 0.5f) * density, Offset(x, y))
                }
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("EMOTES", color = accent, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        // Glowing pad, with a ring that bursts out on every pick
                        Canvas(Modifier.fillMaxSize()) {
                            val pad = Offset(center.x, size.height * 0.9f)
                            val width = size.width * 0.6f
                            fun oval(scale: Float, color: Color, stroke: Stroke? = null) {
                                val w = width * scale
                                val area = Size(w, w * 0.22f)
                                val corner = pad - Offset(w / 2f, w * 0.11f)
                                if (stroke == null) drawOval(color, corner, area)
                                else drawOval(color, corner, area, style = stroke)
                            }
                            oval(1f, accent.copy(alpha = 0.22f))
                            oval(0.8f + 0.04f * sin(time * 3f), accent, Stroke(2.dp.toPx()))
                            val burst = (time - pickedAt) / 0.7f
                            if (burst in 0f..1f) {
                                oval(0.8f + burst, accent.copy(alpha = 1f - burst), Stroke(5.dp.toPx() * (1f - burst)))
                            }
                        }
                        DeadspyAura(emote.animation, time, Modifier.fillMaxSize())
                        PetModelView(
                            modifier = Modifier.fillMaxSize(),
                            skin = skin,
                            cape = cape,
                            arm = arm,
                            yaw = if (emote.animation == PetAnimation.Spin) time * 7f else 0.4f,
                            animation = emote.animation,
                            tapReaction = PetTapReaction.None,
                            gazeEnabled = false,
                            safeArea = 0.dp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { auto = !auto }) { Text(if (auto) "● Auto" else "Auto") }
                        FilledTonalButton(onClick = {
                            auto = false
                            DeadspyEmote.current = PetAnimation.Idle
                            onClose()
                        }) { Text("Stop") }
                        FilledTonalButton(onClick = onClose) { Text("Close") }
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val wheel = minOf(maxWidth, maxHeight - 48.dp)
                    Box(
                        modifier = Modifier
                            .size(wheel)
                            .graphicsLayer {
                                scaleX = 0.7f + 0.3f * open.value
                                scaleY = 0.7f + 0.3f * open.value
                                rotationZ = (1f - open.value) * -40f
                            }
                            .pointerInput(page) {
                                // The slice under the finger, or -1 in the middle and outside the ring
                                fun slice(at: Offset): Int {
                                    val dx = at.x - size.width / 2f
                                    val dy = at.y - size.height / 2f
                                    val radius = size.width / 2f
                                    val distance = hypot(dx, dy)
                                    if (distance < radius * 0.38f || distance > radius * 1.1f) return -1
                                    val degrees = Math.toDegrees(atan2(dy, dx).toDouble()) + 90.0 + 22.5
                                    val index = page * PAGE + (((degrees + 360.0) % 360.0) / 45.0).toInt()
                                    return if (index < wheelEmotes.size) index else -1
                                }
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    var current = slice(down.position)
                                    hover = current
                                    while (true) {
                                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val next = slice(change.position)
                                        if (next != current) {
                                            current = next
                                            hover = next
                                            if (next >= 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        change.consume()
                                    }
                                    hover = -1
                                    if (current >= 0) {
                                        auto = false
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        pick(current)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val radius = size.minDimension / 2f
                            val band = radius * 0.56f
                            val middle = radius - band / 2f
                            val corner = center - Offset(middle, middle)
                            val area = Size(middle * 2f, middle * 2f)
                            repeat(PAGE) { slot ->
                                val index = page * PAGE + slot
                                val item = wheelEmotes.getOrNull(index) ?: return@repeat
                                val lit = index == hover || (hover < 0 && index == selected)
                                val color = Color(item.color)
                                val start = slot * 45f - 112.5f + 1.5f
                                drawArc(
                                    if (lit) color.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.07f),
                                    start, 42f, false, corner, area, style = Stroke(band)
                                )
                                drawArc(
                                    color.copy(alpha = if (lit) 1f else 0.45f),
                                    start, 42f, false,
                                    center - Offset(radius, radius), Size(radius * 2f, radius * 2f),
                                    style = Stroke(if (lit) 5.dp.toPx() else 2.dp.toPx())
                                )
                            }
                            drawCircle(
                                Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent), center, radius * 0.44f),
                                radius * 0.44f
                            )
                            drawArc(
                                accent, time * 90f, 110f, false,
                                center - Offset(radius * 0.4f, radius * 0.4f), Size(radius * 0.8f, radius * 0.8f),
                                style = Stroke(3.dp.toPx())
                            )
                        }
                        val label = wheel * 0.2f
                        wheelEmotes.drop(page * PAGE).take(PAGE).forEachIndexed { slot, item ->
                            val angle = Math.toRadians(slot * 45.0 - 90.0)
                            Column(
                                modifier = Modifier
                                    .offset {
                                        val r = wheel.toPx() * 0.36f
                                        IntOffset((cos(angle) * r).roundToInt(), (sin(angle) * r).roundToInt())
                                    }
                                    .size(label),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(item.icon, fontSize = if (page * PAGE + slot == hover) 30.sp else 22.sp)
                                Text(item.name, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(shown.icon, fontSize = 34.sp)
                            Text(shown.name, color = accent, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                    }
                    FilledTonalButton(
                        onClick = { page = 1 - page },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) { Text(if (page == 0) "Page 1/2 ›" else "‹ Page 2/2") }
                }
            }
        }
    }
}
