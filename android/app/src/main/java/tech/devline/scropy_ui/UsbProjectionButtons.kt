package tech.devline.scropy_ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import tech.devline.scropy_ui.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun UsbProjectionButtons(
    enabled: Boolean,
    onUsb: (StreamQuality, StreamFrameRate) -> Unit,
    onWifi: () -> Unit,
) {
    var quality by rememberSaveable { mutableStateOf(StreamQuality.LOW) }
    var frameRate by rememberSaveable { mutableStateOf(StreamFrameRate.FPS_60) }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onUsb(quality, frameRate) }, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("USBで投影")
            }
            Button(onClick = onWifi, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Wi-Fiで投影")
            }
        }
        Text("USB 投影設定", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        Text("解像度", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in listOf(StreamQuality.LOW, StreamQuality.MEDIUM, StreamQuality.HIGH)) {
                FilterChip(
                    selected = quality == option,
                    enabled = enabled,
                    onClick = { quality = option },
                    label = { Text("${option.label} · ${option.resolutionLabel}") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Text("フレームレート", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in StreamFrameRate.entries) {
                FilterChip(
                    selected = frameRate == option,
                    enabled = enabled,
                    onClick = { frameRate = option },
                    label = { Text(option.label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Text(
            "発熱を抑えるには、800p・30fpsを選んでください。",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
