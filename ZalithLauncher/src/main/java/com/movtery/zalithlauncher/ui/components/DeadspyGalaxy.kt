package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import com.movtery.zalithlauncher.setting.launcherMMKV
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Lets the performance panel freeze the background to save GPU and battery. */
object DeadspyFx {
    private const val KEY = "deadspyAnimatedBackground"

    var animated by mutableStateOf(launcherMMKV().getBoolean(KEY, true))
        private set

    fun update(value: Boolean) {
        animated = value
        launcherMMKV().putBoolean(KEY, value)
    }
}

/** Looping galaxy: drifting nebulae, a slowly turning spiral, twinkling stars and shooting stars. */
@Composable
fun DeadspyGalaxy(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val time = remember { mutableFloatStateOf(0f) }
    val animated = DeadspyFx.animated
    LaunchedEffect(animated) {
        val start = withFrameMillis { it }
        while (animated) {
            // Only the draw phase reads the value, so nothing recomposes per frame
            withFrameMillis { time.floatValue = ((it - start) % 3_600_000L) / 1000f }
        }
    }
    Canvas(modifier) {
        val t = time.floatValue
        val w = size.width
        val h = size.height
        drawRect(lerp(Color.Black, accent, 0.05f))

        repeat(3) { i ->
            val phase = t * (0.05f + i * 0.02f) + i * 2.1f
            val at = Offset(w * (0.5f + 0.38f * cos(phase)), h * (0.5f + 0.34f * sin(phase * 1.3f)))
            val color = if (i == 1) lerp(accent, Color(0xFF38BDF8), 0.5f) else accent
            val radius = w * 0.34f
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent), at, radius),
                radius, at
            )
        }

        val core = Offset(w * 0.42f, h * 0.5f)
        repeat(170) { i ->
            val seed = (i * 0.618034f) % 1f
            val distance = 0.06f + seed * 0.62f
            val angle = (i % 3) * (2f * PI.toFloat() / 3f) + distance * 7f + t * (0.11f - distance * 0.1f)
            val spread = ((i * 0.381966f) % 1f - 0.5f) * 0.09f
            val at = core + Offset(
                cos(angle) * (distance + spread) * w * 0.8f,
                sin(angle) * (distance + spread) * h * 0.75f
            )
            drawCircle(
                lerp(Color.White, accent, seed).copy(alpha = 0.75f - seed * 0.4f),
                (0.6f + (i % 4) * 0.35f) * density, at
            )
        }

        repeat(90) { i ->
            val x = ((i * 0.754877f) + t * (0.004f + (i % 5) * 0.002f)) % 1f
            val y = (i * 0.569840f) % 1f
            val glow = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (1.2f + i % 4) + i))
            drawCircle(Color.White.copy(alpha = glow * 0.8f), (0.5f + (i % 3) * 0.4f) * density, Offset(x * w, y * h))
        }

        repeat(2) { i ->
            val period = 5.5f + i * 3.5f
            val p = ((t + i * 2.3f) % period) / 1.1f
            if (p < 1f) {
                val seed = ((((t + i * 2.3f) / period).toInt() * 0.618034f) + i * 0.3f) % 1f
                val head = Offset(w * (0.2f + seed * 0.8f) - p * w * 0.35f, h * (0.05f + seed * 0.35f) + p * h * 0.3f)
                drawLine(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 1f - p), Color.Transparent),
                        head, head + Offset(w * 0.09f, -h * 0.075f)
                    ),
                    head, head + Offset(w * 0.09f, -h * 0.075f), 2f * density, StrokeCap.Round
                )
            }
        }
    }
}
