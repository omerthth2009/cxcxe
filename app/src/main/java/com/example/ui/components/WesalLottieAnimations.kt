package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.example.R
import com.example.ui.theme.LocalWesalColors

@Composable
fun WesalLottieLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.lottie_wesal_loading)
    )
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = true,
    )
    val primaryArgb = primaryColor.toArgb()
    val secondaryArgb = secondaryColor.toArgb()
    val dynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = primaryArgb,
            "OrbOuter", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = secondaryArgb,
            "OrbInner", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = primaryArgb,
            "OrbCore", "**",
        ),
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (composition != null) {
            LottieAnimation(
                composition = composition,
                progress = { progress },
                dynamicProperties = dynamicProperties,
                modifier = Modifier.size(size),
            )
        } else {
            CircularProgressIndicator(
                color = primaryColor,
                strokeWidth = (size.value * 0.08f).dp.coerceIn(1.8.dp, 3.5.dp),
                modifier = Modifier.size(size * 0.72f),
            )
        }
    }
}

@Composable
fun WesalLottieSuccessBadge(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    accentColor: Color = LocalWesalColors.current.onlinePulse,
    checkColor: Color = Color.White,
    triggerKey: Any = Unit,
    onAnimationFinished: (() -> Unit)? = null,
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.lottie_wesal_success)
    )
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = true,
        restartOnPlay = true,
    )
    val accentArgb = accentColor.toArgb()
    val checkArgb = checkColor.toArgb()
    val dynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = accentArgb,
            "SuccessHalo", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = accentArgb,
            "SuccessCircle", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = checkArgb,
            "SuccessCheck", "**",
        ),
    )

    LaunchedEffect(triggerKey, composition, progress) {
        if (composition != null && progress >= 0.99f) {
            onAnimationFinished?.invoke()
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (composition != null) {
            LottieAnimation(
                composition = composition,
                progress = { progress },
                dynamicProperties = dynamicProperties,
                modifier = Modifier.size(size),
            )
        }
    }
}

@Composable
fun WesalLottieChatLoadingBadge(
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    dotColor: Color = MaterialTheme.colorScheme.tertiary,
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.lottie_wesal_chat_loading)
    )
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = true,
    )
    val primaryArgb = primaryColor.toArgb()
    val dotArgb = dotColor.toArgb()
    val dynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = primaryArgb,
            "ChatBubble", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = primaryArgb,
            "ChatBubble", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = dotArgb,
            "ChatDot1", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = primaryArgb,
            "ChatDot2", "**",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = dotArgb,
            "ChatDot3", "**",
        ),
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (composition != null) {
            LottieAnimation(
                composition = composition,
                progress = { progress },
                dynamicProperties = dynamicProperties,
                modifier = Modifier.size(size),
            )
        } else {
            CircularProgressIndicator(
                color = primaryColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun WesalLottieStatusPill(
    label: String,
    isSuccess: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = if (isSuccess) LocalWesalColors.current.onlinePulse else MaterialTheme.colorScheme.primary,
) {
    val glass = LocalWesalColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = glass.glassHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.34f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isSuccess) {
                WesalLottieSuccessBadge(
                    size = 24.dp,
                    accentColor = accentColor,
                )
            } else {
                WesalLottieChatLoadingBadge(
                    size = 26.dp,
                    primaryColor = accentColor,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
