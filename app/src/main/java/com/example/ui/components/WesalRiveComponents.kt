package com.example.ui.components

import androidx.annotation.RawRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Alignment as RiveAlignment
import app.rive.runtime.kotlin.core.Fit
import com.example.R

/**
 * Low-level Rive state-machine host backed by [RiveAnimationView] on Android devices
 * and a synchronized Jetpack Compose Canvas fallback under Robolectric/Preview.
 */
@Composable
fun WesalRiveStateView(
    @RawRes resId: Int,
    stateMachineName: String,
    boolInputs: Map<String, Boolean> = emptyMap(),
    numberInputs: Map<String, Float> = emptyMap(),
    triggerCounter: Pair<String, Int>? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    if (!nativeSafe) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallback()
        }
        return
    }

    var lastFiredCount by remember(resId, stateMachineName) { mutableIntStateOf(0) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            RiveAnimationView(context).apply {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
                setRiveResource(
                    resId = resId,
                    stateMachineName = stateMachineName,
                    autoplay = true,
                    fit = Fit.CONTAIN,
                    alignment = RiveAlignment.CENTER,
                )
            }
        },
        update = { view ->
            boolInputs.forEach { (name, value) ->
                runCatching { view.setBooleanState(stateMachineName, name, value) }
            }
            numberInputs.forEach { (name, value) ->
                runCatching { view.setNumberState(stateMachineName, name, value) }
            }
            if (triggerCounter != null && triggerCounter.second > lastFiredCount) {
                lastFiredCount = triggerCounter.second
                runCatching { view.fireState(stateMachineName, triggerCounter.first) }
            }
        },
    )
}

/**
 * State-driven Rive connectivity emblem reacting live to [isOnline] and [isSyncing].
 */
@Composable
fun WesalRiveConnectivityIndicator(
    isOnline: Boolean,
    isSyncing: Boolean = false,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val accent = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    WesalRiveStateView(
        resId = R.raw.rive_wesal_connectivity,
        stateMachineName = "ConnectivitySM",
        boolInputs = mapOf(
            "isOnline" to isOnline,
            "isSyncing" to isSyncing,
        ),
        contentDescription = if (isOnline) "متصل" else "غير متصل",
        modifier = modifier.size(size),
    ) {
        WesalRiveOrbFallback(
            coreColor = accent,
            ringColor = accent.copy(alpha = if (isSyncing) 0.72f else 0.36f),
            animated = isOnline || isSyncing,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * State-driven Rive voice pulse emblem reactive to recording/playback state & live audio intensity.
 */
@Composable
fun WesalRiveVoicePulse(
    isRecording: Boolean,
    isPlaying: Boolean,
    intensity: Float = 0.5f,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val color = when {
        isRecording -> MaterialTheme.colorScheme.error
        isPlaying -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    WesalRiveStateView(
        resId = R.raw.rive_wesal_voice_pulse,
        stateMachineName = "VoicePulseSM",
        boolInputs = mapOf(
            "isRecording" to isRecording,
            "isPlaying" to isPlaying,
        ),
        numberInputs = mapOf(
            "intensity" to intensity.coerceIn(0f, 1f),
        ),
        contentDescription = null,
        modifier = modifier.size(size),
    ) {
        WesalRiveOrbFallback(
            coreColor = color,
            ringColor = color.copy(alpha = 0.5f),
            animated = isRecording || isPlaying,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Interactive Rive send-feedback emblem reacting to in-flight sending & completion trigger.
 */
@Composable
fun WesalRiveSendStateIndicator(
    isSending: Boolean,
    sentNonce: Int,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    WesalRiveStateView(
        resId = R.raw.rive_wesal_send_feedback,
        stateMachineName = "SendFeedbackSM",
        boolInputs = mapOf("isSending" to isSending),
        triggerCounter = "sentTrigger" to sentNonce,
        contentDescription = null,
        modifier = modifier.size(size),
    ) {
        WesalRiveOrbFallback(
            coreColor = primary,
            ringColor = primary.copy(alpha = 0.55f),
            animated = isSending,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Interactive Rive empty-state / status orb that pulses cleanly and fires a tactile burst on tap.
 */
@Composable
fun WesalRiveInteractiveEmptyOrb(
    isError: Boolean = false,
    size: Dp = 68.dp,
    modifier: Modifier = Modifier,
) {
    var tapCount by remember { mutableIntStateOf(0) }
    val primary = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val secondary = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiary

    LaunchedEffect(isError) {
        if (isError) tapCount++
    }

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { tapCount++ },
        contentAlignment = Alignment.Center,
    ) {
        WesalRiveStateView(
            resId = R.raw.rive_wesal_empty_orb,
            stateMachineName = "EmptyOrbSM",
            boolInputs = mapOf("isError" to isError),
            triggerCounter = "tapTrigger" to tapCount,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        ) {
            WesalRiveOrbFallback(
                coreColor = primary,
                ringColor = secondary,
                animated = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WesalRiveOrbFallback(
    coreColor: Color,
    ringColor: Color,
    animated: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "rive_fallback_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rive_orb_pulse",
    )
    val scale = if (animated) pulse else 1f
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.24f * scale
        drawCircle(
            color = coreColor.copy(alpha = 0.22f),
            radius = r * 1.55f,
        )
        drawCircle(
            color = ringColor,
            radius = r * 1.38f,
            style = Stroke(width = (size.minDimension * 0.06f).coerceAtLeast(1.5f)),
        )
        drawCircle(
            color = coreColor,
            radius = r * 0.82f,
        )
    }
}
