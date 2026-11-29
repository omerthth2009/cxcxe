package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.media.PlaybackState
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.ui.components.DockTabItem
import com.example.ui.components.FloatingGlassBottomDock
import com.example.ui.components.GlassMessageBubble
import com.example.ui.components.LocalWesalInsideSkySource
import com.example.ui.components.WesalCrystalScene3D
import com.example.ui.components.WesalMirageAuroraLayer
import com.example.ui.components.WesalRiveConnectivityIndicator
import com.example.ui.components.WesalRiveInteractiveEmptyOrb
import com.example.ui.components.WesalRiveSendStateIndicator
import com.example.ui.components.WesalRiveVoicePulse
import com.example.ui.components.WesalSkyProvider
import com.example.ui.components.WesalSkySourceContainer
import com.example.ui.components.wesalBackdropBlur
import com.example.ui.components.wesalLiquidGlassLens
import com.example.ui.theme.WesalTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WesalAdvancedUiAssetsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun glb3dAsset_hasValidGltf2HeaderAndJsonBinChunks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = context.assets.open("models/wesal_crystal.glb").use { it.readBytes() }
        assertTrue("GLB file is unexpectedly small: ${bytes.size}", bytes.size > 256)

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = String(bytes, 0, 4, Charsets.US_ASCII)
        assertEquals("glTF", magic)
        val version = buf.getInt(4)
        val totalLen = buf.getInt(8)
        assertEquals(2, version)
        assertEquals(bytes.size, totalLen)

        val jsonChunkLen = buf.getInt(12)
        val jsonChunkType = buf.getInt(16)
        assertEquals(0x4E4F534A, jsonChunkType) // "JSON"
        val jsonText = String(bytes, 20, jsonChunkLen, Charsets.UTF_8)
        assertTrue("GLB missing CrystalOrbit animation", jsonText.contains("CrystalOrbit"))
        assertTrue("GLB missing WesalEmeraldPrism PBR material", jsonText.contains("WesalEmeraldPrism"))

        val binHeaderOffset = 20 + jsonChunkLen
        val binChunkType = buf.getInt(binHeaderOffset + 4)
        assertEquals(0x004E4942, binChunkType) // "BIN\0"
    }

    @Test
    fun riveRawAssets_haveValidRive7BinaryHeaders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawIds = listOf(
            R.raw.rive_wesal_connectivity,
            R.raw.rive_wesal_voice_pulse,
            R.raw.rive_wesal_send_feedback,
            R.raw.rive_wesal_empty_orb,
        )
        rawIds.forEach { resId ->
            val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
            assertTrue("Rive resource $resId too small: ${bytes.size}", bytes.size > 16)
            val magic = String(bytes, 0, 4, Charsets.US_ASCII)
            assertEquals("RIVE", magic)
            assertEquals("Rive majorVersion mismatch on $resId", 7, bytes[4].toInt() and 0xFF)
        }
    }

    @Test
    fun advancedComponents_scene3D_rive_mirage_cloudy_and_clusteredBubbles_composeCleanly() {
        val msg1 = Message(
            id = "m1",
            senderId = "u1",
            senderName = "أحمد",
            type = MessageType.TEXT.name,
            text = "مرحباً",
            createdAt = Timestamp.now(),
        )
        val msg2 = Message(
            id = "m2",
            senderId = "u1",
            senderName = "أحمد",
            type = MessageType.TEXT.name,
            text = "هذه رسالة مجمعة ضمن نفس السلسلة",
            createdAt = Timestamp.now(),
        )

        var insideSkyDuringBody = false
        var insideSkyDuringOverlayDock = true

        composeRule.setContent {
            WesalTheme {
                WesalSkyProvider(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WesalSkySourceContainer(modifier = Modifier.fillMaxSize()) {
                            insideSkyDuringBody = LocalWesalInsideSkySource.current
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    // Verify blurred modifiers safely no-op inside WesalSkySourceContainer
                                    .wesalBackdropBlur(radius = 18)
                                    .wesalLiquidGlassLens(blurRadius = 18),
                            ) {
                                WesalMirageAuroraLayer(
                                    primaryGlow = Color(0xFF10B981),
                                    secondaryGlow = Color(0xFF0EA5E9),
                                    tertiaryGlow = Color(0xFF6366F1),
                                    modifier = Modifier.size(64.dp),
                                )
                                WesalCrystalScene3D(modifier = Modifier.size(72.dp))
                                WesalRiveConnectivityIndicator(isOnline = true, isSyncing = true)
                                WesalRiveVoicePulse(isRecording = true, isPlaying = false, intensity = 0.75f)
                                WesalRiveSendStateIndicator(isSending = false, sentNonce = 1)
                                WesalRiveInteractiveEmptyOrb(isError = false)
                                GlassMessageBubble(
                                    message = msg1,
                                    isMine = false,
                                    isGroupChat = true,
                                    currentUserId = "me",
                                    selectionMode = false,
                                    isSelected = false,
                                    isHighlighted = false,
                                    playbackState = PlaybackState(),
                                    onToggleAudio = {},
                                    onOpenFile = {},
                                    onReplySwipe = {},
                                    onReplyPreviewClick = {},
                                    onReactionClick = {},
                                    onLongClick = {},
                                    onSelectToggle = {},
                                    isFirstInCluster = true,
                                    isLastInCluster = false,
                                )
                                GlassMessageBubble(
                                    message = msg2,
                                    isMine = false,
                                    isGroupChat = true,
                                    currentUserId = "me",
                                    selectionMode = false,
                                    isSelected = false,
                                    isHighlighted = false,
                                    playbackState = PlaybackState(),
                                    onToggleAudio = {},
                                    onOpenFile = {},
                                    onReplySwipe = {},
                                    onReplyPreviewClick = {},
                                    onReactionClick = {},
                                    onLongClick = {},
                                    onSelectToggle = {},
                                    isFirstInCluster = false,
                                    isLastInCluster = true,
                                )
                            }
                        }

                        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                            insideSkyDuringOverlayDock = LocalWesalInsideSkySource.current
                            FloatingGlassBottomDock(
                                items = listOf(
                                    DockTabItem("الدردشات", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, 2, "tab_chats"),
                                    DockTabItem("الإعدادات", Icons.Rounded.Settings, Icons.Outlined.Settings, 0, "tab_settings"),
                                ),
                                selectedIndex = 0,
                                onSelect = {},
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue("Body should be inside Sky source scope", insideSkyDuringBody)
        assertFalse("Sibling floating dock must stay outside Sky source scope", insideSkyDuringOverlayDock)
        composeRule.onNodeWithTag("tab_chats").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_settings").assertIsDisplayed()
    }
}

