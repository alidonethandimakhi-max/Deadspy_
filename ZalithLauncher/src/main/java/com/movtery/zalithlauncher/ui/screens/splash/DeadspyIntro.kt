package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R

/** Lets the home screen ask for the welcome animation again. */
object DeadspyIntroState {
    var replay by mutableIntStateOf(0)
}

// Scene timeline, in seconds
private const val BREAK = 1.5f
private const val FLY_END = 4.0f
private const val LETTER_STEP = 0.46f
private const val BUILD_END = FLY_END + LETTER_STEP * 7
private const val WAVE = BUILD_END + 0.6f
private const val END = WAVE + 2.6f

private fun progress(time: Float, start: Float, length: Float): Float =
    ((time - start) / length).coerceIn(0f, 1f)

private fun ease(t: Float): Float = t * t * (3f - 2f * t)

/**
 * Welcome film: the studio card breaks into blocks, the camera flies through a lava cave,
 * and a blocky hero runs in and punches the name together. Tap to skip.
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { finished = run }
        ) {
            val screenHeight = maxHeight

            Canvas(Modifier.fillMaxSize()) {
                val t = time.floatValue
                if (t >= BREAK - 0.1f) scene.draw(this, t)
                studioCard(t)
            }

            // Studio card contents, gone as the card shatters
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val t = time.floatValue
                        val appear = ease(progress(t, 0.1f, 0.6f))
                        val leave = progress(t, BREAK, 0.25f)
                        alpha = appear * (1f - leave)
                        val grow = 0.85f + 0.15f * appear + 0.5f * leave
                        scaleX = grow
                        scaleY = grow
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(painterResource(R.drawable.img_launcher), null, Modifier.size(110.dp))
                Text("DEADSPY", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = 10.sp)
                Text("S T U D I O S", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                text = "WELCOME",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = screenHeight * 0.07f)
                    .graphicsLayer {
                        val v = ease(progress(time.floatValue, WAVE, 0.7f))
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

/** The emerald studio card that shatters into tiles and falls away. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.studioCard(t: Float) {
    if (t > BREAK + 1.0f) return
    val columns = 16
    val rows = 8
    val tile = Size(size.width / columns, size.height / rows)
    val brush = Brush.radialGradient(
        listOf(Color(0xFF0F9D6E), Color(0xFF064E3B), Color(0xFF022C22)),
        center, size.width * 0.6f
    )
    repeat(columns * rows) { i ->
        val x = i % columns
        val y = i / columns
        val delay = ((i * 0.618034f) % 1f) * 0.35f
        val p = progress(t, BREAK + delay, 0.5f)
        if (p < 1f) {
            val shrink = 1f - p
            drawRect(
                brush,
                Offset(
                    x * tile.width + tile.width * p / 2f,
                    y * tile.height + tile.height * p / 2f + p * p * size.height * 0.4f
                ),
                Size(tile.width * shrink + 1f, tile.height * shrink + 1f),
                alpha = shrink
            )
        }
    }
}
