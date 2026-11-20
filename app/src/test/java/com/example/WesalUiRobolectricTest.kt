package com.example

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AuthorStatusGroup
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.preferences.ThemePreferencesRepository
import com.example.ui.components.DockTabItem
import com.example.ui.components.FloatingGlassBottomDock
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WhatsApp2026TopBar
import com.example.ui.screens.GuestAppShell
import com.example.ui.screens.StatusStoryViewerDialog
import com.example.ui.theme.WesalTheme
import com.example.ui.viewmodel.CallFilter
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WesalUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom dock renders all 5 WhatsApp 2026 tabs and switches selection in RTL`() {
        var selectedIndex by mutableIntStateOf(0)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val items = listOf(
            DockTabItem(context.getString(R.string.tab_chats), Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, 3, "tab_chats"),
            DockTabItem(context.getString(R.string.tab_status), Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge, 0, "tab_status"),
            DockTabItem(context.getString(R.string.tab_communities), Icons.Rounded.Groups, Icons.Outlined.Groups, 0, "tab_communities"),
            DockTabItem(context.getString(R.string.tab_calls), Icons.Rounded.Call, Icons.Outlined.Call, 0, "tab_calls"),
            DockTabItem(context.getString(R.string.tab_settings), Icons.Rounded.Settings, Icons.Outlined.Settings, 0, "tab_settings"),
        )

        composeRule.setContent {
            WesalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FloatingGlassBottomDock(
                        items = items,
                        selectedIndex = selectedIndex,
                        onSelect = { selectedIndex = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tab_chats").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_status").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_communities").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_calls").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_settings").assertIsDisplayed()

        composeRule.onNodeWithText("الدردشات").assertIsDisplayed()
        composeRule.onNodeWithText("التحديثات").assertIsDisplayed()
        composeRule.onNodeWithText("المجتمعات").assertIsDisplayed()
        composeRule.onNodeWithText("المكالمات").assertIsDisplayed()
        composeRule.onNodeWithText("الإعدادات").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_communities").performClick()
        assertEquals(2, selectedIndex)

        composeRule.onNodeWithTag("tab_calls").performClick()
        assertEquals(3, selectedIndex)
    }

    @Test
    fun `top bar renders contextual actions and opens overflow menu without Google banner`() {
        var overflowTriggered = false
        composeRule.setContent {
            WesalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    WhatsApp2026TopBar(
                        title = "وصال",
                        isBrandHome = true,
                        onCameraClick = {},
                        onSearchClick = {},
                        overflowActions = listOf(
                            TopBarOverflowAction("أرشيف القصص", Icons.Rounded.Archive) {
                                overflowTriggered = true
                            }
                        ),
                    )
                }
            }
        }

        composeRule.onNodeWithText("وصال").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_camera_button").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_overflow_button").performClick()
        composeRule.onNodeWithText("أرشيف القصص").performClick()
        assertEquals(true, overflowTriggered)
    }

    @Test
    fun `stories support only photo and video types with no text story option`() {
        assertEquals(listOf(StatusType.IMAGE, StatusType.VIDEO), StatusType.entries.toList())
        assertEquals(StatusType.IMAGE, StatusType.fromRaw("UNKNOWN_OR_TEXT"))
        assertEquals(CallType.VIDEO, CallType.fromRaw("VIDEO"))
        assertEquals(CallStatus.ACTIVE, CallStatus.fromRaw("ACTIVE"))
        assertEquals(6, CallFilter.entries.size)

        val group = AuthorStatusGroup(
            authorId = "u1",
            authorName = "أحمد",
            authorColorIndex = 0,
            statuses = listOf(
                StatusItem(
                    id = "s1",
                    authorId = "u1",
                    authorName = "أحمد",
                    type = StatusType.IMAGE.name,
                    caption = "صورة صباحية",
                    createdAt = Timestamp.now(),
                )
            ),
            hasUnseen = true,
        )

        composeRule.setContent {
            WesalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    StatusStoryViewerDialog(
                        group = group,
                        currentUserId = "u1",
                        onMarkViewed = {},
                        onDelete = {},
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("أحمد").assertIsDisplayed()
        composeRule.onNodeWithText("صورة صباحية").assertIsDisplayed()
        assertFalse(
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("قصة نصية", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
    }

    @Test
    fun `guest shell navigates all 5 tabs and photo video story sheet has no text option`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ThemePreferencesRepository(context)

        composeRule.setContent {
            WesalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    GuestAppShell(
                        themePreferencesRepository = prefs,
                        onExitGuest = {},
                        onGoogleSignInSuccess = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("الرسائل المحفوظة").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_status").performClick()
        composeRule.onNodeWithText("نشر حالة صورة أو فيديو").assertIsDisplayed()
        composeRule.onNodeWithText("نشر حالة صورة أو فيديو").performClick()
        composeRule.onNodeWithText("صورة").assertIsDisplayed()
        composeRule.onNodeWithText("فيديو").assertIsDisplayed()
        assertFalse(
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("قصة نصية", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        )

        composeRule.onNodeWithTag("tab_communities").performClick()
        composeRule.onNodeWithText("المجتمعات والقنوات").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_calls").performClick()
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithText("ضيف وصال").assertIsDisplayed()
    }
}
