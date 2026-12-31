package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.ui.components.DeadspyGalaxy
import com.movtery.zalithlauncher.ui.components.PetModelView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Lets the home screen ask for the welcome animation again. */
object DeadspyIntroState {
    var replay by mutableIntStateOf(0)
}

private const val TITLE = "DEADSPY"

// Scene timeline, in seconds
private const val FALL = 1.1f
private const val IMPACT = 2.0f
private const val RISE = 2.6f
private const val RUN = 3.5f
private const val RUN_END = 5.3f
private const val LEAP = 5.6f
private const val SEATED = 6.5f
private const val END = 9.0f

private val Emerald = Color(0xFF34D399)

private fun progress(time: Float, start: Float, length: Float): Float =
    ((time - start) / length).coerceIn(0f, 1f)

private fun ease(t: Float): Float = t * t * (3f - 2f * t)

/**
 * Welcome film: warp through space, the player drops in like a meteor, powers up,
 * sprints across the screen leaving the name behind, then leaps onto the first D.
 * Tap to skip.
 */
@Composable
fun DeadspyIntro() {
    var finished by rememberSaveable { mutableStateOf(-1) }
    val run = DeadspyIntroState.replay
    if (finished >= run) return

    key(run) {
        var time by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) {
            var last = withFrameMillis { it }
            while (time < END) {
                withFrameMillis {
                    // Long frames while the app is still starting must not skip the scene
                    time += ((it - last) / 1000f).coerceAtMost(0.05f)
                    last = it
                }
            }
            finished = run
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - progress(time, END - 0.5f, 0.5f) }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { finished = run }
        ) {
            val screenWidth = maxWidth
            val screenHeight = maxHeight
            val cell = screenWidth / 10
            val left = cell * 1.5f
            val letterTop = screenHeight * 0.54f
            val model = minOf(screenHeight * 0.48f, cell * 2.3f)
            val groundY = letterTop - model * 0.93f
            val centerX = screenWidth / 2 - model / 2
            val startX = -model
            val endX = screenWidth - model * 0.9f
            val seatX = left + cell * 0.5f - model / 2
            val seatY = letterTop - model * 0.62f
            val cellPx = with(LocalDensity.current) { cell.toPx() }

            // Everything inside the "camera" zooms and shakes together
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val push = 1f + 0.22f * ease(progress(time, IMPACT, 1.2f)) *
                            (1f - ease(progress(time, RUN - 0.4f, 0.6f))) +
                            0.08f * ease(progress(time, SEATED, END - SEATED))
                        val shake = (1f - progress(time, IMPACT, 0.45f)) * if (time >= IMPACT) 14.dp.toPx() else 0f
                        scaleX = push
                        scaleY = push
                        translationX = sin(time * 90f) * shake
                        translationY = cos(time * 75f) * shake
                    }
            ) {
                DeadspyGalaxy(
                    Modifier.fillMaxSize().graphicsLayer { alpha = progress(time, 0.5f, 1.2f) },
                    accent = Emerald
                )
                Canvas(Modifier.fillMaxSize()) {
                    val now = time
                    // Warp streaks while arriving
                    val warp = 1f - progress(now, 0.9f, 0.9f)
                    if (warp > 0f) {
                        repeat(120) { i ->
                            val seed = (i * 0.618034f) % 1f
                            val angle = i * 2.39996f
                            val p = (seed + now * (0.5f + seed)) % 1f
                            val from = size.maxDimension * 0.65f * p * p
                            val to = from + size.maxDimension * 0.11f * p * (0.3f + now)
                            val dir = Offset(cos(angle), sin(angle))
                            drawLine(
                                (if (i % 3 == 0) Emerald else Color.White).copy(alpha = p * warp),
                                center + dir * from, center + dir * to, (1f + seed * 2f) * density, StrokeCap.Round
                            )
                        }
                    }

                    val floor = Offset(size.width / 2f, letterTop.toPx())
                    // Meteor trail
                    val fall = progress(now, FALL, IMPACT - FALL)
                    if (fall > 0f && now < IMPACT) {
                        val y = floor.y * fall * fall
                        drawLine(
                            Brush.verticalGradient(listOf(Color.Transparent, Emerald), y - size.height * 0.5f, y),
                            Offset(floor.x, y - size.height * 0.5f), Offset(floor.x, y),
                            model.toPx() * 0.22f, StrokeCap.Round
                        )
                    }
                    // Impact: flash, shockwaves and flying blocks
                    val blast = progress(now, IMPACT, 1.1f)
                    if (now >= IMPACT && blast < 1f) {
                        repeat(3) { i ->
                            val p = (blast * 1.4f - i * 0.18f).coerceIn(0f, 1f)
                            if (p > 0f) {
                                val wide = size.width * 1.1f * p
                                drawOval(
                                    Emerald.copy(alpha = 1f - p),
                                    floor - Offset(wide / 2f, wide * 0.09f), Size(wide, wide * 0.18f),
                                    style = Stroke((6f - i * 1.5f) * density)
                                )
                            }
                        }
                        repeat(34) { i ->
                            val angle = PI.toFloat() * (1.05f + 0.9f * ((i * 0.618034f) % 1f))
                            val speed = size.height * (0.4f + (i % 7) * 0.12f)
                            val at = floor + Offset(
                                cos(angle) * speed * blast * 1.8f,
                                sin(angle) * speed * blast + size.height * 0.9f * blast * blast
                            )
                            val side = (4f + i % 4 * 3f) * density
                            drawRect(Emerald.copy(alpha = 1f - blast), at, Size(side, side))
                        }
                        drawRect(Color.White.copy(alpha = (0.85f - blast * 3f).coerceIn(0f, 0.85f)))
                    }
                    // Power-up pillar
                    val power = progress(now, RISE, 0.3f) * (1f - progress(now, RUN - 0.2f, 0.2f))
                    if (power > 0f) {
                        val wide = model.toPx() * (0.75f + 0.08f * sin(now * 40f))
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Emerald.copy(alpha = 0.6f * power), Color.Transparent),
                                floor.x - wide / 2f, floor.x + wide / 2f
                            ),
                            Offset(floor.x - wide / 2f, 0f), Size(wide, floor.y)
                        )
                    }
                    // Speed trail behind the runner
                    val dash = progress(now, RUN, RUN_END - RUN)
                    if (now >= RUN && now < RUN_END) {
                        val head = lerp(startX, endX, dash).toPx() + model.toPx() / 2f
                        repeat(12) { i ->
                            val y = groundY.toPx() + model.toPx() * (0.18f + 0.06f * i)
                            val length = cellPx * (1f + (i * 0.618034f) % 1f * 2.5f)
                            drawLine(
                                Brush.horizontalGradient(listOf(Color.Transparent, Emerald), head - length, head),
                                Offset(head - length, y), Offset(head, y), 2.5f * density, StrokeCap.Round
                            )
                        }
                    }
                }

                // Each letter slams into place as the runner passes it
                val runFrom = startX + model / 2
                val runTo = endX + model / 2
                TITLE.forEachIndexed { i, letter ->
                    val slot = left + cell * i + cell * 0.5f
                    val passed = RUN + (RUN_END - RUN) * ((slot - runFrom) / (runTo - runFrom))
                    if (time >= passed) {
                        val slam = ease(progress(time, passed, 0.3f))
                        Text(
                            text = letter.toString(),
                            modifier = Modifier
                                .offset(x = left + cell * i, y = letterTop)
                                .width(cell)
                                .graphicsLayer {
                                    val size = 1f + 2.2f * (1f - slam)
                                    scaleX = size
                                    scaleY = size
                                    alpha = slam
                                    // Light sweeping over the finished name
                                    val sweep = progress(time, SEATED + 0.5f, 1.2f) * 9f - 1f
                                    val lit = (1f - kotlin.math.abs(sweep - i)).coerceAtLeast(0f)
                                    translationY = -lit * 8.dp.toPx()
                                },
                            textAlign = TextAlign.Center,
                            color = if (time - passed < 0.18f) Color.White else Color(0xFFA7F3D0),
                            fontSize = (cell.value * 0.95f).sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                if (time >= FALL) {
                    val fall = progress(time, FALL, IMPACT - FALL)
                    val dash = progress(time, RUN, RUN_END - RUN)
                    val leap = progress(time, LEAP, SEATED - LEAP)
                    val arc = screenHeight * 0.3f * sin(PI.toFloat() * leap)
                    val x = when {
                        time < RUN - 0.4f -> centerX
                        time < RUN -> lerp(centerX, startX, ease(progress(time, RUN - 0.4f, 0.4f)))
                        time < LEAP -> lerp(startX, endX, dash)
                        else -> lerp(endX, seatX, ease(leap))
                    }
                    val y = when {
                        time < IMPACT -> lerp(-model, groundY, fall * fall)
                        time < LEAP -> groundY
                        else -> lerp(groundY, seatY, ease(leap)) - arc
                    }
                    PetModelView(
                        modifier = Modifier.offset(x = x, y = y).size(model),
                        yaw = when {
                            time < IMPACT -> time * 9f
                            time < RUN - 0.4f -> 0.35f
                            time < RUN -> -1.5f
                            time < LEAP -> 1.5f
                            leap < 1f -> -leap * 2f * PI.toFloat()
                            else -> 0.35f
                        },
                        animation = when {
                            time < IMPACT -> PetAnimation.Fall
                            time < RISE -> PetAnimation.Land
                            time < RUN - 0.4f -> PetAnimation.PowerUp
                            time < LEAP -> PetAnimation.Run
                            leap < 1f -> PetAnimation.Fall
                            else -> PetAnimation.Throne
                        },
                        tapReaction = PetTapReaction.None,
                        dragYaw = false,
                        gazeEnabled = false,
                        safeArea = 0.dp
                    )
                }

                val welcome = ease(progress(time, SEATED, 0.9f))
                Text(
                    text = "WELCOME",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = screenHeight * 0.09f)
                        .graphicsLayer {
                            alpha = welcome
                            scaleX = 1.5f - welcome * 0.5f
                            scaleY = 1.5f - welcome * 0.5f
                        },
                    color = Color.White,
                    fontSize = (cell.value * 0.55f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (4f + welcome * 14f).sp,
                    maxLines = 1
                )
            }

            // Cinema bars
            Canvas(Modifier.fillMaxSize()) {
                val bar = size.height * 0.09f * ease(progress(time, 0.2f, 0.8f))
                drawRect(Color.Black, Offset.Zero, Size(size.width, bar))
                drawRect(Color.Black, Offset(0f, size.height - bar), Size(size.width, bar))
            }
            Text(
                text = "UNOFFICIAL MODIFIED VERSION",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-8).dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
