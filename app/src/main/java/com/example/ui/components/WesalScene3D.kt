package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES20
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
                if (!probeEglEs3Pbuffer()) {
                    Log.w(TAG, "EGL ES3 pbuffer probe failed; using Compose 3D fallback")
                    return@runCatching false
                }
                context.assets.open("models/wesal_crystal.glb").close()
                // Trigger SceneView/Filament native initialization cleanly under guard before rememberEngine().
                Class.forName("io.github.sceneview.SceneFactoriesKt")
                true
            }.onFailure { err ->
                Log.e(TAG, "Filament/SceneView unavailable; using Compose 3D fallback", err)
            }.getOrDefault(false)
            supported = result
            return result
        }
    }

    private fun probeEglEs3Pbuffer(): Boolean {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return false
        val prevContext = EGL14.eglGetCurrentContext()
        val prevDrawSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val prevReadSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        return try {
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) ||
                numConfigs[0] <= 0 ||
                configs[0] == null
            ) {
                return false
            }

            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT || EGL14.eglGetError() != EGL14.EGL_SUCCESS) {
                return false
            }

            val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE || EGL14.eglGetError() != EGL14.EGL_SUCCESS) {
                return false
            }

            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return false
            }

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
            val isEmulatedOrSoftware = renderer.contains("Emulator", ignoreCase = true) ||
                renderer.contains("SwiftShader", ignoreCase = true) ||
                renderer.contains("llvmpipe", ignoreCase = true) ||
                renderer.contains("goldfish", ignoreCase = true) ||
                renderer.contains("ranchu", ignoreCase = true)
            !isEmulatedOrSoftware
        } finally {
            runCatching {
                EGL14.eglMakeCurrent(
                    display,
                    prevDrawSurface ?: EGL14.EGL_NO_SURFACE,
                    prevReadSurface ?: EGL14.EGL_NO_SURFACE,
                    prevContext ?: EGL14.EGL_NO_CONTEXT,
                )
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            }
        }
    }
}

/**
 * Real Filament-backed 3D crystal prism + orbital halo emblem rendered via SceneView Compose.
 * Loads `assets/models/wesal_crystal.glb` with interactive camera orbit manipulation and
 * continuous glTF animation (`autoAnimate = true`), plus a lightweight Canvas prism fallback
 * in JVM Robolectric tests, Compose Previews, and devices without stable GLES 3.0 EGL contexts.
 */
@Composable
fun WesalCrystalScene3D(
    modifier: Modifier = Modifier,
    interactiveOrbit: Boolean = true,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    val context = LocalContext.current
    val scene3dSupported = remember(context, nativeSafe) {
        nativeSafe && WesalScene3DCapabilities.isSupported(context)
    }
    val tokens = WesalThemeTokens.colors
    val primary = tokens.accentSolid
    val tertiary = tokens.accentInk

    if (!scene3dSupported) {
        WesalCrystal3DFallback(
            primary = primary,
            tertiary = tertiary,
            orbitColor = tokens.inkPrimary.copy(alpha = 0.45f),
            modifier = modifier,
        )
        return
    }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val modelInstance = rememberModelInstance(modelLoader, "models/wesal_crystal.glb")
    val cameraNode = rememberCameraNode(engine) {
        position = Position(x = 0.0f, y = 0.18f, z = 2.65f)
        lookAt(Position(0.0f, 0.0f, 0.0f))
    }
    val manipulator = if (interactiveOrbit) rememberCameraManipulator() else null

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.20f),
                        tertiary.copy(alpha = 0.08f),
                        Color.Transparent,
                    )
                )
            ),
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
                orbitColor = tokens.inkPrimary.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WesalCrystal3DFallback(
    primary: Color,
    tertiary: Color,
    orbitColor: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "wesal_crystal_fallback")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "crystal_spin",
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.36f
        val rx = r * (0.62f + 0.38f * cos(angle))

        // Glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.45f,
            ),
            radius = r * 1.45f,
            center = Offset(cx, cy),
        )

        // Faceted crystal diamond
        val crystalPath = Path().apply {
            moveTo(cx, cy - r * 1.05f)
            lineTo(cx + rx, cy)
            lineTo(cx, cy + r * 0.95f)
            lineTo(cx - rx, cy)
            close()
        }
        drawPath(
            path = crystalPath,
            brush = Brush.linearGradient(
                colors = listOf(primary, tertiary),
                start = Offset(cx - rx, cy - r),
                end = Offset(cx + rx, cy + r),
            ),
        )

        // Orbital ring
        val orbitY = cy + r * 0.12f * sin(angle)
        drawOval(
            color = orbitColor,
            topLeft = Offset(cx - r * 1.15f, orbitY - r * 0.32f),
            size = androidx.compose.ui.geometry.Size(r * 2.3f, r * 0.64f),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}
