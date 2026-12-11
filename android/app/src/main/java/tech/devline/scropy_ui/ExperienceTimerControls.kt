package tech.devline.scropy_ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import tech.devline.scropy_ui.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.devline.scropy_ui.ui.motion.AuraMotion
import tech.devline.scropy_ui.ui.motion.auraPressScale
import tech.devline.scropy_ui.ui.motion.rememberReducedMotion
import tech.devline.scropy_ui.ui.theme.TabularMonoStyle

internal val AppTimerBackground = Color(0xFFBBDFFF)
internal val AppTimerInk = Color(0xFF0B2A40)

internal val ExperiencePhase.background: Color get() = when (this) {
    ExperiencePhase.READY, ExperiencePhase.RUNNING -> Color(0xFF81C784)
    ExperiencePhase.LAST_MINUTE -> Color(0xFFFFD54F)
    ExperiencePhase.FINISHED -> Color(0xFFE00000)
}

internal val ExperiencePhase.ink: Color get() = when (this) {
    ExperiencePhase.READY, ExperiencePhase.RUNNING -> Color(0xFF102317)
    ExperiencePhase.LAST_MINUTE -> Color(0xFF302600)
    ExperiencePhase.FINISHED -> Color.White
}

private val ExperienceTimerDisplay.description: String get() = when (phase) {
    ExperiencePhase.READY -> "開始前・15分"
    ExperiencePhase.RUNNING -> "残り $text"
    ExperiencePhase.LAST_MINUTE -> "残り1分以内・$text"
    ExperiencePhase.FINISHED -> "15分の体験が終了しました"
}

@Composable
internal fun rememberAnimatedPhaseColors(phase: ExperiencePhase): Pair<Color, Color> {
    val bg by animateColorAsState(
        targetValue = phase.background,
        animationSpec = tween(AuraMotion.STANDARD_MS),
        label = "timer-bg",
    )
    val fg by animateColorAsState(
        targetValue = phase.ink,
        animationSpec = tween(AuraMotion.STANDARD_MS),
        label = "timer-ink",
    )
    return bg to fg
}

@Composable
internal fun rememberLastMinutePulse(phase: ExperiencePhase): Float {
    val reducedMotion = rememberReducedMotion()
    if (phase != ExperiencePhase.LAST_MINUTE || reducedMotion) return 1f
    val transition = rememberInfiniteTransition(label = "timer-last-minute")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.76f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "timer-pulse-alpha",
    )
    return alpha
}

@Composable
internal fun ExperienceTimerResetButton(onReset: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onReset,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .auraPressScale(interactionSource)
            .testTag("stream-timer-reset"),
    ) {
        Text("リセット")
    }
}

@Composable
internal fun ExperienceTimerHeader(
    timer: ExperienceTimerDisplay,
    onStart: () -> Unit,
    onReset: () -> Unit,
) {
    val (bg, ink) = rememberAnimatedPhaseColors(timer.phase)
    val pulseAlpha = rememberLastMinutePulse(timer.phase)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "XREAL AURA",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            color = bg,
            contentColor = ink,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .graphicsLayer { alpha = pulseAlpha }
                .semantics { stateDescription = uiText(timer.description) },
        ) {
            Text(
                timer.text,
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge.merge(TabularMonoStyle),
            )
        }
        TextButton(
            onClick = onStart,
            enabled = !timer.started,
            contentPadding = PaddingValues(4.dp),
            modifier = Modifier.defaultMinSize(minWidth = 48.dp),
        ) {
            Text("開始", maxLines = 1)
        }
        TextButton(
            onClick = onReset,
            contentPadding = PaddingValues(4.dp),
            modifier = Modifier.defaultMinSize(minWidth = 48.dp),
        ) {
            Text("リセット", maxLines = 1, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun ExperienceMenuButton(
    controlsVisible: Boolean,
    timer: ExperienceTimerDisplay,
    modifier: Modifier = Modifier,
    appCountdown: AppCountdown? = null,
    now: Long = 0L,
    onClick: () -> Unit,
) {
    val (bg, ink) = rememberAnimatedPhaseColors(timer.phase)
    val pulseAlpha = rememberLastMinutePulse(timer.phase)
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = pulseAlpha }
            .auraPressScale(interactionSource)
            .semantics { stateDescription = uiText(timer.description) },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = ink),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth().testTag("stream-session-row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (controlsVisible) "閉じる" else "操作",
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    timer.text,
                    style = MaterialTheme.typography.labelSmall.merge(TabularMonoStyle),
                    maxLines = 1,
                )
            }
            AnimatedVisibility(
                visible = appCountdown != null,
                enter = fadeIn(tween(AuraMotion.STANDARD_MS)) + expandVertically(tween(AuraMotion.STANDARD_MS)),
                exit = fadeOut(tween(AuraMotion.EXIT_MS)) + shrinkVertically(tween(AuraMotion.EXIT_MS)),
            ) {
                if (appCountdown != null) {
                    Surface(
                        color = AppTimerBackground,
                        contentColor = AppTimerInk,
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        AppExperienceTimerRow(
                            appCountdown,
                            now,
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp).testTag("stream-app-timer-row"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppExperienceTimerRow(countdown: AppCountdown?, now: Long, modifier: Modifier = Modifier) {
    if (countdown == null) return
    val display = countdown.display(now)
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            countdown.app.label,
            Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            display.text,
            style = MaterialTheme.typography.labelSmall.merge(TabularMonoStyle),
        )
    }
}
