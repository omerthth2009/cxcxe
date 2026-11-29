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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.toSize
import io.androidpoet.mirage.MeshGradient
import io.androidpoet.mirage.liquidMetal
import io.androidpoet.mirage.water
import com.skydoves.cloudy.Sky
import com.skydoves.cloudy.cloudy
import com.skydoves.cloudy.liquidGlass
import com.skydoves.cloudy.rememberSky
import com.skydoves.cloudy.sky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared Cloudy [Sky] backdrop holder provided down through Wesal's screen hierarchy
 * so floating docks, headers, composers, and overlays refract live content beneath them.
 */
val LocalWesalSky = compositionLocalOf<Sky?> { null }

/**
 * Tracks whether composition is currently inside a [Modifier.sky] capture subtree.
 * Applying [Modifier.cloudy] or [Modifier.liquidGlass] referencing the same [Sky] inside
 * its own capture subtree creates a cyclic RenderNode draw crash on frame 2, so blurred
 * modifiers cleanly no-op whenever [LocalWesalInsideSkySource] is true.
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
            }.getOrDefault(false)
            agslSupported = ok
            return ok
        }
    }
}

/**
 * Returns true when running inside JVM Robolectric or Android Studio Compose Preview,
 * where native JNI engines (Filament/SceneView, librive-android.so) or AGSL shaders
 * are unavailable or unsupported.
 */
fun isWesalRobolectricRuntime(): Boolean {
    return Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true) ||
        Build.PRODUCT.contains("robolectric", ignoreCase = true)
}

/**
 * Returns true when running inside an Android Emulator (goldfish/ranchu/EGL_emulation),
 * where third-party EGL/Filament/OpenGL PLS drivers may fail on unsupported attributes
 * such as `EGL_PROTECTED_CONTENT_EXT (0x32C0)`.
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
 * Provides a root Cloudy [Sky] backdrop for sibling overlay surfaces (docks, headers, dialogs).
 */
@Composable
fun WesalSkyProvider(
    modifier: Modifier = Modifier,
    content: @Composable (Sky?) -> Unit,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    val skyState = if (nativeSafe) rememberSky() else null
    CompositionLocalProvider(LocalWesalSky provides skyState) {
        Box(modifier = modifier) {
            content(skyState)
        }
    }
}

/**
 * Safe container that marks its subtree as the single background source captured by [LocalWesalSky]
 * and prevents descendant blurred overlays from creating a cyclic RenderNode dependency.
 */
@Composable
fun WesalSkySourceContainer(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val alreadyInside = LocalWesalInsideSkySource.current
    val captureModifier = if (enabled && !alreadyInside) {
        modifier.wesalSkySource(enabled = true)
    } else {
        modifier
    }
    CompositionLocalProvider(LocalWesalInsideSkySource provides (alreadyInside || enabled)) {
        Box(modifier = captureModifier, content = content)
    }
}

/**
 * Marks a container (background or scrollable list) as the live source captured by [LocalWesalSky].
 * Prefer [WesalSkySourceContainer] so descendant overlays never attempt cyclic backdrop reads.
 */
@Composable
fun Modifier.wesalSkySource(enabled: Boolean = true): Modifier {
    val skyState = LocalWesalSky.current
    val nativeSafe = isWesalNativeGpuSafe()
    val alreadyInside = LocalWesalInsideSkySource.current
    return if (enabled && nativeSafe && skyState != null && !alreadyInside) {
        this.sky(skyState)
    } else {
        this
    }
}

/**
 * Applies genuine GPU backdrop blur via Cloudy (`Modifier.cloudy`) against the nearest [LocalWesalSky].
 * Safely skips if called inside the same [Sky] source subtree to avoid cyclic RenderNode recording.
 */
@Composable
fun Modifier.wesalBackdropBlur(
    radius: Int = 18,
    enabled: Boolean = true,
): Modifier {
    val skyState = LocalWesalSky.current
    val nativeSafe = isWesalNativeGpuSafe()
    val insideSkySource = LocalWesalInsideSkySource.current
    return if (enabled && nativeSafe && skyState != null && !insideSkySource) {
        this.cloudy(sky = skyState, radius = radius)
    } else {
        this
    }
}

/**
 * Applies Cloudy Liquid Glass refraction (`Modifier.liquidGlass`) plus backdrop blur on API 33+,
 * falling back cleanly to [wesalBackdropBlur] on API < 33 and safely skipping if inside a [Sky] source.
 */
@Composable
fun Modifier.wesalLiquidGlassLens(
    blurRadius: Int = 18,
    enabled: Boolean = true,
): Modifier {
    val skyState = LocalWesalSky.current
    val nativeSafe = isWesalNativeGpuSafe()
    val insideSkySource = LocalWesalInsideSkySource.current
    if (!enabled || !nativeSafe || skyState == null || insideSkySource) return this

    val agslSafe = remember { WesalShaderCapabilities.canUseAgslShaders() }
    var lensCenter by remember { mutableStateOf(Offset.Zero) }
    var lensSize by remember { mutableStateOf(Size.Zero) }

    val positioned = if (agslSafe) {
        this.onGloballyPositioned { coords ->
            val size = coords.size.toSize()
            if (size.width > 1f && size.height > 1f) {
                val localCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                if (lensSize != size || lensCenter != localCenter) {
                    lensSize = size
                    lensCenter = localCenter
                }
            }
        }
    } else {
        this
    }

    val withGlass = if (agslSafe && lensSize.width > 1f && lensSize.height > 1f) {
        positioned.liquidGlass(
            lensCenter = lensCenter,
            lensSize = lensSize,
        )
    } else {
        positioned
    }

    return withGlass.cloudy(sky = skyState, radius = blurRadius)
}

/**
 * Applies Mirage AGSL procedural liquid-metal specular sheen on Android 13+ (API 33+).
 */
@Composable
fun Modifier.wesalMirageLiquidMetal(enabled: Boolean = true): Modifier {
    val nativeSafe = isWesalNativeGpuSafe()
    return if (enabled && nativeSafe && WesalShaderCapabilities.canUseAgslShaders()) {
        this.liquidMetal()
    } else {
        this
    }
}

/**
 * Applies Mirage AGSL water ripple shader accent on Android 13+ (API 33+).
 */
@Composable
fun Modifier.wesalMirageWaterRipple(enabled: Boolean = true): Modifier {
    val nativeSafe = isWesalNativeGpuSafe()
    return if (enabled && nativeSafe && WesalShaderCapabilities.canUseAgslShaders()) {
        this.water()
    } else {
        this
    }
}

/**
 * Ambient shader aurora layer powered by Mirage [MeshGradient] on Android 13+ (API 33+),
 * with an animated multi-lobe Compose radial mesh fallback for API 24–32, unsupported drivers, and Robolectric.
 */
@Composable
fun WesalMirageAuroraLayer(
    primaryGlow: Color,
    secondaryGlow: Color,
    tertiaryGlow: Color,
    modifier: Modifier = Modifier,
    intensity: Float = 0.34f,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    if (nativeSafe && WesalShaderCapabilities.canUseAgslShaders()) {
        Box(modifier = modifier.fillMaxSize()) {
            MeshGradient(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(intensity.coerceIn(0.12f, 0.55f)),
            )
            AuroraLobeOverlay(
                primaryGlow = primaryGlow,
                secondaryGlow = secondaryGlow,
                tertiaryGlow = tertiaryGlow,
                alphaScale = 0.65f,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        AuroraLobeOverlay(
            primaryGlow = primaryGlow,
            secondaryGlow = secondaryGlow,
            tertiaryGlow = tertiaryGlow,
            alphaScale = 1.0f,
            modifier = modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun AuroraLobeOverlay(
    primaryGlow: Color,
    secondaryGlow: Color,
    tertiaryGlow: Color,
    alphaScale: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "wesal_aurora_drift")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora_phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c1 = Offset(w * (0.22f + 0.08f * cos(phase)), h * (0.14f + 0.06f * sin(phase)))
        val c2 = Offset(w * (0.82f + 0.07f * sin(phase * 0.8f)), h * (0.34f + 0.07f * cos(phase)))
        val c3 = Offset(w * (0.48f + 0.09f * cos(phase * 1.2f)), h * (0.86f + 0.05f * sin(phase)))

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = (primaryGlow.alpha * alphaScale).coerceIn(0f, 1f)), Color.Transparent),
                center = c1,
                radius = w * 0.82f,
            ),
            radius = w * 0.82f,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryGlow.copy(alpha = (secondaryGlow.alpha * alphaScale).coerceIn(0f, 1f)), Color.Transparent),
                center = c2,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = c2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiaryGlow.copy(alpha = (tertiaryGlow.alpha * alphaScale).coerceIn(0f, 1f)), Color.Transparent),
                center = c3,
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = c3,
        )
    }
}
