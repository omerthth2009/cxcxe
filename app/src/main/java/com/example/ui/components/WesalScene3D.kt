package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.lifecycle.WesalCrashlytics
import com.example.ui.theme.WesalThemeTokens
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Position
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader
import kotlin.math.cos
import kotlin.math.sin

private object WesalScene3DCapabilities {
    private const val TAG = "WesalScene3D"

    @Volatile
    private var supported: Boolean? = null

    fun isSupported(context: Context): Boolean {
        supported?.let { return it }
        synchronized(this) {
            supported?.let { return it }
            // Never probe EGL14 contexts synchronously on the Compose/UI thread because modifying
            // the current EGL context/surface on the UI thread can destabilize HWUI rendering.
            val result = runCatching {
                if (isWesalEmulatorDevice()) {
                    Log.i(TAG, "Emulator EGL environment detected; using Compose 3D fallback")
                    return@runCatching false
                }
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val glEsVersion = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
                if (glEsVersion < 0x30000) {
                    Log.w(TAG, "Device GLES version 0x${glEsVersion.toString(16)} < 3.0; using Compose 3D fallback")
                    return@runCatching false
                }
                context.assets.open("models/wesal_crystal.glb").close()
                Class.forName("io.github.sceneview.SceneFactoriesKt")
                true
            }.onFailure { err ->
                Log.e(TAG, "Filament/SceneView unavailable; using Compose 3D fallback", err)
                WesalCrashlytics.recordNonFatal("scene3d_capabilities", err)
            }.getOrDefault(false)
            WesalCrashlytics.setCustomKey("scene3d_fallback", !result)
            supported = result
            return result
        }
    }
}

/**
 * Filament-backed 3D crystal prism + orbital halo emblem rendered via SceneView Compose
 * on large hero containers, with an instant lightweight Canvas prism fallback for compact icons,
 * backgrounded lifecycles, emulators, and JVM tests.
 */
@Composable
fun WesalCrystalScene3D(
    modifier: Modifier = Modifier,
    interactiveOrbit: Boolean = true,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scene3dSupported = remember(context, nativeSafe) {
        nativeSafe && WesalScene3DCapabilities.isSupported(context)
    }
    val tokens = WesalThemeTokens.colors
    val primary = tokens.accentSolid
    val tertiary = tokens.accentInk
    val orbitColor = tokens.inkPrimary.copy(alpha = 0.45f)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val largeEnoughForFilament = maxWidth >= 88.dp && maxHeight >= 88.dp
        if (!scene3dSupported || !largeEnoughForFilament || !isStarted) {
            WesalCrystal3DFallback(
                primary = primary,
                tertiary = tertiary,
                orbitColor = orbitColor,
                animated = isStarted,
                modifier = Modifier.fillMaxSize(),
            )
            return@BoxWithConstraints
        }

        val engine = rememberEngine()
        val modelLoader = rememberModelLoader(engine)
        val modelInstance = rememberModelInstance(modelLoader, "models/wesal_crystal.glb")
        val cameraNode = rememberCameraNode(engine) {
            position = Position(x = 0.0f, y = 0.18f, z = 2.65f)
            lookAt(Position(0.0f, 0.0f, 0.0f))
        }
        val manipulator = if (interactiveOrbit) rememberCameraManipulator() else null
        val haloBrush = remember(primary, tertiary) {
            Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.20f),
                    tertiary.copy(alpha = 0.08f),
                    Color.Transparent,
                )
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(haloBrush),
            contentAlignment = Alignment.Center,
        ) {
            if (modelInstance != null) {
                SceneView(
                    modifier = Modifier.fillMaxSize(),
                    surfaceType = SurfaceType.TextureSurface,
                    engine = engine,
                    modelLoader = modelLoader,
                    cameraNode = cameraNode,
                    cameraManipulator = manipulator,
                    isOpaque = false,
                ) {
                    ModelNode(
                        modelInstance = modelInstance,
                        scaleToUnits = 1.38f,
                        autoAnimate = true,
                    )
                }
            } else {
                WesalCrystal3DFallback(
                    primary = primary,
                    tertiary = tertiary,
                    orbitColor = orbitColor,
                    animated = isStarted,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun WesalCrystal3DFallback(
    primary: Color,
    tertiary: Color,
    orbitColor: Color,
    animated: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val angle = if (animated) {
        val transition = rememberInfiniteTransition(label = "wesal_crystal_fallback")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283185f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "crystal_spin",
        ).value
    } else {
        0.7f
    }

    Canvas(
        modifier = modifier.drawWithCache {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.36f
            val glowBrush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = (r * 1.45f).coerceAtLeast(1f),
            )
            val facetBrush = Brush.linearGradient(
                colors = listOf(primary, tertiary),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r),
            )
            onDrawBehind {
                drawCircle(
                    brush = glowBrush,
                    radius = r * 1.45f,
                    center = Offset(cx, cy),
                )
                val rx = r * (0.62f + 0.38f * cos(angle))
                val crystalPath = Path().apply {
                    moveTo(cx, cy - r * 1.05f)
                    lineTo(cx + rx, cy)
                    lineTo(cx, cy + r * 0.95f)
                    lineTo(cx - rx, cy)
                    close()
                }
                drawPath(path = crystalPath, brush = facetBrush)
                val orbitY = cy + r * 0.12f * sin(angle)
                drawOval(
                    color = orbitColor,
                    topLeft = Offset(cx - r * 1.15f, orbitY - r * 0.32f),
                    size = Size(r * 2.3f, r * 0.64f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    ) {}
}
