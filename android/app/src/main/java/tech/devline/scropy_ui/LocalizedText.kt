package tech.devline.scropy_ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import tech.devline.scropy_ui.ui.components.AuraIcons
import tech.devline.scropy_ui.ui.motion.auraPressScale

@Composable
internal fun LocalizedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(uiText(text), modifier, color = color, fontSize = fontSize, fontWeight = fontWeight,
        fontFamily = fontFamily, textAlign = textAlign, overflow = overflow, softWrap = softWrap,
        maxLines = maxLines, onTextLayout = onTextLayout, style = style)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun LanguageSelector(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = AuraIcons.Globe,
            contentDescription = uiText("言語"),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            UiLanguage.entries.forEach { language ->
                val interactionSource = remember { MutableInteractionSource() }
                val selected = UiLanguageState.current == language
                FilterChip(
                    selected = selected,
                    onClick = { UiLanguageState.select(context, language) },
                    label = { Text(language.label, style = MaterialTheme.typography.labelLarge) },
                    interactionSource = interactionSource,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .auraPressScale(interactionSource),
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun PuckEditionSelector(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = AuraIcons.Glasses,
            contentDescription = uiText("端末モード"),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PuckEditionMode.entries.forEach { mode ->
                val interactionSource = remember { MutableInteractionSource() }
                val selected = PuckEditionState.current.value == mode
                val selectedBg = if (mode == PuckEditionMode.USER) Color(0x2816C98D) else MaterialTheme.colorScheme.primaryContainer
                val selectedFg = if (mode == PuckEditionMode.USER) Color(0xFF16C98D) else MaterialTheme.colorScheme.onPrimaryContainer
                FilterChip(
                    selected = selected,
                    onClick = { PuckEditionState.select(context, mode) },
                    label = { Text(uiText(mode.label), style = MaterialTheme.typography.labelLarge) },
                    interactionSource = interactionSource,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = selectedBg,
                        selectedLabelColor = selectedFg,
                    ),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .auraPressScale(interactionSource),
                )
            }
        }
    }
}
