package dev.meloda.fast.messageshistory.presentation

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.messageshistory.video.VideoRecorderStage
import dev.meloda.fast.messageshistory.video.VideoRecording
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class VideoMessageRecorderScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private var stage by mutableStateOf(VideoRecorderStage.PREPARING)
    private var recordedMs by mutableStateOf(0L)
    private var result by mutableStateOf<VideoRecording?>(null)
    private val clicks = mutableListOf<String>()

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    @Test
    fun `the buttons follow the recording`() {
        rule.setContent {
            VideoMessageRecorderContent(
                stage = stage,
                recordedMs = recordedMs,
                canSwitchCamera = true,
                result = result,
                onStart = { clicks += "start" },
                onSend = { clicks += "send" },
                onSwitchCamera = { clicks += "switch" },
                onClose = { clicks += "close" },
                cameraPreview = { Box(Modifier.fillMaxSize().background(Color(0xFF5A8F69))) }
            )
        }
        // There is nothing to start or send until the camera is on
        rule.onNodeWithContentDescription("Start recording").assertDoesNotExist()
        rule.onNodeWithContentDescription("Send").assertDoesNotExist()
        rule.onNodeWithContentDescription("Close").assertIsDisplayed()

        stage = VideoRecorderStage.READY
        rule.onNodeWithContentDescription("Switch the camera").performClick()
        rule.onNodeWithContentDescription("Start recording").performClick()

        stage = VideoRecorderStage.RECORDING
        recordedMs = 65_300
        rule.onNodeWithText("1:05").assertIsDisplayed()
        rule.onNodeWithContentDescription("Switch the camera").performClick()
        rule.onNodeWithContentDescription("Send").performClick()

        stage = VideoRecorderStage.STOPPED
        result = VideoRecording(File("video.mp4"), File("video.jpg"), 65)
        rule.onNodeWithContentDescription("Switch the camera").assertDoesNotExist()
        rule.onNodeWithContentDescription("Send").performClick()
        rule.onNodeWithContentDescription("Delete the recording").performClick()

        assertEquals(listOf("switch", "start", "switch", "send", "send", "close"), clicks)
    }

    @Test
    fun `a video message is started from the attachments`() {
        rule.setContent {
            MessagesHistoryScreen(
                screenState = MessagesHistoryScreenState.EMPTY.copy(isLoading = false),
                showAttachmentButton = true,
                showKeyboard = false,
                onVideoMessageClicked = { clicks += "video" },
                onKeyboardShown = {}
            )
        }
        rule.onNodeWithContentDescription("Add attachment button").performClick()
        rule.onNodeWithText("Video message").performClick()
        assertEquals(listOf("video"), clicks)
    }
}
