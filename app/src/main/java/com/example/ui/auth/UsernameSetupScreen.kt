package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.theme.LocalWesalColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UsernameSetupScreen(
    initialDisplayName: String,
    initialAbout: String,
    initialUsername: String = "",
    onCheckAvailability: suspend (String) -> UsernameAvailability,
    onReserveProfile: suspend (username: String, displayName: String, about: String) -> Result<String>,
    onSignOut: () -> Unit,
    onCompleted: () -> Unit = {},
) {
    val glass = LocalWesalColors.current
    val scope = rememberCoroutineScope()

    var usernameInput by rememberSaveable { mutableStateOf(initialUsername) }
    var displayNameInput by rememberSaveable {
        mutableStateOf(initialDisplayName.ifBlank { "مستخدم وصال" })
    }
    var aboutInput by rememberSaveable {
        mutableStateOf(initialAbout.ifBlank { "متاح على وصال" })
    }
    var availability by remember { mutableStateOf<UsernameAvailability>(UsernameAvailability.Idle) }
    var recheckTrigger by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(usernameInput, recheckTrigger) {
        submitError = null
        val cleaned = UsernamePolicy.normalizeInput(usernameInput)
        if (cleaned.isEmpty()) {
            availability = UsernameAvailability.Idle
            return@LaunchedEffect
        }
        val localValidation = UsernamePolicy.validate(cleaned)
        if (localValidation is UsernameValidationResult.Invalid) {
            availability = UsernameAvailability.Invalid(localValidation.message)
            return@LaunchedEffect
        }
        availability = UsernameAvailability.Checking(cleaned)
        delay(320L)
        availability = onCheckAvailability(cleaned)
    }

    val isUsernameReady = availability is UsernameAvailability.Available ||
        availability is UsernameAvailability.OwnCurrent
    val canSubmit = isUsernameReady && displayNameInput.trim().isNotEmpty() && !isSaving

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconContainer(
                        icon = Icons.Rounded.AlternateEmail,
                        containerSize = 76.dp,
                        iconSize = 38.dp,
                        shape = CircleShape,
                    )
                    Text(
                        text = "أنشئ معرّفك الفريد على وصال",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "سيتمكن أصدقاؤك من العثور عليك ومراسلتك عبر @username مباشرة دون الحاجة إلى رقم هاتف أو كشف بريدك الإلكتروني.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    containerColor = glass.glassHigh,
                    elevation = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { raw ->
                                    usernameInput = raw
                                        .removePrefix("@")
                                        .replace(" ", "")
                                        .take(UsernamePolicy.MAX_LENGTH)
                                },
                                label = { Text("اسم المستخدم الفريد") },
                                placeholder = { Text("ahmed_iraq") },
                                prefix = {
                                    Text(
                                        text = "@",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next,
                                ),
                                isError = availability is UsernameAvailability.Invalid ||
                                    availability is UsernameAvailability.Taken ||
                                    availability is UsernameAvailability.Error,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("username_setup_input"),
                            )
                        }

                        UsernameAvailabilityFeedback(
                            availability = availability,
                            onRetry = { recheckTrigger++ },
                        )

                        Surface(
                            color = glass.surfaceTierInner,
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, glass.glassBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "شروط المعرّف:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "• من 3 إلى 30 خانة (أحرف إنجليزية، أرقام، وشرطة سفلية _ فقط).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "• يجب أن يتضمن حرفاً إنجليزياً واحداً على الأقل، وفريد للجميع دون حساسية لحالة الأحرف.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = displayNameInput,
                            onValueChange = { displayNameInput = it.take(60) },
                            label = { Text("الاسم الظاهر في المحادثات") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("username_setup_name_input"),
                        )

                        OutlinedTextField(
                            value = aboutInput,
                            onValueChange = { aboutInput = it.take(140) },
                            label = { Text("النبذة التعريفية (اختياري)") },
                            maxLines = 2,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("username_setup_bio_input"),
                        )

                        AnimatedVisibility(visible = !submitError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = submitError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (!canSubmit) return@Button
                                scope.launch {
                                    isSaving = true
                                    submitError = null
                                    onReserveProfile(
                                        usernameInput,
                                        displayNameInput,
                                        aboutInput.ifBlank { "متاح على وصال" },
                                    ).onSuccess {
                                        onCompleted()
                                    }.onFailure { err ->
                                        submitError = err.localizedMessage ?: "تعذر حجز اسم المستخدم"
                                        recheckTrigger++
                                    }
                                    isSaving = false
                                }
                            },
                            enabled = canSubmit,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f),
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .then(
                                    if (canSubmit) {
                                        Modifier
                                            .shadow(
                                                elevation = 10.dp,
                                                shape = RoundedCornerShape(18.dp),
                                                ambientColor = glass.emeraldGlow.copy(alpha = 0.42f),
                                                spotColor = glass.emeraldGlow.copy(alpha = 0.42f),
                                            )
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd)))
                                    } else Modifier
                                )
                                .testTag("username_setup_submit_button"),
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("جارٍ تثبيت المعرّف…")
                            } else {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "تثبيت اسم المستخدم والمتابعة",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("username_setup_signout_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("استخدام حساب Google آخر")
                }
            }
        }
    }
}

@Composable
fun UsernameAvailabilityFeedback(
    availability: UsernameAvailability,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    when (availability) {
        is UsernameAvailability.Idle -> Unit
        is UsernameAvailability.Checking -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_checking"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    text = "جارٍ التحقق من توفر @${availability.username.lowercase()}…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is UsernameAvailability.Available -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_available"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = glass.onlinePulse,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "@${availability.username} متاح للتسجيل",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onlinePulse,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        is UsernameAvailability.OwnCurrent -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_own"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "@${availability.username} هو معرّفك الحالي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        is UsernameAvailability.Taken -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_taken"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "@${availability.normalizedUsername} محجوز لمستخدم آخر",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        is UsernameAvailability.Invalid -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_invalid"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = availability.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        is UsernameAvailability.Error -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("username_availability_error"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = availability.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إعادة")
                    }
                }
            }
        }
    }
}
