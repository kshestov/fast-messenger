package dev.meloda.fast.chatmaterials.presentation

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.meloda.fast.chatmaterials.model.ChatMaterialsScreenState
import dev.meloda.fast.chatmaterials.presentation.materials.AudioMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.FileMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.LinkMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.PhotoMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.VideoMaterialsScreen
import dev.meloda.fast.chatmaterials.util.asPresentation
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.util.formatDate
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage
import dev.meloda.fast.model.api.domain.VkAudioDomain
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkPhotoDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MaterialDateTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    private fun millis(year: Int, month: Int, day: Int) =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, 12, 0) }.timeInMillis

    /** Two messages with the attachment, of March 5 and March 4, 2020. */
    private fun state(attachment: VkAttachment) = ChatMaterialsScreenState.EMPTY.copy(
        isLoading = false,
        materials = listOf(5, 4).map { day ->
            VkAttachmentHistoryMessage(
                messageId = day.toLong(), cmId = day.toLong(),
                date = (millis(2020, 3, day) / 1000).toInt(),
                fromId = 1, position = 0, attachment = attachment
            ).asPresentation()!!
        }
    )

    private fun show(content: @Composable () -> Unit) =
        rule.setContent { MaterialTheme { Surface { content() } } }

    @Test
    fun `the year is shown only when it is not this one`() {
        val resources = RuntimeEnvironment.getApplication().resources
        assertEquals("Mar 5", formatDate(resources, millis(2026, 3, 5), millis(2026, 12, 31)))
        assertEquals("Dec 31, 2026", formatDate(resources, millis(2026, 12, 31), millis(2027, 1, 1)))
    }

    @Test
    fun `photos have the date`() {
        val photo = VkPhotoDomain(
            albumId = 0, date = null, id = 1, ownerId = 1, hasTags = false,
            accessKey = null, sizes = emptyList(), text = null, userId = null
        )
        show {
            PhotoMaterialsScreen(
                canPaginate = false, screenState = state(photo), baseError = null,
                padding = PaddingValues(), onRefresh = {},
                onSessionExpiredLogOutButtonClicked = {}, setCanScrollBackward = {},
                onPhotoClicked = { _, _ -> }, onPaginationConditionsMet = {}
            )
        }
        rule.onNodeWithText("Mar 5, 2020").assertIsDisplayed()
        rule.onNodeWithText("Mar 4, 2020").assertIsDisplayed()
    }

    @Test
    fun `videos have the date`() {
        val video = VkVideoDomain(
            id = 1, ownerId = 1, images = emptyList(), firstFrames = null, accessKey = null,
            title = "Video", views = 7, duration = 65, isShortVideo = false
        )
        show {
            VideoMaterialsScreen(
                canPaginate = false, screenState = state(video), baseError = null,
                padding = PaddingValues(), onRefresh = {},
                onSessionExpiredLogOutButtonClicked = {}, setCanScrollBackward = {},
                onPaginationConditionsMet = {}
            )
        }
        rule.onNodeWithText("7 views · Mar 5, 2020").assertIsDisplayed()
        rule.onNodeWithText("7 views · Mar 4, 2020").assertIsDisplayed()
        rule.onAllNodesWithText("01:05").assertCountEquals(2)
    }

    @Test
    fun `tracks have the date`() {
        val track = VkAudioDomain(
            id = 1, ownerId = 1, title = "Track", artist = "Artist", url = "", duration = 65,
            accessKey = null
        )
        show {
            AudioMaterialsScreen(
                canPaginate = false, screenState = state(track), baseError = null,
                padding = PaddingValues(), onRefresh = {},
                onSessionExpiredLogOutButtonClicked = {}, setCanScrollBackward = {},
                onPaginationConditionsMet = {}
            )
        }
        rule.onNodeWithText("Mar 5, 2020").assertIsDisplayed()
        rule.onNodeWithText("Mar 4, 2020").assertIsDisplayed()
        rule.onAllNodesWithText("1:05").assertCountEquals(2)
    }

    @Test
    fun `files have the date`() {
        val file = VkFileDomain(
            id = 1, ownerId = 1, title = "report.pdf", ext = "pdf", size = 1024, url = "",
            accessKey = null, preview = null
        )
        show {
            FileMaterialsScreen(
                canPaginate = false, screenState = state(file), baseError = null,
                padding = PaddingValues(), onRefresh = {},
                onSessionExpiredLogOutButtonClicked = {}, setCanScrollBackward = {},
                onPaginationConditionsMet = {}, onFileClicked = {}
            )
        }
        rule.onNodeWithText("· Mar 5, 2020", substring = true).assertIsDisplayed()
        rule.onNodeWithText("· Mar 4, 2020", substring = true).assertIsDisplayed()
    }

    @Test
    fun `links have the date`() {
        val link = VkLinkDomain(
            url = "https://example.com/a/rather/long/address/of/the/page", caption = null,
            title = "A long title of the page that takes two whole lines on a narrow screen",
            photo = null, target = null, isFavorite = false
        )
        show {
            LinkMaterialsScreen(
                canPaginate = false, screenState = state(link), baseError = null,
                padding = PaddingValues(), onRefresh = {},
                onSessionExpiredLogOutButtonClicked = {}, setCanScrollBackward = {},
                onPaginationConditionsMet = {}
            )
        }
        rule.onNodeWithText("Mar 5, 2020").assertIsDisplayed()
        rule.onNodeWithText("Mar 4, 2020").assertIsDisplayed()
    }
}
