package com.movtery.zalithlauncher.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Deadspy's chamfered "hud" corners, used by every Material component. */
val DeadspyShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp),
    large = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp),
    extraLarge = CutCornerShape(topStart = 22.dp, bottomEnd = 22.dp, topEnd = 6.dp, bottomStart = 6.dp),
)

/** Neon edge: bright on the cut corners, faint along the middle. */
@Composable
fun deadspyBorder(accent: Color = MaterialTheme.colorScheme.primary): BorderStroke = BorderStroke(
    1.dp,
    Brush.linearGradient(
        listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.16f), accent.copy(alpha = 0.16f), accent.copy(alpha = 0.7f))
    )
)
