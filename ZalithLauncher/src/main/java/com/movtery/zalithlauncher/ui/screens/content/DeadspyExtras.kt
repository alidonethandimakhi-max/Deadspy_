package com.movtery.zalithlauncher.ui.screens.content

import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.setting.LauncherSettings
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.movtery.petlib.PetAnimation
import kotlin.math.cos
import kotlin.math.sin

/** The emote chosen in the wheel, performed by the player model on the home screen. */
object DeadspyEmote {
    var current by mutableStateOf(PetAnimation.Idle)
}

private val themes = listOf(
    "Emerald" to 0xFF10B981,
    "Flame" to 0xFFF59E0B,
    "Void" to 0xFF8B5CF6,
    "Galaxy" to 0xFF3B82F6,
)

/** Switches to the next accent colour and returns its name. */
fun nextDeadspyTheme(): String {
    val current = themes.indexOfFirst {
        Color(it.second).toArgb() == LauncherSettings.launcherCustomColor.getValue()
    }
    val next = themes[(current + 1) % themes.size]
    LauncherSettings.launcherColorTheme.save(ColorThemeType.CUSTOM)
    LauncherSettings.launcherCustomColor.save(Color(next.second).toArgb())
    return next.first
}

/** Particles drawn behind the model for the aura emotes. */
@Composable
fun DeadspyAura(emote: PetAnimation, time: Float, modifier: Modifier) {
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
