package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lets the home screen ask for the welcome animation again. */
object DeadspyIntroState {
    var replay by mutableIntStateOf(0)
}

// Scene timeline, in seconds
private const val BURST = IntroScene.BURST_AT
private const val CAVE = IntroScene.CAVE_AT
private const val LANDED = CAVE + IntroScene.FLY_TIME + 1.2f
private const val END = LANDED + 2.6f

private fun progress(time: Float, start: Float, length: Float): Float =
    ((time - start) / length).coerceIn(0f, 1f)

private fun ease(t: Float): Float = t * t * (3f - 2f * t)

/**
 * Welcome film: the emblem glows in the dark and bursts, the studio name builds out of blocks,
 * the camera flies through a lava cave and the title lands there. The side button skips it.
 */
@Composable
fun DeadspyIntro() {
    var finished by rememberSaveable { mutableIntStateOf(-1) }
    val run = DeadspyIntroState.replay
    if (finished >= run) return

    key(run) {
        val time = remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) {
            var last = withFrameMillis { it }
            while (time.floatValue < END) {
                withFrameMillis {
                    // Long frames while the app is still starting must not skip the scene
                    time.floatValue += ((it - last) / 1000f).coerceAtMost(0.05f)
                    last = it
                }
            }
            finished = run
        }

        val scene = remember { IntroScene() }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - progress(time.floatValue, END - 0.5f, 0.5f) }
                .background(Color.Black)
                // Swallows touches so the screen underneath is not pressed through the film
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            val screenHeight = maxHeight

            Canvas(Modifier.fillMaxSize()) { scene.draw(this, time.floatValue) }

            Text(
                text = "S T U D I O S",
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = screenHeight * 0.13f)
                    .graphicsLayer {
                        val t = time.floatValue
                        alpha = ease(progress(t, BURST + 1.7f, 0.5f)) * (1f - progress(t, CAVE - 0.2f, 0.2f))
                    },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text(
                text = "DEADSPY LAUNCHER",
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = screenHeight * 0.07f)
                    .graphicsLayer { alpha = ease(progress(time.floatValue, LANDED, 0.5f)) },
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
                maxLines = 1
            )
            Text(
                text = "Now with more blocks!",
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = maxWidth * 0.28f, y = screenHeight * -0.01f)
                    .graphicsLayer {
                        val t = time.floatValue
                        alpha = progress(t, LANDED + 0.2f, 0.3f)
                        rotationZ = -18f
                        val beat = 1f + 0.08f * kotlin.math.sin(t * 9f)
                        scaleX = beat
                        scaleY = beat
                    },
                color = Color(0xFFFDE047),
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text(
                text = "WELCOME",
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = screenHeight * 0.22f)
                    .graphicsLayer {
                        val v = ease(progress(time.floatValue, LANDED + 0.5f, 0.7f))
                        alpha = v
                        scaleX = 1.6f - v * 0.6f
                        scaleY = 1.6f - v * 0.6f
                    },
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 16.sp,
                maxLines = 1
            )
            Text(
                text = "SKIP ›",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 20.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable { finished = run }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
