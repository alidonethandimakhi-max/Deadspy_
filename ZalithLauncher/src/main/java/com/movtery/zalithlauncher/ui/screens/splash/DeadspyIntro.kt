package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.ui.components.PetModelView
import kotlin.math.PI
import kotlin.math.sin

/** Lets the home screen ask for the welcome animation again. */
object DeadspyIntroState {
    var replay by mutableIntStateOf(0)
}

private const val TITLE = "DEADSPY"
private const val FIRST_LETTER = 0.3f
private const val LETTER_GAP = 0.5f
private const val PLACED = FIRST_LETTER + LETTER_GAP * 7
private const val SEATED = PLACED + 1.2f
private const val END = SEATED + 2.0f

private fun progress(time: Float, start: Float, length: Float): Float =
    ((time - start) / length).coerceIn(0f, 1f)

/**
 * Welcome animation: the player carries in each letter, then sits on the first D.
 * Tap to skip.
 */
@Composable
fun DeadspyIntro() {
    var finished by rememberSaveable { mutableStateOf(-1) }
    val run = DeadspyIntroState.replay
    if (finished >= run) return

    key(run) {
        var time by remember { mutableStateOf(0f) }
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
                .graphicsLayer { alpha = 1f - progress(time, END - 0.4f, 0.4f) }
                .background(Brush.radialGradient(listOf(Color(0xFF064E3B), Color(0xFF010604))))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { finished = run }
        ) {
            val cell = maxWidth / 10
            val left = cell * 1.5f
            val letterTop = maxHeight * 0.56f
            val model = minOf(maxHeight * 0.42f, cell * 2f)

            // The player runs from left to right, dropping one letter into each slot
            val running = progress(time, FIRST_LETTER, LETTER_GAP * 7)
            val returning = progress(time, PLACED, 0.8f)
            val hop = progress(time, PLACED + 0.8f, 0.4f)
            val startX = left - model / 2 + cell * 0.5f
            val endX = startX + cell * 6f
            val groundY = letterTop - model * 0.92f
            val seatY = letterTop - model * 0.6f
            val playerX = when {
                time < FIRST_LETTER -> lerp(-model, startX, progress(time, 0f, FIRST_LETTER))
                time < PLACED -> lerp(startX, endX, running)
                else -> lerp(endX, startX, returning)
            }
            val jump = maxHeight * 0.12f * sin(PI.toFloat() * hop)
            val playerY = lerp(groundY, seatY, hop) - jump

            TITLE.forEachIndexed { i, letter ->
                val drop = progress(time, FIRST_LETTER + LETTER_GAP * i, 0.35f)
                if (time >= FIRST_LETTER + LETTER_GAP * i) {
                    val fall = 1f - drop * drop
                    val bounce = maxHeight * 0.03f * sin(PI.toFloat() * progress(time, FIRST_LETTER + LETTER_GAP * i + 0.35f, 0.2f))
                    Text(
                        text = letter.toString(),
                        modifier = Modifier
                            .offset(x = left + cell * i, y = letterTop - maxHeight * 0.22f * fall - bounce)
                            .width(cell),
                        textAlign = TextAlign.Center,
                        color = Color(0xFFA7F3D0),
                        fontSize = (cell.value * 0.95f).sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            PetModelView(
                modifier = Modifier
                    .offset(x = playerX, y = playerY)
                    .size(model),
                yaw = when {
                    time < PLACED -> 1.2f
                    returning < 1f -> -1.2f
                    else -> 0.5f
                },
                animation = when {
                    time < PLACED -> PetAnimation.Carry
                    hop < 0.5f -> PetAnimation.Walking
                    else -> PetAnimation.Sit
                },
                tapReaction = PetTapReaction.None,
                dragYaw = false,
                gazeEnabled = false,
                safeArea = 0.dp
            )

            val welcome = progress(time, SEATED, 0.6f)
            Text(
                text = "WELCOME",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = maxHeight * 0.1f)
                    .graphicsLayer {
                        alpha = welcome
                        scaleX = 0.6f + welcome * 0.4f
                        scaleY = 0.6f + welcome * 0.4f
                    },
                color = Color(0xFF34D399),
                fontSize = (cell.value * 0.6f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 10.sp
            )
            Text(
                text = "UNOFFICIAL MODIFIED VERSION",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-24).dp),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
