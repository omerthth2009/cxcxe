package com.example.ui.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.sceneview.SceneView
import io.github.sceneview.math.Position
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real Filament-backed 3D crystal prism + orbital halo emblem rendered via SceneView Compose.
 * Loads `assets/models/wesal_crystal.glb` with interactive camera orbit manipulation and
 * continuous glTF animation (`autoAnimate = true`), plus a lightweight Canvas prism fallback
 * in JVM Robolectric tests and Compose Previews.
 */
@Composable
fun WesalCrystalScene3D(
    modifier: Modifier = Modifier,
    interactiveOrbit: Boolean = true,
) {
    val nativeSafe = isWesalNativeGpuSafe()
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    if (!nativeSafe) {
        WesalCrystal3DFallback(
            primary = primary,
            tertiary = tertiary,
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
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WesalCrystal3DFallback(
    primary: Color,
    tertiary: Color,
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
            color = Color.White.copy(alpha = 0.68f),
            topLeft = Offset(cx - r * 1.15f, orbitY - r * 0.32f),
            size = androidx.compose.ui.geometry.Size(r * 2.3f, r * 0.64f),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}
