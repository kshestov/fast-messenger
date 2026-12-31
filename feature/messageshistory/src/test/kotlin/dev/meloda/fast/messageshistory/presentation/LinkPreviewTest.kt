package dev.meloda.fast.messageshistory.presentation

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.presentation.attachments.LinkPreviewsState
import dev.meloda.fast.messageshistory.presentation.attachments.LocalLinkPreviews
import dev.meloda.fast.model.LinkPreview
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.ui.model.vk.SendingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LinkPreviewTest {

    @get:Rule
    val rule = createComposeRule()

    private val requested = mutableListOf<String>()
    private val clicked = mutableListOf<VkAttachment>()
    private var previews by mutableStateOf(LinkPreviewsState(onRequest = { requested += it }))

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    private fun show(text: String, attachments: ImmutableList<VkAttachment>? = null) {
        rule.setContent {
            CompositionLocalProvider(LocalLinkPreviews provides previews) {
                MessageBubble(
                    text = AnnotatedString(text),
                    isOut = false,
                    date = "10:49",
                    isEdited = false,
                    isRead = true,
                    sendingStatus = SendingStatus.SENT,
                    isPinned = false,
                    isImportant = false,
                    isSelected = false,
                    attachments = attachments,
                    replyTitle = null,
                    onClick = { clicked += it }
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a link in the text gets a card once its preview is loaded`() {
        show("Look: ya.ru/maps and https://b.ru")
        assertEquals(listOf("https://ya.ru/maps"), requested)
        rule.onNodeWithText("https://ya.ru/maps").assertDoesNotExist()

        previews = previews.copy(
            loaded = mapOf("https://ya.ru/maps" to LinkPreview("Bridge", null))
        )
        rule.onNodeWithText("10:49").assertIsDisplayed()
        rule.onNodeWithText("Bridge").assertIsDisplayed().performClick()
        assertEquals("https://ya.ru/maps", (clicked.single() as VkLinkDomain).url)
    }

    @Test
    fun `a link VK attached without a picture is asked for`() {
        val link = VkLinkDomain("https://a.ru", "Own title", null, null, null, false)
        show("https://b.ru", ImmutableList.of<VkAttachment>(link))
        assertEquals(listOf("https://a.ru"), requested)
        rule.onNodeWithText("Own title").assertIsDisplayed()
    }

    @Test
    fun `nothing is asked for without a link`() {
        show("ivan@mail.ru, 9.30")
        assertEquals(emptyList<String>(), requested)
        assertNull(findFirstLink(AnnotatedString("readme.md")))
    }
}
