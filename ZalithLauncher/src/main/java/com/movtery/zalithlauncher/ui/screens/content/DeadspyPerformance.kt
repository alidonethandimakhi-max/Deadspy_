package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.ui.components.DeadspyFx
import kotlin.math.roundToInt

/** One tap presets and the switches that matter most for frame rate (Java edition). */
@Composable
fun DeadspyPerformanceDialog(onClose: () -> Unit) {
    fun preset(resolution: Int, sustained: Boolean, animated: Boolean) {
        RendererSettings.resolutionRule.save(ResolutionRule.PERCENTAGE)
        RendererSettings.resolutionRatio.save(resolution)
        RendererSettings.sustainedPerformance.save(sustained)
        DeadspyFx.update(animated)
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⚡ Performance") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { preset(65, true, false) }) { Text("FPS Boost") }
                    FilledTonalButton(onClick = { preset(85, false, true) }) { Text("Balanced") }
                    FilledTonalButton(onClick = { preset(100, false, true) }) { Text("Quality") }
                }
                val ratio = RendererSettings.resolutionRatio.state
                Text("Game resolution: $ratio%")
                Slider(
                    value = ratio.toFloat().coerceIn(25f, 100f),
                    onValueChange = {
                        RendererSettings.resolutionRule.save(ResolutionRule.PERCENTAGE)
                        RendererSettings.resolutionRatio.save(it.roundToInt())
                    },
                    valueRange = 25f..100f
                )
                PerformanceSwitch("Sustained performance (less heat throttling)", RendererSettings.sustainedPerformance.state) {
                    RendererSettings.sustainedPerformance.save(it)
                }
                PerformanceSwitch("Animated launcher background", DeadspyFx.animated) { DeadspyFx.update(it) }
                Text(
                    "Lower resolution gives the biggest FPS gain.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
}

@Composable
private fun PerformanceSwitch(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
