package com.movtery.zalithlauncher.ui.screens.content.download.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.game.download.game.DeadspyClient

/** Which mods Specter Client installs. */
@Composable
fun SpecterFeaturesDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val on = remember {
        mutableStateMapOf<String, Boolean>().apply {
            DeadspyClient.features.forEach { put(it.id, DeadspyClient.isOn(context, it)) }
        }
    }
    val scheme = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainer,
            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPECTER CLIENT", fontWeight = FontWeight.Black, color = scheme.primary)
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeadspyClient.features.groupBy { it.group }.forEach { (group, features) ->
                        Text(group, style = MaterialTheme.typography.titleMedium, color = scheme.primary)
                        features.forEach { feature ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(feature.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(feature.about, style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(
                                    checked = on[feature.id] == true,
                                    onCheckedChange = {
                                        on[feature.id] = it
                                        DeadspyClient.setOn(context, feature, it)
                                    }
                                )
                            }
                        }
                    }
                }
                Button(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Done") }
            }
        }
    }
}
