package tech.devline.scropy_ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import tech.devline.scropy_ui.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.devline.scropy_ui.ui.components.AuraIcons
import tech.devline.scropy_ui.ui.motion.auraPressScale

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun UsbProjectionButtons(
    enabled: Boolean,
    onUsb: (StreamQuality, StreamFrameRate) -> Unit,
    onWifi: () -> Unit,
) {
    var quality by rememberSaveable { mutableStateOf(StreamQuality.LOW) }
    var frameRate by rememberSaveable { mutableStateOf(StreamFrameRate.FPS_60) }
    val usbInteraction = remember { MutableInteractionSource() }
    val wifiInteraction = remember { MutableInteractionSource() }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onUsb(quality, frameRate) },
                enabled = enabled,
                interactionSource = usbInteraction,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .auraPressScale(usbInteraction),
            ) {
                Icon(AuraIcons.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("USBで投影")
            }
            Button(
                onClick = onWifi,
                enabled = enabled,
                interactionSource = wifiInteraction,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .auraPressScale(wifiInteraction),
            ) {
                Icon(AuraIcons.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Wi-Fiで投影")
            }
        }
        Text("USB 投影設定", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(AuraIcons.Display, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
            Text(
                "解像度",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in listOf(StreamQuality.LOW, StreamQuality.MEDIUM, StreamQuality.HIGH)) {
                val chipInteraction = remember { MutableInteractionSource() }
                val tierIcon = when (option) {
                    StreamQuality.LOW -> AuraIcons.TierLow
                    StreamQuality.MEDIUM -> AuraIcons.TierMid
                    StreamQuality.HIGH -> AuraIcons.TierHigh
                    StreamQuality.SMOOTH -> AuraIcons.Bolt
                }
                FilterChip(
                    selected = quality == option,
                    enabled = enabled,
                    onClick = { quality = option },
                    interactionSource = chipInteraction,
                    leadingIcon = { Icon(tierIcon, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = { Text("${option.label} · ${option.resolutionLabel}") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .auraPressScale(chipInteraction),
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(AuraIcons.Gauge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
            Text(
                "フレームレート",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in StreamFrameRate.entries) {
                val chipInteraction = remember { MutableInteractionSource() }
                val fpsIcon = if (option == StreamFrameRate.FPS_60) AuraIcons.Bolt else AuraIcons.Eco
                FilterChip(
                    selected = frameRate == option,
                    enabled = enabled,
                    onClick = { frameRate = option },
                    interactionSource = chipInteraction,
                    leadingIcon = { Icon(fpsIcon, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = { Text(option.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .auraPressScale(chipInteraction),
                )
            }
        }
        Text(
            "発熱を抑えるには、800p・30fpsを選んでください。",
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
