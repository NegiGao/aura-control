package tech.devline.scropy_ui.ui.motion

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Standard motion constants for Aura Control (Mode: Operate). */
internal object AuraMotion {
    const val QUICK_MS = 120
    const val STANDARD_MS = 220
    const val EMPHASIZED_MS = 280
    const val EXIT_MS = 170

    val Decelerate = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val Accelerate = CubicBezierEasing(0.4f, 0f, 1f, 1f)
}

/** Honors Android's system "Remove animations" accessibility setting. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/** Tactile spring press scale that never intercepts touch input. */
internal fun Modifier.auraPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f,
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "aura-press-scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Material 3 shared-axis horizontal transition for screen navigation. */
internal fun auraScreenTransition(forward: Boolean, reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) {
        return fadeIn(tween(AuraMotion.QUICK_MS)) togetherWith fadeOut(tween(AuraMotion.QUICK_MS))
    }
    val enterOffset: (Int) -> Int = { width -> if (forward) (width * 0.14f).toInt() else -(width * 0.10f).toInt() }
    val exitOffset: (Int) -> Int = { width -> if (forward) -(width * 0.08f).toInt() else (width * 0.14f).toInt() }
    return (slideInHorizontally(
        animationSpec = tween(AuraMotion.EMPHASIZED_MS, easing = AuraMotion.Decelerate),
        initialOffsetX = enterOffset,
    ) + fadeIn(tween(AuraMotion.STANDARD_MS, easing = FastOutSlowInEasing))) togetherWith
        (slideOutHorizontally(
            animationSpec = tween(AuraMotion.EXIT_MS, easing = AuraMotion.Accelerate),
            targetOffsetX = exitOffset,
        ) + fadeOut(tween(AuraMotion.EXIT_MS, easing = AuraMotion.Accelerate)))
}

internal fun auraCardEnter(reducedMotion: Boolean): EnterTransition =
    if (reducedMotion) fadeIn(tween(AuraMotion.QUICK_MS))
    else fadeIn(tween(AuraMotion.STANDARD_MS, easing = AuraMotion.Decelerate)) +
        scaleIn(initialScale = 0.97f, animationSpec = tween(AuraMotion.STANDARD_MS, easing = AuraMotion.Decelerate))

internal fun auraCardExit(reducedMotion: Boolean): ExitTransition =
    fadeOut(tween(if (reducedMotion) AuraMotion.QUICK_MS else AuraMotion.EXIT_MS))

/** Subtle live telemetry indicator dot with optional soft pulse ring. */
@Composable
internal fun LiveStatusDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    val reducedMotion = rememberReducedMotion()
    val shouldPulse = pulsing && !reducedMotion
    val pulseProgress = if (shouldPulse) {
        val transition = rememberInfiniteTransition(label = "live-dot")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = AuraMotion.Decelerate),
                repeatMode = RepeatMode.Restart,
            ),
            label = "live-dot-ring",
        )
        progress
    } else 0f

    Box(modifier.size(size * 2f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 2f)) {
            val coreRadius = (size.toPx() / 2f)
            if (shouldPulse) {
                val ringRadius = coreRadius + (this.size.minDimension / 2f - coreRadius) * pulseProgress
                drawCircle(
                    color = color.copy(alpha = (1f - pulseProgress) * 0.45f),
                    radius = ringRadius,
                )
            }
            drawCircle(color = color, radius = coreRadius)
        }
    }
}

/** Optical concentric signal-wave indicator for connecting states. */
@Composable
internal fun OpticalConnectBeacon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    val reducedMotion = rememberReducedMotion()
    val phase = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "connect-beacon")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "beacon-phase",
        )
        p
    } else 0.35f

    Canvas(modifier.size(size)) {
        val maxR = this.size.minDimension / 2f
        val stroke = 2.dp.toPx()
        for (i in 0..1) {
            val p = (phase + i * 0.5f) % 1f
            val r = maxR * (0.28f + 0.68f * p)
            val alpha = (1f - p).coerceIn(0f, 1f) * 0.65f
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = r,
                style = Stroke(width = stroke),
            )
        }
        drawCircle(color = color.copy(alpha = 0.22f), radius = maxR * 0.28f)
        drawCircle(color = color, radius = maxR * 0.14f)
    }
}
