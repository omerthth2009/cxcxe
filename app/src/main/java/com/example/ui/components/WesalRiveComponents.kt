package com.example.ui.components

import android.content.Context
import android.util.Log
import android.view.View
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Alignment as RiveAlignment
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.RendererType
import app.rive.runtime.kotlin.core.Rive
import com.example.R
import com.example.lifecycle.WesalCrashlytics
import com.example.ui.theme.WesalThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object WesalRiveRuntime {
    private const val TAG = "WesalRiveRuntime"

    @Volatile
    private var initResult: Boolean? = null

    fun ensureInitialized(context: Context): Boolean {
        initResult?.let { return it }
        synchronized(this) {
            initResult?.let { return it }
            val renderer = if (isWesalEmulatorDevice()) RendererType.Canvas else RendererType.Rive
            val ok = runCatching {
                Rive.init(context.applicationContext, defaultRenderer = renderer)
                true
            }.onFailure { err ->
                Log.e(TAG, "Rive native initialization failed; using Compose Canvas fallback", err)
                WesalCrashlytics.recordNonFatal("rive_init", err)
            }.getOrDefault(false)
            initResult = ok
            return ok
        }
    }
}

/**
 * Low-level Rive state-machine host backed by [RiveAnimationView] on large hero surfaces
 * and a fast zero-overhead Compose Canvas orb for inline indicators, tests, and fallbacks.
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
    val context = LocalContext.current
    val runtimeReady by produceState(initialValue = false, context, nativeSafe) {
        value = if (!nativeSafe) {
            false
        } else {
            withContext(Dispatchers.IO) {
                WesalRiveRuntime.ensureInitialized(context)
            }
        }
    }
    var riveFailed by remember(resId, stateMachineName) { mutableStateOf(false) }

    if (!runtimeReady || riveFailed) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallback()
        }
        return
    }

    var lastFiredCount by remember(resId, stateMachineName) { mutableIntStateOf(0) }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            runCatching {
                RiveAnimationView(viewContext).apply {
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
            }.getOrElse { err ->
                Log.e("WesalRiveStateView", "Failed to load Rive resource $resId ($stateMachineName); falling back", err)
                WesalCrashlytics.recordNonFatal(
                    stage = "rive_resource",
                    throwable = err,
                    extras = mapOf("state_machine" to stateMachineName),
                )
                riveFailed = true
                View(viewContext)
            }
        },
        update = { view ->
            val riveView = view as? RiveAnimationView ?: return@AndroidView
            if (riveFailed) return@AndroidView
            boolInputs.forEach { (name, value) ->
                runCatching { riveView.setBooleanState(stateMachineName, name, value) }
            }
            numberInputs.forEach { (name, value) ->
                runCatching { riveView.setNumberState(stateMachineName, name, value) }
            }
            if (triggerCounter != null && triggerCounter.second > lastFiredCount) {
                lastFiredCount = triggerCounter.second
                runCatching { riveView.fireState(stateMachineName, triggerCounter.first) }
            }
        },
    )
}

/**
 * Lightweight state-driven connectivity emblem reacting live to [isOnline] and [isSyncing]
 * without mounting inline AndroidView surface layers in scrollable headers/banners.
 */
@Composable
fun WesalRiveConnectivityIndicator(
    isOnline: Boolean,
    isSyncing: Boolean = false,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val tokens = WesalThemeTokens.colors
    val accent = if (isOnline) tokens.statusSuccess else tokens.statusError
    WesalRiveOrbFallback(
        coreColor = accent,
        ringColor = accent.copy(alpha = if (isSyncing) 0.72f else 0.36f),
        animated = isSyncing,
        modifier = modifier.size(size),
    )
}

/**
 * Lightweight voice pulse emblem reactive to recording/playback state & live audio intensity
 * without mounting heavyweight Rive AndroidViews inside IME/composer strips.
 */
@Composable
fun WesalRiveVoicePulse(
    isRecording: Boolean,
    isPlaying: Boolean,
    intensity: Float = 0.5f,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val tokens = WesalThemeTokens.colors
    val color = when {
        isRecording -> tokens.statusError
        isPlaying -> tokens.accentInk
        else -> tokens.inkSecondary
    }
    val ringAlpha = (0.35f + intensity.coerceIn(0f, 1f) * 0.4f).coerceIn(0.35f, 0.75f)
    WesalRiveOrbFallback(
        coreColor = color,
        ringColor = color.copy(alpha = ringAlpha),
        animated = isRecording || isPlaying,
        modifier = modifier.size(size),
    )
}

/**
 * Lightweight send-feedback emblem reacting to in-flight sending inside the chat composer.
 */
@Composable
fun WesalRiveSendStateIndicator(
    isSending: Boolean,
    sentNonce: Int,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier,
) {
    val primary = WesalThemeTokens.colors.accentInk
    WesalRiveOrbFallback(
        coreColor = primary,
        ringColor = primary.copy(alpha = if (sentNonce > 0) 0.65f else 0.45f),
        animated = isSending,
        modifier = modifier.size(size),
    )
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
    val tokens = WesalThemeTokens.colors
    val primary = if (isError) tokens.statusError else tokens.accentInk
    val secondary = if (isError) tokens.statusError.copy(alpha = 0.35f) else tokens.accentSolid.copy(alpha = 0.55f)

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
        if (size >= 60.dp) {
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
        } else {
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
    val scale = if (animated) {
        val transition = rememberInfiniteTransition(label = "rive_fallback_orb")
        transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rive_orb_pulse",
        ).value
    } else {
        1f
    }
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
