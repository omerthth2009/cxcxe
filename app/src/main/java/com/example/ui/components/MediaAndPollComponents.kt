package com.example.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaCompressor
import com.example.data.model.Message
import com.example.ui.theme.LocalWesalColors
import kotlin.math.roundToInt

@Composable
fun PollMessageContent(
    message: Message,
    currentUserId: String,
    isMine: Boolean,
    canClosePoll: Boolean,
    onVote: (Int) -> Unit,
    onClosePoll: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val question = message.pollQuestion?.takeIf { it.isNotBlank() } ?: message.text
    val options = message.pollOptions
    val myChoices = message.voterIndicesFor(currentUserId)
    val totalVoters = message.totalPollVoters()
    val hasVoted = myChoices.isNotEmpty() || message.pollClosed

    val titleColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isMine) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Poll,
                contentDescription = null,
                tint = titleColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = buildString {
                    append(if (message.pollAnonymous) "استطلاع مجهول" else "استطلاع رأي")
                    if (message.pollMultiChoice) append(" • متعدد الخيارات")
                    if (message.pollClosed) append(" • مغلق")
                },
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Text(
            text = question,
            style = MaterialTheme.typography.titleMedium,
            color = titleColor,
            fontWeight = FontWeight.Bold,
        )

        options.forEachIndexed { idx, opt ->
            val votes = message.votersForOption(idx).size
            val pct = if (totalVoters > 0) (votes.toFloat() / totalVoters.toFloat()).coerceIn(0f, 1f) else 0f
            val animatedPct by animateFloatAsState(
                targetValue = if (hasVoted) pct else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "pollPct$idx",
            )
            val isSelected = idx in myChoices
            val optionInteraction = remember(idx) { MutableInteractionSource() }

            Surface(
                shape = RoundedCornerShape(14.dp),
                shadowElevation = if (isSelected) 2.dp else 0.dp,
                color = if (isMine) Color.White.copy(alpha = if (isSelected) 0.24f else 0.12f)
                else glass.glassHigh.copy(alpha = if (isSelected) 0.96f else 0.72f),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 0.8.dp,
                    color = when {
                        isSelected && isMine -> Color.White
                        isSelected -> MaterialTheme.colorScheme.primary
                        isMine -> Color.White.copy(alpha = 0.26f)
                        else -> glass.glassBorderSubtle
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .wesalPressScale(optionInteraction, pressedScale = 0.978f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(
                        enabled = !message.pollClosed,
                        interactionSource = optionInteraction,
                        indication = LocalIndication.current,
                    ) { onVote(idx) },
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (hasVoted && animatedPct > 0f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedPct)
                                    .matchParentSize()
                                    .background(
                                        if (isMine) Color.White.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) titleColor else subColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = opt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = titleColor,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasVoted) {
                            Text(
                                text = "${(pct * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = titleColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (totalVoters == 0) "لا توجد أصوات بعد" else "$totalVoters مصوّت",
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
            )
            if (canClosePoll && !message.pollClosed) {
                Text(
                    text = "إغلاق التصويت",
                    style = MaterialTheme.typography.labelSmall,
                    color = titleColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClosePoll)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun VideoMessageContent(
    message: Message,
    isMine: Boolean,
    onPlayClick: () -> Unit,
) {
    val context = LocalContext.current
    val thumbUrl = message.thumbnailUrl?.takeIf { it.isNotBlank() }
    val thumbBmp = remember(thumbUrl, message.thumbnailBase64) {
        if (thumbUrl == null) MediaCompressor.decodeBase64ToBitmap(message.thumbnailBase64) else null
    }
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val ratio = message.resolvedAspectRatio(defaultRatio = 16f / 10f)

    val thumbInteraction = remember(message.id) { MutableInteractionSource() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wesalPressScale(thumbInteraction, pressedScale = 0.978f)
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF131720))
                .clickable(
                    interactionSource = thumbInteraction,
                    indication = LocalIndication.current,
                    onClick = onPlayClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                thumbUrl != null || !message.thumbnailStoragePath.isNullOrBlank() -> {
                    SupabaseStorageAsyncImage(
                        mediaUrl = thumbUrl,
                        storagePath = message.thumbnailStoragePath,
                        contentDescription = "معاينة الفيديو",
                        contentScale = ContentScale.Crop,
                        sizePx = 720,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                            }
                        },
                        error = {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(48.dp),
                            )
                        },
                    )
                }
                thumbBmp != null -> {
                    Image(
                        bitmap = thumbBmp.asImageBitmap(),
                        contentDescription = "معاينة الفيديو",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f))
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(6.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
                    .border(1.2.dp, Color.White.copy(alpha = 0.52f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color.White, Color.White.copy(alpha = 0.88f))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "تشغيل الفيديو",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if ((message.durationMs ?: 0L) > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.66f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
                    ) {
                        Text(
                            text = ChatMediaManager.formatDurationLabel(message.durationMs ?: 0L),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if ((message.fileSizeBytes ?: 0L) > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.66f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
                    ) {
                        Text(
                            text = ChatMediaManager.formatReadableSize(message.fileSizeBytes ?: 0L),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        if (message.text.isNotBlank()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.padding(horizontal = 9.dp),
            )
        }
    }
}

@Composable
fun FullscreenVideoPlayerDialog(
    videoBase64: String,
    cacheKey: String,
    caption: String = "",
    videoUrl: String? = null,
    storagePath: String? = null,
    fileName: String? = null,
    mimeType: String? = null,
    fileSizeBytes: Long? = null,
    onDismiss: () -> Unit,
    onShowSnackbar: (String) -> Unit = {},
) {
    Media3VideoPlayerDialog(
        videoBase64 = videoBase64,
        cacheKey = cacheKey,
        caption = caption,
        videoUrl = videoUrl,
        storagePath = storagePath,
        fileName = fileName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        onDismiss = onDismiss,
        onShowSnackbar = onShowSnackbar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePollBottomSheet(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>, anonymous: Boolean, multiChoice: Boolean) -> Unit,
) {
    val glass = LocalWesalColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var anonymous by remember { mutableStateOf(false) }
    var multiChoice by remember { mutableStateOf(false) }

    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.glassHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Poll,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text("استطلاع رأي جديد", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it.take(240) },
                label = { Text("سؤال الاستطلاع") },
                placeholder = { Text("مثال: ما أنسب موعد لاجتماعنا القادم؟") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("الخيارات (${validOptions.size}/8)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

            options.forEachIndexed { idx, value ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it.take(80) },
                        label = { Text("خيار ${idx + 1}") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    if (options.size > 2) {
                        IconButton(onClick = { options.removeAt(idx) }, modifier = Modifier.size(44.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.RemoveCircleOutline,
                                contentDescription = "حذف خيار",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (options.size < 8) {
                OutlinedButton(
                    onClick = { options.add("") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة خيار جديد")
                }
            }

            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                containerColor = glass.glassMedium,
                elevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تصويت مجهول الهوية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("عدم إظهار أسماء المصوّتين", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = anonymous, onCheckedChange = { anonymous = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("السماح بعدة خيارات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("يمكن للعضو اختيار أكثر من إجابة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = multiChoice, onCheckedChange = { multiChoice = it })
                    }
                }
            }

            GlassGradientButton(
                text = "نشر الاستطلاع",
                icon = Icons.Rounded.Poll,
                enabled = question.isNotBlank() && validOptions.size >= 2,
                onClick = {
                    onCreatePoll(question.trim(), validOptions, anonymous, multiChoice)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
