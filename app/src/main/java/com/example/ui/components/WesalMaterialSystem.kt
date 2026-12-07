package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.lifecycle.WesalCrashlytics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Backdrop coordinator slot exposed down through Wesal's screen hierarchy.
 * Retained as a lightweight CompositionLocal token while avoiding unstable offscreen
 * offscreen RenderNode captures that can blank HWUI windows across dialogs/IME/transitions.
 */
val LocalWesalSky = compositionLocalOf<Any?> { null }

/**
 * Tracks whether composition is currently inside a background capture subtree so sibling
 * foreground surfaces (TopBar, Dock, Cards, Dialogs) stay cleanly isolated.
 */
val LocalWesalInsideSkySource = compositionLocalOf { false }

private object WesalShaderCapabilities {
    private const val TAG = "WesalShaderCapabilities"

    @Volatile
    private var agslSupported: Boolean? = null

    fun canUseAgslShaders(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (isWesalEmulatorDevice()) return false
        agslSupported?.let { return it }
        synchronized(this) {
            agslSupported?.let { return it }
            val ok = runCatching {
                RuntimeShader("half4 main(float2 coord) { return half4(0.0); }")
                true
            }.onFailure { err ->
                Log.w(TAG, "AGSL RuntimeShader unavailable; falling back to Compose Canvas layers", err)
                WesalCrashlytics.recordNonFatal("agsl_shader_probe", err)
            }.getOrDefault(false)
            agslSupported = ok
            return ok
        }
    }
}

/**
 * Returns true when running inside JVM Robolectric or Android Studio Compose Preview.
 */
fun isWesalRobolectricRuntime(): Boolean {
    return Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true) ||
        Build.PRODUCT.contains("robolectric", ignoreCase = true)
}

/**
 * Returns true when running inside an Android Emulator.
 */
fun isWesalEmulatorDevice(): Boolean {
    return Build.FINGERPRINT.startsWith("generic", ignoreCase = true) ||
        Build.FINGERPRINT.startsWith("unknown", ignoreCase = true) ||
        Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
        Build.FINGERPRINT.contains("sdk_gphone", ignoreCase = true) ||
        Build.MODEL.contains("google_sdk", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
        Build.MODEL.contains("sdk_gphone", ignoreCase = true) ||
        Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.HARDWARE.contains("cutf8", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk", ignoreCase = true) ||
        Build.PRODUCT.contains("emulator", ignoreCase = true) ||
        Build.PRODUCT.contains("simulator", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
        (Build.BRAND.startsWith("generic", ignoreCase = true) && Build.DEVICE.startsWith("generic", ignoreCase = true))
}

@Composable
fun isWesalNativeGpuSafe(): Boolean {
    val inspection = LocalInspectionMode.current
    return remember(inspection) { !inspection && !isWesalRobolectricRuntime() }
}

/**
 * Provides a root backdrop coordination scope without attaching live Cloudy offscreen RenderNode
 * captures that cause HWUI blanking on window/lifecycle/IME changes.
 */
@Composable
fun WesalSkyProvider(
    modifier: Modifier = Modifier,
    content: @Composable (Any?) -> Unit,
) {
    CompositionLocalProvider(LocalWesalSky provides null) {
        Box(modifier = modifier) {
            content(null)
        }
    }
}

/**
 * Marks a background subtree so foreground overlays remain architecturally isolated.
 */
@Composable
fun WesalSkySourceContainer(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val alreadyInside = LocalWesalInsideSkySource.current
    CompositionLocalProvider(LocalWesalInsideSkySource provides (alreadyInside || enabled)) {
        Box(modifier = modifier, content = content)
    }
}

@Composable
fun Modifier.wesalSkySource(enabled: Boolean = true): Modifier = this

@Composable
fun Modifier.wesalBackdropBlur(
    radius: Int = 18,
    enabled: Boolean = true,
): Modifier = this

@Composable
fun Modifier.wesalLiquidGlassLens(
    blurRadius: Int = 18,
    enabled: Boolean = true,
): Modifier = this

/**
 * Lightweight specular rim sheen modifier replacing heavy per-item AGSL liquidMetal shader passes
 * that can drop frames or fail inside secondary Dialog windows.
 */
@Composable
fun Modifier.wesalMirageLiquidMetal(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val sheen = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.Transparent,
                Color.White.copy(alpha = 0.12f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        onDrawWithContent {
            drawContent()
            drawRect(sheen)
        }
    }
}

@Composable
fun Modifier.wesalMirageWaterRipple(enabled: Boolean = true): Modifier = this

/**
 * Smooth ambient aurora layer rendered with GPU-cached radial gradients and transform-only drift
 * so frame allocations remain zero during 60/120 FPS animation.
 */
@Composable
fun WesalMirageAuroraLayer(
    primaryGlow: Color,
    secondaryGlow: Color,
    tertiaryGlow: Color,
    modifier: Modifier = Modifier,
    intensity: Float = 0.34f,
) {
    AuroraLobeOverlay(
        primaryGlow = primaryGlow,
        secondaryGlow = secondaryGlow,
        tertiaryGlow = tertiaryGlow,
        alphaScale = (intensity * 2.2f).coerceIn(0.45f, 1.0f),
        modifier = modifier.fillMaxSize(),
    )
}

@Composable
private fun AuroraLobeOverlay(
    primaryGlow: Color,
    secondaryGlow: Color,
    tertiaryGlow: Color,
    alphaScale: Float,
    modifier: Modifier = Modifier,
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isLifecycleActive = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val phase by if (isLifecycleActive) {
        val transition = rememberInfiniteTransition(label = "wesal_aurora_drift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "aurora_phase",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val pColor = remember(primaryGlow, alphaScale) {
        primaryGlow.copy(alpha = (primaryGlow.alpha * alphaScale).coerceIn(0f, 1f))
    }
    val sColor = remember(secondaryGlow, alphaScale) {
        secondaryGlow.copy(alpha = (secondaryGlow.alpha * alphaScale).coerceIn(0f, 1f))
    }
    val tColor = remember(tertiaryGlow, alphaScale) {
        tertiaryGlow.copy(alpha = (tertiaryGlow.alpha * alphaScale).coerceIn(0f, 1f))
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = 14f * cos(phase)
                translationY = 10f * sin(phase)
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val c1 = Offset(w * 0.24f, h * 0.16f)
                val c2 = Offset(w * 0.80f, h * 0.36f)
                val c3 = Offset(w * 0.48f, h * 0.84f)
                val b1 = Brush.radialGradient(
                    colors = listOf(pColor, Color.Transparent),
                    center = c1,
                    radius = (w * 0.82f).coerceAtLeast(1f),
                )
                val b2 = Brush.radialGradient(
                    colors = listOf(sColor, Color.Transparent),
                    center = c2,
                    radius = (w * 0.72f).coerceAtLeast(1f),
                )
                val b3 = Brush.radialGradient(
                    colors = listOf(tColor, Color.Transparent),
                    center = c3,
                    radius = (w * 0.78f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawCircle(brush = b1, radius = w * 0.82f, center = c1)
                    drawCircle(brush = b2, radius = w * 0.72f, center = c2)
                    drawCircle(brush = b3, radius = w * 0.78f, center = c3)
                }
            },
    )
}
