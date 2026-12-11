package tech.devline.scropy_ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import tech.devline.scropy_ui.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.devline.scropy_ui.ui.components.AuraIcons
import tech.devline.scropy_ui.ui.motion.AuraMotion
import tech.devline.scropy_ui.ui.motion.LiveStatusDot
import tech.devline.scropy_ui.ui.motion.auraPressScale
import tech.devline.scropy_ui.ui.motion.rememberReducedMotion
import tech.devline.scropy_ui.ui.theme.AuraCyanDark
import tech.devline.scropy_ui.ui.theme.AuraDeckBorder
import tech.devline.scropy_ui.ui.theme.AuraDeckScrim
import tech.devline.scropy_ui.ui.theme.AuraErrorDark
import tech.devline.scropy_ui.ui.theme.AuraInkDark
import tech.devline.scropy_ui.ui.theme.AuraInkMutedDark
import tech.devline.scropy_ui.ui.theme.AuraLiveGreen
import tech.devline.scropy_ui.ui.theme.AuraWarningAmber
import tech.devline.scropy_ui.ui.theme.TabularMonoStyle

/** Compact 1-to-2 line telemetry HUD showing link, resolution, FPS, bitrate, Puck temp, battery & network. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun StreamConnectionBadge(
    connectionStatus: String,
    videoRates: String,
    modifier: Modifier = Modifier,
    puckTemperature: String? = null,
    puckBattery: PuckBattery? = null,
    puckNetworkOnline: Boolean? = null,
    editionBadge: String? = null,
) {
    val telemetry = parseStreamTelemetry(connectionStatus, videoRates, puckTemperature)
    val isLive = connectionStatus.contains("接続中")
    val isFailed = connectionStatus.contains("失敗")
    val dotColor = when {
        isLive -> AuraLiveGreen
        isFailed -> AuraErrorDark
        else -> AuraWarningAmber
    }
    val statusParts = listOfNotNull(
        telemetry.statusLine.takeIf { it.isNotBlank() }?.let(::uiText),
        telemetry.resolution,
    ).joinToString(" · ")

    val deg = telemetry.puckDegreesC
    val thermalAccent by animateColorAsState(
        targetValue = when {
            deg == null -> AuraInkMutedDark
            deg >= 45 -> AuraErrorDark
            deg >= 40 -> AuraWarningAmber
            else -> AuraCyanDark
        },
        animationSpec = tween(AuraMotion.STANDARD_MS),
        label = "puck-thermal-accent",
    )

    val batteryColor = when {
        puckBattery == null -> AuraInkMutedDark
        puckBattery.charging -> AuraLiveGreen
        puckBattery.percent <= 20 -> AuraErrorDark
        puckBattery.percent <= 40 -> AuraWarningAmber
        else -> AuraLiveGreen
    }

    val metricStyle = MaterialTheme.typography.labelSmall.merge(TabularMonoStyle).copy(
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
    )

    Surface(
        modifier,
        shape = RoundedCornerShape(10.dp),
        color = AuraDeckScrim,
        contentColor = AuraInkDark,
        border = BorderStroke(1.dp, AuraDeckBorder),
    ) {
        Column(
            Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // Connection + Resolution + subtle USER edition tag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LiveStatusDot(
                        color = dotColor,
                        pulsing = isLive || !isFailed,
                        size = 5.dp,
                    )
                    if (!editionBadge.isNullOrBlank()) {
                        val badgeAccent = if (editionBadge == "USER") Color(0xFF16C98D) else AuraCyanDark
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = badgeAccent.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, badgeAccent.copy(alpha = 0.85f)),
                        ) {
                            androidx.compose.material3.Text(
                                text = editionBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = badgeAccent,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    androidx.compose.material3.Text(
                        text = statusParts,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .testTag("stream-status-line"),
                        style = metricStyle,
                        color = AuraInkDark,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // FPS
                telemetry.fpsLabel?.let { fps ->
                    androidx.compose.material3.Text(
                        text = fps,
                        style = metricStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = AuraCyanDark,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Bitrate
                telemetry.bitrateLabel?.let { mbps ->
                    androidx.compose.material3.Text(
                        text = mbps,
                        style = metricStyle,
                        color = AuraInkDark.copy(alpha = 0.92f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Puck Temperature (never truncated)
                if (puckTemperature != null) {
                    androidx.compose.material3.Text(
                        text = puckTemperature,
                        modifier = Modifier.testTag("stream-puck-temperature"),
                        style = metricStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = thermalAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Puck Battery (mini battery icon + percentage)
                puckBattery?.let { batt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.testTag("stream-puck-battery"),
                    ) {
                        MiniBatteryIcon(
                            percent = batt.percent,
                            color = batteryColor,
                        )
                        androidx.compose.material3.Text(
                            text = "${batt.percent}%",
                            style = metricStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = batteryColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // Puck Wi-Fi / Network status
                puckNetworkOnline?.let { online ->
                    val netColor = if (online) AuraCyanDark else AuraErrorDark
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.testTag("stream-puck-network"),
                    ) {
                        Icon(
                            imageVector = if (online) AuraIcons.Wifi else AuraIcons.WifiOff,
                            contentDescription = null,
                            tint = netColor,
                            modifier = Modifier.size(12.dp),
                        )
                        androidx.compose.material3.Text(
                            text = uiText(if (online) "オンライン" else "オフライン"),
                            style = metricStyle,
                            color = netColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Optional audio warning note
            telemetry.warning?.let { warn ->
                androidx.compose.material3.Text(
                    text = uiText(warn),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = AuraWarningAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Crisp 16×9 dp mini battery glyph with dynamic fill level. */
@Composable
private fun MiniBatteryIcon(
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(width = 16.dp, height = 9.dp)) {
        val strokePx = 1.1.dp.toPx()
        val capW = 1.8.dp.toPx()
        val capH = size.height * 0.46f
        val bodyW = size.width - capW - 1.dp.toPx()
        // Outer battery shell
        drawRoundRect(
            color = color,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(bodyW - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = strokePx),
        )
        // Terminal cap
        drawRoundRect(
            color = color,
            topLeft = Offset(bodyW + 0.5.dp.toPx(), (size.height - capH) / 2f),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
        // Inner charge fill
        val pad = strokePx + 1.dp.toPx()
        val innerMaxW = (bodyW - pad * 2f).coerceAtLeast(0f)
        val fillW = innerMaxW * (percent.coerceIn(0, 100) / 100f)
        if (fillW > 0.5f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(pad, pad),
                size = Size(fillW, (size.height - pad * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        }
    }
}

@Composable
internal fun StreamToolbar(
    connectionStatus: String,
    videoRates: String,
    controlsVisible: Boolean,
    timer: ExperienceTimerDisplay,
    appCountdown: AppCountdown?,
    now: Long,
    onTimerStart: () -> Unit,
    onCloseAllApps: () -> Unit,
    modifier: Modifier = Modifier,
    puckTemperature: String? = null,
    puckBattery: PuckBattery? = null,
    puckNetworkOnline: Boolean? = null,
    editionBadge: String? = null,
    showBadge: Boolean = true,
    onToggleControls: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val (timerBg, timerInk) = rememberAnimatedPhaseColors(timer.phase)
    val pulseAlpha = rememberLastMinutePulse(timer.phase)

    Column(
        modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(4.dp)
            .animateContentSize(tween(if (reducedMotion) 0 else AuraMotion.STANDARD_MS, easing = AuraMotion.Decelerate)),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AnimatedContent(
            targetState = controlsVisible,
            transitionSpec = {
                val dur = if (reducedMotion) AuraMotion.QUICK_MS else AuraMotion.STANDARD_MS
                fadeIn(tween(dur)) togetherWith fadeOut(tween(AuraMotion.EXIT_MS))
            },
            label = "stream-toolbar-toggle",
        ) { expanded ->
            if (expanded) {
                val closeAllInteraction = remember { MutableInteractionSource() }
                val closeMenuInteraction = remember { MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().testTag("stream-session-row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f).testTag("stream-countdowns"),
                    ) {
                        Column {
                            Surface(
                                onClick = onTimerStart,
                                enabled = !timer.started,
                                color = timerBg,
                                contentColor = timerInk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 30.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .testTag("stream-timer-start")
                                    .semantics { stateDescription = "${uiText("体験 残り")} ${timer.text}" },
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 6.dp, vertical = 3.dp).testTag("stream-total-timer"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        timer.text,
                                        style = MaterialTheme.typography.labelLarge.merge(TabularMonoStyle),
                                        maxLines = 1,
                                    )
                                    if (!timer.started) {
                                        Text("開始", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                            Surface(
                                color = AppTimerBackground,
                                contentColor = AppTimerInk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stream-app-timer-row")
                                    .semantics {
                                        stateDescription = appCountdown?.let {
                                            "${uiText(it.app.label)} ${it.display(now).text}"
                                        } ?: "APP --:--"
                                    },
                            ) {
                                Box(Modifier.padding(vertical = 1.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        appCountdown?.display(now)?.text ?: "--:--",
                                        style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onCloseAllApps,
                        interactionSource = closeAllInteraction,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, AuraDeckBorder),
                        modifier = Modifier
                            .width(64.dp)
                            .heightIn(min = 48.dp)
                            .auraPressScale(closeAllInteraction)
                            .testTag("stream-close-all"),
                        contentPadding = PaddingValues(4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) {
                        Text(
                            "全APPを閉じる",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = onToggleControls,
                        interactionSource = closeMenuInteraction,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .width(56.dp)
                            .heightIn(min = 48.dp)
                            .auraPressScale(closeMenuInteraction)
                            .testTag("stream-menu"),
                        contentPadding = PaddingValues(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = timerBg, contentColor = timerInk),
                    ) {
                        Text("閉じる", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            } else {
                ExperienceMenuButton(
                    controlsVisible = false,
                    timer = timer,
                    modifier = Modifier.fillMaxWidth().testTag("stream-menu"),
                    appCountdown = appCountdown,
                    now = now,
                    onClick = onToggleControls,
                )
            }
        }
        if (showBadge) {
            StreamConnectionBadge(
                connectionStatus = connectionStatus,
                videoRates = videoRates,
                modifier = Modifier.fillMaxWidth().testTag("stream-statistics"),
                puckTemperature = puckTemperature,
                puckBattery = puckBattery,
                puckNetworkOnline = puckNetworkOnline,
                editionBadge = editionBadge,
            )
        }
    }
}
