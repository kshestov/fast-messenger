package dev.meloda.fast.convos.presentation

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.children
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import dev.meloda.fast.convos.model.BirthdayUser
import dev.meloda.fast.convos.model.ConvoIntent
import dev.meloda.fast.convos.model.ConvosScreenState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.model.api.PeerType
import dev.meloda.fast.ui.model.vk.ConvoOption
import dev.meloda.fast.ui.model.vk.UiConvo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConvoMenuTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<ConvoIntent>()
    private var expandedId by mutableStateOf<Long?>(null)

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    private fun show(expanded: Long?) {
        expandedId = expanded
        rule.setContent {
            MaterialTheme {
                ConvosScreen(
                    handleIntent = { intent ->
                        when (intent) {
                            is ConvoIntent.SetScrollIndex, is ConvoIntent.SetScrollOffset -> Unit
                            else -> actions += intent
                        }
                        if (intent == ConvoIntent.MenuDismiss) expandedId = null
                    },
                    screenState = ConvosScreenState.EMPTY.copy(
                        isLoading = false,
                        expandedConvoId = expandedId,
                        convos = listOf(convo(1, "Anna"), convo(2, "Boris")).toImmutableList(),
                        birthdayUsers = listOf(BirthdayUser(3, "Vera")).toImmutableList()
                    ),
                    isArchive = false
                )
            }
        }
    }

    private fun convo(id: Long, title: String) = UiConvo(
        id = id,
        lastMessageId = null,
        avatar = null,
        title = title,
        unreadCount = null,
        date = "",
        message = AnnotatedString("text"),
        attachmentImage = null,
        isPinned = false,
        actionImageId = 0,
        isBirthday = false,
        isUnread = false,
        isAccount = false,
        isOnline = false,
        lastMessage = null,
        peerType = PeerType.USER,
        interactionText = null,
        isExpanded = expandedId == id,
        isArchived = false,
        isMuted = false,
        options = listOf(ConvoOption.Pin).toImmutableList()
    )

    private fun assertActions(vararg expected: ConvoIntent) =
        rule.runOnIdle { assertEquals(expected.toList(), actions) }

    @Test
    fun `a tap on another chat only closes the menu, the next one opens the chat`() {
        show(expanded = 1)
        rule.onNodeWithText("Boris").performClick()
        assertActions(ConvoIntent.MenuDismiss)
        rule.onNodeWithText("Boris").performClick()
        assertActions(ConvoIntent.MenuDismiss, ConvoIntent.ItemClick(2))
    }

    @Test
    fun `a tap on the chat of the menu closes the menu`() {
        show(expanded = 1)
        rule.onNodeWithText("Anna").performClick()
        assertActions(ConvoIntent.MenuDismiss)
    }

    @Test
    fun `a tap on the empty place below the chats closes the menu`() {
        show(expanded = 1)
        rule.onRoot().performTouchInput { down(Offset(width / 4f, height * 0.9f)); up() }
        assertActions(ConvoIntent.MenuDismiss)
        rule.onRoot().performTouchInput { down(Offset(width / 4f, height * 0.9f)); up() }
        assertActions(ConvoIntent.MenuDismiss)
    }

    @Test
    fun `a tap on the banner, the title or the new chat button closes the menu`() {
        show(expanded = 1)
        rule.onNodeWithText("Vera has a birthday today").performClick()
        assertActions(ConvoIntent.MenuDismiss)

        expandedId = 1
        rule.onNodeWithText("No network…").performClick()
        assertActions(ConvoIntent.MenuDismiss, ConvoIntent.MenuDismiss)

        expandedId = 1
        rule.onNodeWithContentDescription("Add chat button").performClick()
        assertActions(ConvoIntent.MenuDismiss, ConvoIntent.MenuDismiss, ConvoIntent.MenuDismiss)
    }

    @Test
    fun `the options of the menu still work`() {
        show(expanded = 1)
        rule.onNodeWithText("Pin").assertIsDisplayed().performClick()
        assertActions(ConvoIntent.OptionItemClick(ConvoOption.Pin))
    }

    @Test
    fun `a long press on another chat moves the menu to it`() {
        show(expanded = 1)
        rule.onNodeWithText("Boris").performTouchInput { longClick() }
        assertActions(ConvoIntent.ItemLongClick(2))
    }

    /** A ripple is drawn by a separate view, so it is missing in a picture of the node. */
    private fun isRippleShown(view: View): Boolean =
        view.background?.state?.contains(android.R.attr.state_pressed) == true ||
                (view as? ViewGroup)?.children?.any(::isRippleShown) == true

    private fun isHighlighted(text: String): Boolean {
        val window = rule.activity.window.decorView
        rule.onNodeWithText(text).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        val isShown = rule.runOnIdle { isRippleShown(window) }
        rule.onNodeWithText(text).performTouchInput { cancel() }
        rule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertFalse(isRippleShown(window))
        return isShown
    }

    @Test
    fun `chats are highlighted only while the menu is closed`() {
        show(expanded = null)
        assertTrue(isHighlighted("Boris"))
        expandedId = 1
        assertFalse(isHighlighted("Boris"))
        assertTrue(isHighlighted("Pin"))
    }
}
